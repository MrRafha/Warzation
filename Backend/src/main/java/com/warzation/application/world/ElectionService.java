package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.politics.Election;
import com.warzation.domain.politics.ElectionCandidate;
import com.warzation.domain.politics.ElectionCandidateRepository;
import com.warzation.domain.politics.ElectionKind;
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.politics.ElectionRepository;
import com.warzation.domain.politics.ElectionVote;
import com.warzation.domain.politics.ElectionVoteRepository;
import com.warzation.domain.politics.Hamilton;
import com.warzation.domain.politics.ParliamentSeat;
import com.warzation.domain.politics.ParliamentSeatRepository;
import com.warzation.domain.politics.Party;
import com.warzation.domain.politics.PartyRepository;
import com.warzation.domain.politics.PartyRole;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Eleições e parlamento (Docs/01, seções 8.1 e 8.4), resolvidos na leitura:
 * cada consulta ou voto num país primeiro aplica o que o relógio já decidiu
 * (congelar candidaturas, fechar votações vencidas, preencher cadeiras vagas),
 * sempre com o país bloqueado. Uma votação vencida fecha no horário marcado,
 * mesmo que ninguém tenha olhado o país naquela hora.
 *
 * <p>Calendário: a primeira eleição abre as candidaturas quando o mundo abre
 * (decisão provisória do Warzation, Docs/01, seção 8.1); a votação dura 24
 * horas e a próxima começa 7 dias depois do fim, com as candidaturas 24
 * horas antes.
 */
@Service
public class ElectionService {

    private final ElectionRepository elections;
    private final ElectionCandidateRepository candidates;
    private final ElectionVoteRepository votes;
    private final Happiness happiness;
    private final ParliamentSeatRepository seats;
    private final PartyRepository parties;
    private final WorldCountryRepository countries;
    private final WorldProvinceRepository provinces;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final GameRules rules;
    private final Clock clock;
    private final Badges badges;
    private final BillResolver billResolver;
    private final PrimeMinisters primeMinisters;
    private final Monarchy monarchy;
    private final Independence independence;
    private final com.warzation.domain.politics.NobleTitleRepository titles;
    private final com.warzation.domain.politics.CabinetMemberRepository cabinet;
    private final com.warzation.domain.politics.ProvinceGovernorRepository governors;
    private final com.warzation.domain.politics.AcademicRequestRepository academicRequests;
    private final com.warzation.domain.politics.BillRepository bills;

    public ElectionService(
            com.warzation.domain.politics.BillRepository bills,
            ElectionRepository elections,
            ElectionCandidateRepository candidates,
            ElectionVoteRepository votes,
            ParliamentSeatRepository seats,
            PartyRepository parties,
            WorldCountryRepository countries,
            WorldProvinceRepository provinces,
            WorldPlayerRepository players,
            AccountRepository accounts,
            WorldCommandRepository commands,
            WorldEventLog eventLog,
            PlayerService playerService,
            GameRules rules,
            Clock clock,
            Badges badges,
            BillResolver billResolver,
            com.warzation.domain.politics.CabinetMemberRepository cabinet,
            com.warzation.domain.politics.ProvinceGovernorRepository governors,
            com.warzation.domain.politics.AcademicRequestRepository academicRequests,
            PrimeMinisters primeMinisters,
            Monarchy monarchy, Independence independence,
            com.warzation.domain.politics.NobleTitleRepository titles, Happiness happiness) {
        this.happiness = happiness;
        this.bills = bills;
        this.primeMinisters = primeMinisters;
        this.monarchy = monarchy;
        this.independence = independence;
        this.titles = titles;
        this.billResolver = billResolver;
        this.cabinet = cabinet;
        this.governors = governors;
        this.academicRequests = academicRequests;
        this.elections = elections;
        this.candidates = candidates;
        this.votes = votes;
        this.seats = seats;
        this.parties = parties;
        this.countries = countries;
        this.provinces = provinces;
        this.players = players;
        this.accounts = accounts;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.rules = rules;
        this.clock = clock;
        this.badges = badges;
    }

