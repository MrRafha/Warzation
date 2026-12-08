package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.politics.Bill;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.FoundingElection;
import com.warzation.domain.politics.FoundingElectionRepository;
import com.warzation.domain.politics.FoundingVote;
import com.warzation.domain.politics.FoundingVoteRepository;
import com.warzation.domain.politics.Party;
import com.warzation.domain.politics.PartyRepository;
import com.warzation.domain.politics.PartyRole;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Independência por lei e eleição de fundação (Docs/01, seção 8.7). Aprovada
 * a lei, a província vira um país sem governo, com ela de capital; 72 h
 * depois abre a eleição de fundação (24 h), em que votam os jogadores na
 * província e concorrem os líderes dos partidos com sede ali. O vencedor
 * funda "<Província> (Provisório)"; sem votos válidos, adia 3 dias.
 */
@Component
public class Independence {

    public record Candidate(String accountId, String name, String partyName, int votes) {
    }

    public record FoundingView(String provinceId, String countryId, String countryName,
            OffsetDateTime votingStartsAt, OffsetDateTime votingEndsAt, boolean voting,
            /** Vota quem está na província. */
            boolean canVote, String myVote, List<Candidate> candidates) {
    }

    public record FoundingResult(UUID commandId, WorldCommandResult.Status status, FoundingView founding) {
    }

    private final WorldCountryRepository countries;
    private final WorldProvinceRepository provinces;
    private final WorldPlayerRepository players;
    private final PartyRepository parties;
    private final AccountRepository accounts;
    private final FoundingElectionRepository elections;
    private final FoundingVoteRepository votes;
    private final ProvinceGovernorRepository governors;
    private final CabinetMemberRepository cabinet;
    private final ProvinceTransfers transfers;
    private final WorldCommandRepository commands;
    private final PlayerService playerService;
    private final WorldEventLog eventLog;
    private final GameRules rules;
    private final Clock clock;
    private final ElectionService electionService;

    private final IndependenceWar independenceWar;

    public Independence(WorldCountryRepository countries, WorldProvinceRepository provinces,
            WorldPlayerRepository players, PartyRepository parties, AccountRepository accounts,
            FoundingElectionRepository elections, FoundingVoteRepository votes,
            ProvinceGovernorRepository governors, CabinetMemberRepository cabinet, ProvinceTransfers transfers,
            WorldCommandRepository commands, PlayerService playerService, WorldEventLog eventLog, GameRules rules,
            Clock clock, @org.springframework.context.annotation.Lazy ElectionService electionService,
            @org.springframework.context.annotation.Lazy IndependenceWar independenceWar) {
        this.independenceWar = independenceWar;
        this.electionService = electionService;
        this.countries = countries;
        this.provinces = provinces;
        this.players = players;
        this.parties = parties;
        this.accounts = accounts;
        this.elections = elections;
        this.votes = votes;
        this.governors = governors;
        this.cabinet = cabinet;
        this.transfers = transfers;
        this.commands = commands;
        this.playerService = playerService;
        this.eventLog = eventLog;
        this.rules = rules;
        this.clock = clock;
    }

    /** Por que a província não pode ficar independente agora; vazio se pode. */
    public Optional<String> problem(String worldId, WorldCountry country, String provinceId, String ignoreBillId) {
        WorldProvince province = provinces.findById(new WorldKey(worldId, provinceId)).orElse(null);
        if (province == null || !country.getId().equals(province.getCountryId())) {
            return Optional.of("a província não é do país");
        }
        if (provinceId.equals(transfers.capitalOf(worldId, country))) {
            return Optional.of("a capital não fica independente");
        }
        long owned = provinces.findByWorldId(worldId).stream()
                .filter(p -> country.getId().equals(p.getCountryId())).count();
        if (owned < 2) {
            return Optional.of("o país precisa ficar com pelo menos uma província");
        }
        if (transfers.inProgress(worldId, provinceId, ignoreBillId)) {
            return Optional.of("já há uma transferência ou independência desta província em andamento");
        }
        return Optional.empty();
    }