    /** Política do país, depois de aplicar o que o relógio já resolveu. */
    @Transactional
    public PoliticsView politics(Player viewer, String worldId, String countryId) {
        World world = playerService.require(worldId);
        WorldCountry country = lockCountry(worldId, countryId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        settle(world, country, now);
        return view(world, country, viewer.id(), now);
    }

    /** Vota num partido: na presidencial, no candidato dele; na parlamentar, na lista. */
    @Transactional
    public VoteResult vote(Player player, UUID commandId, String worldId, String countryId, ElectionKind kind,
            String partyId) {
        String argument = countryId + ":" + kind + ":" + partyId;
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.VOTE, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            return new VoteResult(commandId, WorldCommandResult.Status.DUPLICATE,
                    politics(player, worldId, countryId));
        }
        World world = playerService.require(worldId);
        WorldCountry country = lockCountry(worldId, countryId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        settle(world, country, now);

        Election election = elections
                .findFirstByWorldIdAndCountryIdAndClosedAtIsNullOrderByVotingStartsAt(worldId, countryId)
                .filter(e -> e.isVotingAt(now))
                .orElseThrow(() -> new WorldRuleException(WorldRuleException.Reason.ELECTION_NOT_OPEN,
                        "Não há votação aberta neste país agora"));
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id()))
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        if (!countryId.equals(me.getCitizenshipCountryId())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_CITIZEN,
                    "Só cidadãos votam na eleição do país");
        }
        int voteLevel = rules.politics().voteLevel();
        if (me.getLevel() < voteLevel) {
            throw new WorldRuleException(WorldRuleException.Reason.LEVEL_REQUIRED,
                    "Votar exige nível " + voteLevel + "; você está no " + me.getLevel());
        }
        if (votes.existsById(new ElectionVote.Key(election.getId(), kind, player.id()))) {
            throw new WorldRuleException(WorldRuleException.Reason.ALREADY_VOTED,
                    "Você já votou nesta eleição " + kind.name().toLowerCase() + "; o voto não muda");
        }
        boolean running = candidates.findById(new ElectionCandidate.Key(election.getId(), kind, partyId))
                .filter(c -> kind == ElectionKind.PARLAMENTAR || c.getAccountId() != null)
                .isPresent();
        if (!running) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_A_CANDIDATE,
                    "Esse partido não concorre nesta eleição");
        }
        votes.saveAndFlush(new ElectionVote(election.getId(), kind, player.id(), partyId, now));
        if (country.getGovernmentForm() == GovernmentForm.MONARQUIA_CONSTITUCIONAL
                && player.id().equals(country.getHeadAccountId())) {
            country.monarchVoted(now);
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.VOTE, worldId, argument, now));
        eventLog.record(worldId, WorldEvent.VOTED, player.id(), commandId, now, Map.of(
                "countryId", countryId, "electionId", election.getId(), "kind", kind.name(), "partyId", partyId));
        return new VoteResult(commandId, WorldCommandResult.Status.APPLIED, view(world, country, player.id(), now));
    }

    // -------------------------------------------------------------- resolução

    /** Aplica o calendário até {@code now}: abre, congela e fecha eleições; acerta as cadeiras. */
    /** Há eleição em votação no país (chamar depois de {@link #lockCountry}). */
    boolean inVoting(String worldId, String countryId, OffsetDateTime now) {
        return elections.findFirstByWorldIdAndCountryIdAndClosedAtIsNullOrderByVotingStartsAt(worldId, countryId)
                .filter(e -> !now.isBefore(e.getVotingStartsAt()) && now.isBefore(e.getVotingEndsAt()))
                .isPresent();
    }

    WorldCountry lockCountry(World world, String countryId, OffsetDateTime now) {
        WorldCountry country = lockCountry(world.getId(), countryId);
        settle(world, country, now);
        return country;
    }

    void settle(World world, WorldCountry country, OffsetDateTime now) {
        // A transferência que venceu em outro país abre a aprovação aqui: aquele país fecha as leis antes.
        for (com.warzation.domain.politics.Bill due : bills.findByWorldIdAndStatus(world.getId(),
                com.warzation.domain.politics.Bill.Status.ABERTO)) {
            if (due.getKind() == com.warzation.domain.politics.BillKind.TRANSFERENCIA_DE_PROVINCIA
                    && !due.getEndsAt().isAfter(now) && due.getParams() != null
                    && due.getParams().endsWith(":" + country.getId())
                    && !due.getCountryId().equals(country.getId())) {
                settleOwn(world, lockCountry(world.getId(), due.getCountryId()), now);
            }
        }
        settleOwn(world, country, now);
    }

    private void settleOwn(World world, WorldCountry country, OffsetDateTime now) {
        if (country.isExtinct()) {
            return;
        }
        if (country.isAwaitingFounding()) {
            // Província independente: só a eleição de fundação corre (Docs/01, seção 8.7).
            independence.settle(world, country, now);
            if (country.isAwaitingFounding()) {
                return;
            }
        }
        monarchy.settle(world.getId(), country, now);
        Election current = elections
                .findFirstByWorldIdAndCountryIdAndClosedAtIsNullOrderByVotingStartsAt(world.getId(), country.getId())
                .orElse(null);
        if (current == null) {
            if (country.getGovernmentForm() == GovernmentForm.DITADURA) {
                // Ditadura não tem eleição; só as leis vencidas fecham.
                billResolver.closeDue(world.getId(), country, now);
                return;
            }
            if (country.getFoundedAt() != null) {
                // País nascido de independência: a primeira eleição conta da fundação.
                OffsetDateTime start = country.getFoundedAt()
                        .plus(rules.gameMinutes(rules.politics().electionIntervalDays() * 24L * 60));
                current = open(world, country, start.minus(candidacyDuration()), start);
            } else {
                OffsetDateTime candidacy = world.getOpensAt();
                current = open(world, country, candidacy, candidacy.plus(candidacyDuration()));
            }
        }
        while (true) {
            if (!current.isFrozen() && !now.isBefore(current.getVotingStartsAt())) {
                freeze(current, country);
            }
            if (now.isBefore(current.getVotingEndsAt())) {
                break;
            }
            // Leis que venceram antes do fim da votação fecham com o parlamento antigo.
            billResolver.closeDue(world.getId(), country, current.getVotingEndsAt());
            if (country.getGovernmentForm() == GovernmentForm.DITADURA) {
                // A declaração de ditadura cancelou esta eleição.
                billResolver.closeDue(world.getId(), country, now);
                return;
            }
            close(current, country);
            OffsetDateTime nextStart = current.getVotingEndsAt()
                    .plus(rules.gameMinutes(rules.politics().electionIntervalDays() * 24L * 60));
            current = open(world, country, nextStart.minus(candidacyDuration()), nextStart);
        }
        billResolver.closeDue(world.getId(), country, now);
        settleSeats(world.getId(), country);
    }

    private Election open(World world, WorldCountry country, OffsetDateTime candidacy, OffsetDateTime start) {
        OffsetDateTime end = start.plus(rules.gameMinutes(rules.politics().electionVotingHours() * 60L));
        Election election = elections.save(new Election(UUID.randomUUID().toString(), world.getId(),
                country.getId(), candidacy, start, end, country.getParliamentSize()));
        eventLog.record(world.getId(), WorldEvent.ELECTION_OPENED, null, null, candidacy, Map.of(
                "countryId", country.getId(), "electionId", election.getId(),
                "votingStartsAt", start.toString(), "votingEndsAt", end.toString()));
        return election;
    }

    private java.time.Duration candidacyDuration() {
        return rules.gameMinutes(rules.politics().electionCandidacyHours() * 60L);
    }

    /** Congela as candidaturas: os partidos do país fundados até o início da votação. */
    private void freeze(Election election, WorldCountry country) {
        for (ElectionCandidate candidate : preview(election, country)) {
            candidates.save(candidate);
        }
        election.freeze();
    }

    /**
     * Candidaturas como estariam se a lista congelasse agora (usado na fase de
     * candidatura). O candidato a presidente é o líder do partido; no
     * parlamentarismo, é o vice, ou o membro de maior nível sem o líder e o
     * primeiro-ministro (Docs/01, seção 8.1).
     */
    private List<ElectionCandidate> preview(Election election, WorldCountry country) {
        Map<String, String> owners = owners(election.getWorldId());
        List<ElectionCandidate> result = new ArrayList<>();
        for (Party party : parties.findActive(election.getWorldId())) {
            if (!election.getCountryId().equals(owners.get(party.getHqProvinceId()))
                    || party.getFoundedAt().isAfter(election.getVotingStartsAt())) {
                continue;
            }
            List<WorldPlayer> members = players.findByPartyIdOrderByPartyJoinedAt(party.getId()).stream()
                    .filter(m -> m.isActive() && election.getCountryId().equals(m.getCitizenshipCountryId()))
                    .toList();
            String candidate;
            if (country.getGovernmentForm() == GovernmentForm.MONARQUIA_CONSTITUCIONAL) {
                // Na monarquia só há eleição parlamentar.
                result.add(new ElectionCandidate(election.getId(), ElectionKind.PARLAMENTAR, party.getId(), null));
                continue;
            } else if (country.getGovernmentForm() == GovernmentForm.REPUBLICA_PARLAMENTARISTA) {
                List<WorldPlayer> eligible = members.stream()
                        .filter(m -> m.getPartyRole() != PartyRole.LIDER
                                && !m.getAccountId().equals(country.getPrimeMinisterAccountId()))
                        .toList();
                candidate = eligible.stream().filter(m -> m.getPartyRole() == PartyRole.VICE)
                        .findFirst()
                        .or(() -> eligible.stream().max(Comparator.comparingInt(WorldPlayer::getLevel)
                                .thenComparingLong(WorldPlayer::getXp)))
                        .map(WorldPlayer::getAccountId)
                        .orElse(null);
            } else {
                candidate = members.stream().filter(m -> m.getPartyRole() == PartyRole.LIDER)
                        .map(WorldPlayer::getAccountId)
                        .findFirst()
                        .orElse(null);
            }
            result.add(new ElectionCandidate(election.getId(), ElectionKind.PRESIDENCIAL, party.getId(), candidate));
            result.add(new ElectionCandidate(election.getId(), ElectionKind.PARLAMENTAR, party.getId(), null));
        }
        return result;
    }

    /**
     * Fecha a votação no horário marcado. Conta só votos de candidaturas que
     * continuam válidas; presidente é o mais votado (empate por sorteio, sem
     * votos válidos o atual continua); as cadeiras saem pelo método Hamilton.
     */
    private void close(Election election, WorldCountry country) {
        String worldId = election.getWorldId();
        String countryId = election.getCountryId();
        Map<String, String> owners = owners(worldId);
        List<ElectionCandidate> running = candidates.findByElectionId(election.getId());
        Map<String, Party> partyById = parties.findAllById(running.stream().map(ElectionCandidate::getPartyId)
                .collect(Collectors.toSet())).stream().collect(Collectors.toMap(Party::getId, Function.identity()));

        Map<ElectionKind, Map<String, Long>> counts = new EnumMap<>(ElectionKind.class);
        for (ElectionVote vote : votes.findByElectionIdOrderByVotedAt(election.getId())) {
            counts.computeIfAbsent(vote.getKind(), k -> new HashMap<>()).merge(vote.getPartyId(), 1L, Long::sum);
        }

        // Presidencial.
        Map<String, Long> presidential = new LinkedHashMap<>();
        for (ElectionCandidate candidate : running) {
            if (candidate.getKind() != ElectionKind.PRESIDENCIAL) {
                continue;
            }
            Party party = partyById.get(candidate.getPartyId());
            boolean valid = candidate.getAccountId() != null && partyStands(party, countryId, owners)
                    && stillStands(worldId, candidate.getAccountId(), party, country);
            long count = counts.getOrDefault(ElectionKind.PRESIDENCIAL, Map.of()).getOrDefault(party == null
                    ? candidate.getPartyId() : party.getId(), 0L);
            candidate.result(valid ? count : null, null);
            if (valid && count > 0) {
                presidential.put(candidate.getAccountId(), count);
            }
        }
        String president = null;
        if (!presidential.isEmpty()) {
            long best = presidential.values().stream().mapToLong(Long::longValue).max().orElseThrow();
            List<String> tied = presidential.entrySet().stream()
                    .filter(e -> e.getValue() == best)
                    .map(Map.Entry::getKey)
                    .sorted()
                    .toList();
            // Sorteio reproduzível: a mesma eleição sorteia sempre o mesmo vencedor.
            president = tied.get(Math.floorMod(election.getId().hashCode(), tied.size()));
            country.setHead(president);
            // Novo chefe de Estado na república: todos os ministérios ficam vagos, mesmo se for a mesma pessoa.
            // No parlamentarismo, o gabinete fica (Docs/01, seção 8.1).
            if (country.getGovernmentForm() == GovernmentForm.REPUBLICA) {
                cabinet.deleteAll(cabinet.findByWorldIdAndCountryId(country.getWorldId(), countryId));
            }
        }

        // Parlamentar.
        List<Hamilton.Entry> entries = new ArrayList<>();
        Map<String, ElectionCandidate> lists = new LinkedHashMap<>();
        for (ElectionCandidate candidate : running) {
            if (candidate.getKind() != ElectionKind.PARLAMENTAR) {
                continue;
            }
            Party party = partyById.get(candidate.getPartyId());
            if (!partyStands(party, countryId, owners)) {
                candidate.result(null, 0);
                continue;
            }
            long count = counts.getOrDefault(ElectionKind.PARLAMENTAR, Map.of()).getOrDefault(party.getId(), 0L);
            entries.add(new Hamilton.Entry(party.getId(), count, party.getFoundedAt().toEpochSecond()));
            lists.put(party.getId(), candidate);
        }
        Map<String, Integer> won = Hamilton.allocate(entries, election.getSeats());
        lists.forEach((partyId, candidate) -> candidate.result(
                entries.stream().filter(e -> e.id().equals(partyId)).findFirst().orElseThrow().votes(),
                won.getOrDefault(partyId, 0)));
        if (!won.isEmpty()) {
            // O parlamento novo substitui o antigo; sem votos válidos, o antigo continua.
            seats.deleteAll(seats.findByWorldIdAndCountryIdOrderBySeatNo(worldId, countryId));
            seats.flush();
            int seatNo = 1;
            List<Map.Entry<String, Integer>> ordered = new ArrayList<>(won.entrySet());
            ordered.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
            for (Map.Entry<String, Integer> entry : ordered) {
                for (int i = 0; i < entry.getValue(); i++) {
                    seats.save(new ParliamentSeat(worldId, countryId, seatNo++, entry.getKey()));
                }
            }
            seats.flush();
        }

        if (country.getGovernmentForm().parliamentary()) {
            // Depois de cada eleição, o primeiro-ministro sai do parlamento novo; sem ninguém que possa, o atual fica.
            seats.flush();
            String primeMinister = primeMinisters.choose(worldId, country, election).orElse(null);
            if (primeMinister != null) {
                billResolver.changePrimeMinister(worldId, country, primeMinister, election.getVotingEndsAt());
            }
        }
        election.close(election.getVotingEndsAt(), president);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", countryId);
        data.put("electionId", election.getId());
        data.put("president", president);
        data.put("seats", won);
        eventLog.record(worldId, WorldEvent.ELECTION_CLOSED, null, null, election.getVotingEndsAt(), data);
        if (president != null) {
            badges.check(worldId, president, election.getVotingEndsAt());
        }
    }

    private static boolean partyStands(Party party, String countryId, Map<String, String> owners) {
        return party != null && !party.isDissolved() && countryId.equals(owners.get(party.getHqProvinceId()));
    }

    /**
     * O candidato a presidente continua válido: membro ativo e cidadão; líder
     * do partido na república; no parlamentarismo, nem líder nem primeiro-ministro.
     */
    private boolean stillStands(String worldId, String accountId, Party party, WorldCountry country) {
        boolean parliamentary = country.getGovernmentForm() == GovernmentForm.REPUBLICA_PARLAMENTARISTA;
        return players.findById(new WorldPlayerKey(worldId, accountId))
                .filter(p -> p.isActive() && party.getId().equals(p.getPartyId())
                        && country.getId().equals(p.getCitizenshipCountryId()))
                .filter(p -> parliamentary
                        ? p.getPartyRole() != PartyRole.LIDER && !accountId.equals(country.getPrimeMinisterAccountId())
                        : p.getPartyRole() == PartyRole.LIDER)
                .isPresent();
    }

    /**
     * Cadeira de quem saiu do partido, deixou o mundo ou mudou de cidadania
     * fica vaga; vagas vão para os membros cidadãos de nível mínimo ainda sem
     * cadeira, por nível e XP. O presidente do parlamentarismo não é deputado.
     */
    private void settleSeats(String worldId, WorldCountry country) {
        String countryId = country.getId();
        // O presidente do parlamentarismo e os herdeiros do monarca não são deputados.
        Set<String> barred = new HashSet<>();
        if (country.getGovernmentForm() == GovernmentForm.REPUBLICA_PARLAMENTARISTA
                && country.getHeadAccountId() != null) {
            barred.add(country.getHeadAccountId());
        }
        if (country.getHeir1AccountId() != null) {
            barred.add(country.getHeir1AccountId());
        }
        if (country.getHeir2AccountId() != null) {
            barred.add(country.getHeir2AccountId());
        }
        List<ParliamentSeat> all = seats.findByWorldIdAndCountryIdOrderBySeatNo(worldId, countryId);
        if (all.isEmpty()) {
            return;
        }
        int seatLevel = rules.politics().seatLevel();
        Map<String, List<ParliamentSeat>> byParty = new LinkedHashMap<>();
        all.forEach(seat -> byParty.computeIfAbsent(seat.getPartyId(), k -> new ArrayList<>()).add(seat));
        for (Map.Entry<String, List<ParliamentSeat>> entry : byParty.entrySet()) {
            String partyId = entry.getKey();
            List<WorldPlayer> members = players.findByPartyIdOrderByPartyJoinedAt(partyId);
            Set<String> eligible = new HashSet<>();
            members.stream()
                    .filter(m -> m.isActive() && countryId.equals(m.getCitizenshipCountryId())
                            && !barred.contains(m.getAccountId()))
                    .forEach(m -> eligible.add(m.getAccountId()));
            Set<String> seated = new HashSet<>();
            for (ParliamentSeat seat : entry.getValue()) {
                if (seat.getAccountId() != null && !eligible.contains(seat.getAccountId())) {
                    seat.occupy(null);
                }
                if (seat.getAccountId() != null) {
                    seated.add(seat.getAccountId());
                }
            }
            List<String> waiting = members.stream()
                    .filter(m -> eligible.contains(m.getAccountId()) && !seated.contains(m.getAccountId())
                            && m.getLevel() >= seatLevel)
                    .sorted(Comparator.comparingInt(WorldPlayer::getLevel).reversed()
                            .thenComparing(Comparator.comparingLong(WorldPlayer::getXp).reversed())
                            .thenComparing(WorldPlayer::getAccountId))
                    .map(WorldPlayer::getAccountId)
                    .toList();
            int next = 0;
            for (ParliamentSeat seat : entry.getValue()) {
                if (seat.getAccountId() == null && next < waiting.size()) {
                    seat.occupy(waiting.get(next++));
                }
            }
        }
    }

    // ---------------------------------------------------------------- leitura

    private PoliticsView view(World world, WorldCountry country, String viewerId, OffsetDateTime now) {
        String worldId = world.getId();
        String countryId = country.getId();
        Election current = elections
                .findFirstByWorldIdAndCountryIdAndClosedAtIsNullOrderByVotingStartsAt(worldId, countryId)
                .orElse(null);
        Election last = elections
                .findFirstByWorldIdAndCountryIdAndClosedAtIsNotNullOrderByVotingStartsAtDesc(worldId, countryId)
                .orElse(null);
        List<ElectionVote> currentVotes = current == null ? List.of()
                : votes.findByElectionIdOrderByVotedAt(current.getId());
        List<ElectionVote> lastVotes = last == null ? List.of() : votes.findByElectionIdOrderByVotedAt(last.getId());
        List<ElectionCandidate> currentCandidates = current == null ? List.of() : current.isFrozen()
                ? candidates.findByElectionId(current.getId()) : preview(current, country);
        List<ElectionCandidate> lastCandidates = last == null ? List.of() : candidates.findByElectionId(last.getId());
        List<ParliamentSeat> seatList = seats.findByWorldIdAndCountryIdOrderBySeatNo(worldId, countryId);

        List<String> accountIds = new ArrayList<>();
        accountIds.add(country.getHeadAccountId());
        accountIds.add(country.getPrimeMinisterAccountId());
        accountIds.add(country.getHeir1AccountId());
        accountIds.add(country.getHeir2AccountId());
        List<com.warzation.domain.politics.NobleTitle> nobles =
                country.getGovernmentForm() == GovernmentForm.MONARQUIA_CONSTITUCIONAL
                        ? titles.findByWorldIdAndCountryIdOrderByGrantedAt(worldId, countryId) : List.of();
        nobles.forEach(t -> accountIds.add(t.getAccountId()));
        if (last != null) {
            accountIds.add(last.getPresidentAccountId());
        }
        Set<String> partyIds = new HashSet<>();
        for (List<ElectionCandidate> list : List.of(currentCandidates, lastCandidates)) {
            list.forEach(c -> {
                accountIds.add(c.getAccountId());
                partyIds.add(c.getPartyId());
            });
        }
        currentVotes.forEach(v -> accountIds.add(v.getVoterAccountId()));
        lastVotes.forEach(v -> accountIds.add(v.getVoterAccountId()));
        seatList.forEach(seat -> {
            accountIds.add(seat.getAccountId());
            partyIds.add(seat.getPartyId());
        });
        List<com.warzation.domain.politics.CabinetMember> ministers =
                cabinet.findByWorldIdAndCountryId(worldId, countryId);
        ministers.forEach(m -> accountIds.add(m.getAccountId()));
        List<String> countryProvinces = provinces.findByWorldId(worldId).stream()
                .filter(p -> p.getCountryId().equals(countryId))
                .map(WorldProvince::getId)
                .sorted()
                .toList();
        Map<String, String> governorOf = new HashMap<>();
        governors.findByWorldId(worldId).stream()
                .filter(g -> countryProvinces.contains(g.getProvinceId()))
                .forEach(g -> governorOf.put(g.getProvinceId(), g.getAccountId()));
        accountIds.addAll(governorOf.values());
        boolean approver = viewerId.equals(country.getRulerAccountId()) || ministers.stream().anyMatch(m ->
                m.getRole() == com.warzation.domain.politics.CabinetRole.EDUCACAO
                        && m.getAccountId().equals(viewerId));
        List<com.warzation.domain.politics.AcademicRequest> pending = !approver ? List.of()
                : academicRequests.findByWorldIdOrderByRequestedAt(worldId).stream()
                        .filter(r -> countryProvinces.contains(r.getProvinceId()))
                        .toList();
        pending.forEach(r -> accountIds.add(r.getAccountId()));
        Map<String, String> names = names(accountIds);
        Map<String, String> partyNames = parties.findAllById(partyIds).stream()
                .collect(Collectors.toMap(Party::getId, Party::getName));
        Function<String, PoliticsView.Person> person =
                id -> id == null ? null : new PoliticsView.Person(id, names.get(id));

        Map<ElectionKind, String> mine = new EnumMap<>(ElectionKind.class);
        currentVotes.stream()
                .filter(v -> v.getVoterAccountId().equals(viewerId))
                .forEach(v -> mine.put(v.getKind(), v.getPartyId()));

        Map<String, List<ParliamentSeat>> benches = new LinkedHashMap<>();
        seatList.forEach(seat -> benches.computeIfAbsent(seat.getPartyId(), k -> new ArrayList<>()).add(seat));
        List<PoliticsView.Bench> parliament = benches.entrySet().stream()
                .map(e -> new PoliticsView.Bench(e.getKey(), partyNames.get(e.getKey()), e.getValue().size(),
                        e.getValue().stream().map(ParliamentSeat::getAccountId).filter(Objects::nonNull)
                                .map(person).toList(),
                        (int) e.getValue().stream().filter(seat -> seat.getAccountId() == null).count()))
                .toList();

        return new PoliticsView(countryId, country.getName(), country.getGovernmentForm(),
                person.apply(country.getHeadAccountId()), person.apply(country.getPrimeMinisterAccountId()),
                billResolver.formLockedUntil(country), country.getParliamentSize(),
                current == null ? null
                        : electionView(current, currentCandidates, currentVotes, now, person, partyNames),
                last == null ? null : electionView(last, lastCandidates, lastVotes, now, person, partyNames),
                new PoliticsView.Parliament(seatList.size(), parliament),
                mine,
                taxes(country),
                ministers.stream().collect(Collectors.toMap(com.warzation.domain.politics.CabinetMember::getRole,
                        m -> person.apply(m.getAccountId()), (a, b) -> a,
                        () -> new EnumMap<>(com.warzation.domain.politics.CabinetRole.class))),
                countryProvinces.stream()
                        .map(id -> new PoliticsView.Governor(id, playerService.provinceName(world, id),
                                person.apply(governorOf.get(id))))
                        .toList(),
                pending.stream()
                        .map(r -> new PoliticsView.AcademicPending(person.apply(r.getAccountId()),
                                r.getProvinceId(), playerService.provinceName(world, r.getProvinceId()),
                                r.getRequestedAt()))
                        .toList(),
                country.getGovernmentForm() != GovernmentForm.MONARQUIA_CONSTITUCIONAL ? null
                        : new PoliticsView.MonarchyView(country.getDynastyPrestige(),
                                person.apply(country.getHeir1AccountId()), person.apply(country.getHeir2AccountId()),
                                monarchy.regent(country, now).map(person).orElse(null),
                                country.getMonarchActiveAt(),
                                nobles.stream().map(t -> new PoliticsView.Noble(person.apply(t.getAccountId()),
                                        t.getRank())).toList()),
                country.isBordersClosed(), country.isPressCensored(), happiness.view(country));
    }

    static Map<com.warzation.domain.economy.FactoryType, Integer> taxes(WorldCountry country) {
        Map<com.warzation.domain.economy.FactoryType, Integer> taxes =
                new EnumMap<>(com.warzation.domain.economy.FactoryType.class);
        for (com.warzation.domain.economy.FactoryType type : com.warzation.domain.economy.FactoryType.values()) {
            taxes.put(type, country.tax(type));
        }
        return taxes;
    }

    private static PoliticsView.ElectionView electionView(Election election, List<ElectionCandidate> running,
            List<ElectionVote> cast, OffsetDateTime now, Function<String, PoliticsView.Person> person,
            Map<String, String> partyNames) {
        boolean closed = election.getClosedAt() != null;
        PoliticsView.Phase phase = closed ? PoliticsView.Phase.ENCERRADA
                : election.isVotingAt(now) ? PoliticsView.Phase.VOTACAO : PoliticsView.Phase.CANDIDATURA;
        Map<ElectionKind, List<PoliticsView.Candidate>> byKind = new EnumMap<>(ElectionKind.class);
        for (ElectionCandidate candidate : running) {
            List<PoliticsView.Voter> voters = cast.stream()
                    .filter(v -> v.getKind() == candidate.getKind() && v.getPartyId().equals(candidate.getPartyId()))
                    .map(v -> {
                        PoliticsView.Person who = person.apply(v.getVoterAccountId());
                        return new PoliticsView.Voter(who.accountId(), who.name(), v.getVotedAt());
                    })
                    .toList();
            boolean standing = candidate.getKind() == ElectionKind.PARLAMENTAR || candidate.getAccountId() != null;
            boolean valid = standing && (!closed || candidate.getVotes() != null);
            long count = closed && candidate.getVotes() != null ? candidate.getVotes() : voters.size();
            byKind.computeIfAbsent(candidate.getKind(), k -> new ArrayList<>()).add(new PoliticsView.Candidate(
                    candidate.getPartyId(), partyNames.get(candidate.getPartyId()),
                    person.apply(candidate.getAccountId()), count, closed ? candidate.getSeats() : null, valid,
                    voters));
        }
        Comparator<PoliticsView.Candidate> order = Comparator.comparingLong(PoliticsView.Candidate::votes).reversed()
                .thenComparing(PoliticsView.Candidate::partyName, Comparator.nullsLast(Comparator.naturalOrder()));
        byKind.values().forEach(list -> list.sort(order));
        return new PoliticsView.ElectionView(election.getId(), phase, election.getCandidacyAt(),
                election.getVotingStartsAt(), election.getVotingEndsAt(), election.getSeats(),
                person.apply(election.getPresidentAccountId()),
                byKind.getOrDefault(ElectionKind.PRESIDENCIAL, List.of()),
                byKind.getOrDefault(ElectionKind.PARLAMENTAR, List.of()));
    }

    private Map<String, String> owners(String worldId) {
        return provinces.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldProvince::getId, WorldProvince::getCountryId));
    }

    /** Cidadãos ativos do país, do maior nível para o menor: quem pode ser nomeado ministro ou governador. */
    @Transactional(readOnly = true)
    public List<PoliticsView.Citizen> citizens(String worldId, String countryId) {
        playerService.require(worldId);
        List<WorldPlayer> citizens = players.findActive(worldId).stream()
                .filter(p -> countryId.equals(p.getCitizenshipCountryId()))
                .toList();
        Map<String, String> names = names(citizens.stream().map(WorldPlayer::getAccountId).toList());
        return citizens.stream()
                .map(p -> new PoliticsView.Citizen(p.getAccountId(), names.get(p.getAccountId()), p.getLevel()))
                .sorted(Comparator.comparingInt(PoliticsView.Citizen::level).reversed()
                        .thenComparing(PoliticsView.Citizen::name, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private Map<String, String> names(Collection<String> accountIds) {
        return accounts.findAllById(new TreeSet<>(accountIds.stream().filter(Objects::nonNull).toList())).stream()
                .collect(Collectors.toMap(Account::getId, Account::getName));
    }

    private WorldCountry lockCountry(String worldId, String countryId) {
        return countries.findByIdForUpdate(worldId, countryId)
                .orElseThrow(() -> new ResourceNotFoundException("País " + countryId + " não encontrado"));
    }
}