    /** A lei passou: a província vira um país sem governo e a eleição de fundação é marcada. */
    public boolean declare(String worldId, WorldCountry country, Bill bill, OffsetDateTime at) {
        String provinceId = bill.getParams();
        if (problem(worldId, country, provinceId, bill.getId()).isPresent()) {
            return false;
        }
        String id = secede(worldId, country, provinceId, at);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("provinceId", provinceId);
        data.put("from", country.getId());
        data.put("countryId", id);
        eventLog.record(worldId, WorldEvent.PROVINCE_INDEPENDENT, null, null, at, data);
        return true;
    }

    /**
     * A província sai do país e vira um país sem governo, em paz por 5 dias;
     * a eleição de fundação abre 72 horas depois. Devolve o id do país novo.
     */
    public String secede(String worldId, WorldCountry country, String provinceId, OffsetDateTime at) {
        String id = newCountryId(worldId);
        String provinceName = transfers.provinceNameOf(worldId, provinceId);
        countries.save(WorldCountry.independent(worldId, id, provinceName + " (Independente)", provinceId, at));
        countries.flush();
        provinces.findById(new WorldKey(worldId, provinceId)).orElseThrow().transferTo(id);
        governors.findById(new ProvinceGovernor.Key(worldId, provinceId)).ifPresent(governor -> {
            governors.delete(governor);
            governors.flush();
        });
        var politics = rules.politics();
        OffsetDateTime starts = at.plus(rules.gameMinutes(politics.foundingDelayHours() * 60L));
        elections.save(new FoundingElection(UUID.randomUUID().toString(), worldId, id, provinceId, starts,
                starts.plus(rules.gameMinutes(politics.foundingVotingHours() * 60L))));
        return id;
    }

    /** Fecha a eleição de fundação vencida: funda o país ou adia. */
    public void settle(World world, WorldCountry country, OffsetDateTime now) {
        FoundingElection election = elections
                .findFirstByWorldIdAndCountryIdAndClosedAtIsNull(world.getId(), country.getId()).orElse(null);
        var politics = rules.politics();
        while (election != null && !now.isBefore(election.getVotingEndsAt())) {
            OffsetDateTime end = election.getVotingEndsAt();
            Map<String, Long> tally = tally(world.getId(), election);
            Optional<String> winner = tally.entrySet().stream()
                    .max(Map.Entry.<String, Long>comparingByValue()
                            .thenComparing(e -> partyFoundedAt(world.getId(), e.getKey()),
                                    Comparator.reverseOrder()))
                    .map(Map.Entry::getKey);
            if (winner.isEmpty()) {
                votes.deleteAll(votes.findByElectionId(election.getId()));
                OffsetDateTime starts = end.plus(rules.gameMinutes(politics.foundingRetryDays() * 24L * 60))
                        .minus(rules.gameMinutes(politics.foundingVotingHours() * 60L));
                election.postpone(starts, end.plus(rules.gameMinutes(politics.foundingRetryDays() * 24L * 60)));
                eventLog.record(world.getId(), WorldEvent.FOUNDING_POSTPONED, null, null, end, Map.of(
                        "countryId", country.getId(), "votingEndsAt", election.getVotingEndsAt().toString()));
                continue;
            }
            found(world.getId(), country, election, winner.get(), end);
            election = null;
        }
    }

    /** A eleição de fundação aberta na província, depois de fechar a que venceu (o fechamento fica). */
    @Transactional(noRollbackFor = ResourceNotFoundException.class)
    public FoundingView view(Player viewer, String worldId, String provinceId) {
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        FoundingElection election = settled(world, provinceId, now)
                .orElseThrow(() -> new ResourceNotFoundException("Sem eleição de fundação em " + provinceId));
        return view(worldId, election, viewer.id(), now);
    }

    private Optional<FoundingElection> settled(World world, String provinceId, OffsetDateTime now) {
        Optional<FoundingElection> open = elections
                .findFirstByWorldIdAndProvinceIdAndClosedAtIsNull(world.getId(), provinceId);
        if (open.isEmpty()) {
            return open;
        }
        electionService.lockCountry(world, open.get().getCountryId(), now);
        return elections.findFirstByWorldIdAndProvinceIdAndClosedAtIsNull(world.getId(), provinceId);
    }

    @Transactional
    public FoundingResult vote(Player player, UUID commandId, String worldId, String provinceId,
            String candidateAccountId) {
        String argument = provinceId + ":" + candidateAccountId;
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.FOUNDING_VOTE, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            return new FoundingResult(commandId, WorldCommandResult.Status.DUPLICATE,
                    view(player, worldId, provinceId));
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        FoundingElection election = settled(world, provinceId, now)
                .filter(e -> e.isVotingAt(now))
                .orElseThrow(() -> new WorldRuleException(WorldRuleException.Reason.FOUNDING_NOT_OPEN,
                        "Não há eleição de fundação em votação nesta província"));
        WorldPlayer voter = players.findById(new WorldPlayerKey(worldId, player.id()))
                .filter(WorldPlayer::isActive).orElseThrow(PlayerService::notInWorld);
        if (!provinceId.equals(voter.getLocationProvinceId())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_IN_PROVINCE,
                    "Vota na eleição de fundação quem está na província");
        }
        if (votes.existsById(new FoundingVote.Key(election.getId(), player.id()))) {
            throw new WorldRuleException(WorldRuleException.Reason.ALREADY_VOTED, "Você já votou; o voto não muda");
        }
        if (candidates(worldId, provinceId).stream().noneMatch(c -> c.getAccountId().equals(candidateAccountId))) {
            throw new com.warzation.application.InvalidCommandException("Comando inválido",
                    Map.of("candidateAccountId", "escolha o líder de um partido com sede na província"));
        }
        votes.save(new FoundingVote(election.getId(), player.id(), candidateAccountId, now));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.FOUNDING_VOTE, worldId, argument,
                now));
        return new FoundingResult(commandId, WorldCommandResult.Status.APPLIED,
                view(worldId, election, player.id(), now));
    }

    private FoundingView view(String worldId, FoundingElection election, String viewerId, OffsetDateTime now) {
        List<WorldPlayer> leaders = candidates(worldId, election.getProvinceId());
        Map<String, Long> tally = tally(worldId, election);
        Map<String, String> names = accounts.findAllById(leaders.stream().map(WorldPlayer::getAccountId).toList())
                .stream().collect(Collectors.toMap(Account::getId, Account::getName));
        Map<String, String> partyNames = parties.findAllById(leaders.stream().map(WorldPlayer::getPartyId).toList())
                .stream().collect(Collectors.toMap(Party::getId, Party::getName));
        List<Candidate> list = leaders.stream()
                .map(l -> new Candidate(l.getAccountId(), names.get(l.getAccountId()), partyNames.get(l.getPartyId()),
                        tally.getOrDefault(l.getAccountId(), 0L).intValue()))
                .sorted(Comparator.comparing(Candidate::name, Comparator.nullsLast(String::compareTo)))
                .toList();
        String mine = votes.findById(new FoundingVote.Key(election.getId(), viewerId))
                .map(FoundingVote::getCandidateAccountId).orElse(null);
        boolean here = players.findById(new WorldPlayerKey(worldId, viewerId))
                .filter(p -> p.isActive() && election.getProvinceId().equals(p.getLocationProvinceId()))
                .isPresent();
        String name = countries.findById(new WorldKey(worldId, election.getCountryId())).map(WorldCountry::getName)
                .orElse(election.getCountryId());
        boolean voting = election.isVotingAt(now);
        return new FoundingView(election.getProvinceId(), election.getCountryId(), name,
                election.getVotingStartsAt(), election.getVotingEndsAt(), voting,
                voting && here && mine == null && !list.isEmpty(), mine, list);
    }

    /** Líderes ativos dos partidos com sede na província. */
    private List<WorldPlayer> candidates(String worldId, String provinceId) {
        List<WorldPlayer> leaders = new ArrayList<>();
        for (Party party : parties.findActive(worldId)) {
            if (!provinceId.equals(party.getHqProvinceId())) {
                continue;
            }
            players.findByPartyIdOrderByPartyJoinedAt(party.getId()).stream()
                    .filter(m -> m.isActive() && m.getPartyRole() == PartyRole.LIDER)
                    .findFirst()
                    .ifPresent(leaders::add);
        }
        return leaders;
    }

    /** Votos válidos: em candidatos que ainda concorrem. */
    private Map<String, Long> tally(String worldId, FoundingElection election) {
        Set<String> running = candidates(worldId, election.getProvinceId()).stream()
                .map(WorldPlayer::getAccountId).collect(Collectors.toSet());
        Map<String, Long> tally = new HashMap<>();
        for (FoundingVote vote : votes.findByElectionId(election.getId())) {
            if (running.contains(vote.getCandidateAccountId())) {
                tally.merge(vote.getCandidateAccountId(), 1L, Long::sum);
            }
        }
        return tally;
    }

    private OffsetDateTime partyFoundedAt(String worldId, String leaderId) {
        return players.findById(new WorldPlayerKey(worldId, leaderId))
                .flatMap(p -> p.getPartyId() == null ? Optional.empty() : parties.findById(p.getPartyId()))
                .map(Party::getFoundedAt).orElse(OffsetDateTime.MAX);
    }

    /**
     * Funda o país: o vencedor vira chefe de Estado da república, e ele e
     * quem votou passam a ser cidadãos, deixando cargos no país antigo.
     */
    private void found(String worldId, WorldCountry country, FoundingElection election, String winner,
            OffsetDateTime at) {
        List<String> newcomers = new ArrayList<>();
        newcomers.add(winner);
        votes.findByElectionId(election.getId()).stream().map(FoundingVote::getVoterAccountId)
                .filter(id -> !id.equals(winner)).forEach(newcomers::add);
        for (String accountId : newcomers) {
            players.findById(new WorldPlayerKey(worldId, accountId)).filter(WorldPlayer::isActive).ifPresent(p -> {
                leaveOffices(worldId, accountId);
                p.changeCitizenship(country.getId());
            });
        }
        String provinceName = transfers.provinceNameOf(worldId, election.getProvinceId());
        country.found(provinceName + " (Provisório)", winner, rules.politics().independentParliamentSize(), at);
        independenceWar.awardFounders(worldId, country.getId());
        election.close(winner, at);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", country.getId());
        data.put("head", winner);
        data.put("citizens", newcomers.size());
        eventLog.record(worldId, WorldEvent.COUNTRY_FOUNDED, null, null, at, data);
    }

    /** Quem troca de país deixa chefia, ministério, governo de província e a linha do trono do país antigo. */
    void leaveOffices(String worldId, String accountId) {
        cabinet.findByWorldIdAndAccountId(worldId, accountId).ifPresent(member -> {
            cabinet.delete(member);
            cabinet.flush();
        });
        governors.findByWorldId(worldId).stream().filter(g -> accountId.equals(g.getAccountId()))
                .forEach(governors::delete);
        for (WorldCountry other : countries.findByWorldId(worldId)) {
            if (accountId.equals(other.getHeadAccountId())) {
                other.setHead(null);
            }
            if (accountId.equals(other.getPrimeMinisterAccountId())) {
                other.setPrimeMinister(null);
            }
            if (accountId.equals(other.getHeir1AccountId()) || accountId.equals(other.getHeir2AccountId())) {
                String first = accountId.equals(other.getHeir1AccountId()) ? other.getHeir2AccountId()
                        : other.getHeir1AccountId();
                other.setHeirs(first, null);
            }
        }
    }

    private String newCountryId(String worldId) {
        String id;
        do {
            id = "I" + UUID.randomUUID().toString().replace("-", "").substring(0, 9).toUpperCase();
        } while (countries.findById(new WorldKey(worldId, id)).isPresent());
        return id;
    }
}
