package com.warzation.application.world;

import com.warzation.application.rules.GameRules;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.Election;
import com.warzation.domain.politics.ElectionCandidate;
import com.warzation.domain.politics.ElectionCandidateRepository;
import com.warzation.domain.politics.ElectionKind;
import com.warzation.domain.politics.ElectionRepository;
import com.warzation.domain.politics.Party;
import com.warzation.domain.politics.PartyRepository;
import com.warzation.domain.politics.PartyRole;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Primeiro-ministro do parlamentarismo e da monarquia (Docs/01, seção 8.1):
 * o líder do partido com mais cadeiras na última eleição, ou quem o
 * substitui; e as condições do candidato a cargo por lei (moção de censura,
 * e depois monarca e herdeiro).
 */
@Component
public class PrimeMinisters {

    private final ElectionRepository elections;
    private final ElectionCandidateRepository candidates;
    private final PartyRepository parties;
    private final WorldPlayerRepository players;
    private final WorldCountryRepository countries;
    private final WorldProvinceRepository provinces;
    private final AccountRepository accounts;
    private final CabinetMemberRepository cabinet;
    private final GameRules rules;

    public PrimeMinisters(ElectionRepository elections, ElectionCandidateRepository candidates,
            PartyRepository parties, WorldPlayerRepository players, WorldCountryRepository countries,
            WorldProvinceRepository provinces, AccountRepository accounts, CabinetMemberRepository cabinet,
            GameRules rules) {
        this.elections = elections;
        this.candidates = candidates;
        this.parties = parties;
        this.players = players;
        this.countries = countries;
        this.provinces = provinces;
        this.accounts = accounts;
        this.cabinet = cabinet;
        this.rules = rules;
    }

    /**
     * Pelo último resultado do parlamento: partidos por cadeiras, depois votos,
     * depois o fundado antes. Em cada um, o líder; se ele não pode, o vice; sem
     * vice, o membro ativo de maior nível; sem ninguém, o partido seguinte.
     */
    public Optional<String> choose(String worldId, WorldCountry country) {
        return elections
                .findFirstByWorldIdAndCountryIdAndClosedAtIsNotNullOrderByVotingStartsAtDesc(worldId, country.getId())
                .flatMap(last -> choose(worldId, country, last));
    }

    /** Pelo resultado da eleição dada (a que acaba de ser apurada). */
    public Optional<String> choose(String worldId, WorldCountry country, Election election) {
        List<ElectionCandidate> lists = candidates.findByElectionId(election.getId()).stream()
                .filter(c -> c.getKind() == ElectionKind.PARLAMENTAR && c.getSeats() != null && c.getSeats() > 0)
                .toList();
        Map<String, Party> partyById = parties.findAllById(lists.stream().map(ElectionCandidate::getPartyId)
                .toList()).stream().collect(Collectors.toMap(Party::getId, Function.identity()));
        Map<String, String> owners = provinces.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldProvince::getId, WorldProvince::getCountryId));
        List<ElectionCandidate> ordered = lists.stream()
                .filter(c -> partyById.containsKey(c.getPartyId()))
                .sorted(Comparator.comparing((ElectionCandidate c) -> c.getSeats()).reversed()
                        .thenComparing(Comparator.comparing((ElectionCandidate c) -> c.getVotes() == null ? 0L
                                : c.getVotes()).reversed())
                        .thenComparing(c -> partyById.get(c.getPartyId()).getFoundedAt()))
                .toList();
        for (ElectionCandidate list : ordered) {
            Party party = partyById.get(list.getPartyId());
            if (party.isDissolved() || !country.getId().equals(owners.get(party.getHqProvinceId()))) {
                continue;
            }
            Optional<String> chosen = fromParty(worldId, country, party.getId());
            if (chosen.isPresent()) {
                return chosen;
            }
        }
        return Optional.empty();
    }

    private Optional<String> fromParty(String worldId, WorldCountry country, String partyId) {
        List<WorldPlayer> members = players.findByPartyIdOrderByPartyJoinedAt(partyId).stream()
                .filter(m -> canLead(worldId, country, m))
                .toList();
        for (PartyRole role : List.of(PartyRole.LIDER, PartyRole.VICE)) {
            Optional<String> found = members.stream().filter(m -> m.getPartyRole() == role)
                    .map(WorldPlayer::getAccountId).findFirst();
            if (found.isPresent()) {
                return found;
            }
        }
        return members.stream()
                .max(Comparator.comparingInt(WorldPlayer::getLevel).thenComparingLong(WorldPlayer::getXp))
                .map(WorldPlayer::getAccountId);
    }

    /** Pode chefiar o governo: cidadão ativo, não é o chefe de Estado e não chefia outro país. */
    private boolean canLead(String worldId, WorldCountry country, WorldPlayer player) {
        return player.isActive() && country.getId().equals(player.getCitizenshipCountryId())
                && !player.getAccountId().equals(country.getHeadAccountId())
                && !isHeir(country, player.getAccountId())
                && !leadsAnotherCountry(worldId, country.getId(), player.getAccountId());
    }

    public static boolean isHeir(WorldCountry country, String accountId) {
        return accountId.equals(country.getHeir1AccountId()) || accountId.equals(country.getHeir2AccountId());
    }

    /**
     * Candidato a cargo por lei (monarca, herdeiro, primeiro-ministro por moção):
     * cidadão ativo, nível mínimo, conta com idade mínima, não é o chefe de
     * Estado e não chefia outro país. Devolve o motivo se não pode; vazio se pode.
     */
    public Optional<String> officeCandidateProblem(String worldId, WorldCountry country, String accountId,
            OffsetDateTime now) {
        return officeCandidateProblem(worldId, country, accountId, now, false);
    }

    /** Com {@code headAllowed}, o chefe de Estado atual também pode (candidato a monarca). */
    public Optional<String> officeCandidateProblem(String worldId, WorldCountry country, String accountId,
            OffsetDateTime now, boolean headAllowed) {
        var politics = rules.politics();
        WorldPlayer player = players.findById(new WorldPlayerKey(worldId, accountId)).orElse(null);
        if (player == null || !player.isActive() || !country.getId().equals(player.getCitizenshipCountryId())) {
            return Optional.of("precisa ser cidadão ativo do país");
        }
        if (!headAllowed && accountId.equals(country.getHeadAccountId())) {
            return Optional.of("o chefe de Estado não pode");
        }
        if (leadsAnotherCountry(worldId, country.getId(), accountId)) {
            return Optional.of("já chefia outro país");
        }
        if (player.getLevel() < politics.officeCandidateLevel()) {
            return Optional.of("precisa de nível " + politics.officeCandidateLevel() + " ou mais");
        }
        boolean oldEnough = accounts.findById(accountId)
                .map(a -> !a.getCreatedAt().plusDays(politics.officeCandidateAccountDays()).isAfter(now))
                .orElse(false);
        if (!oldEnough) {
            return Optional.of("a conta precisa ter " + politics.officeCandidateAccountDays() + " dias ou mais");
        }
        return Optional.empty();
    }

    /** Chefe de Estado ou primeiro-ministro de outro país. */
    private boolean leadsAnotherCountry(String worldId, String countryId, String accountId) {
        return countries.findByWorldId(worldId).stream()
                .filter(c -> !c.getId().equals(countryId))
                .anyMatch(c -> accountId.equals(c.getHeadAccountId())
                        || accountId.equals(c.getPrimeMinisterAccountId()) || isHeir(c, accountId));
    }

    /** Põe o primeiro-ministro no cargo; quem chefia o governo deixa o ministério que tinha. */
    public void appoint(String worldId, WorldCountry country, String accountId) {
        country.setPrimeMinister(accountId);
        if (accountId != null) {
            cabinet.findByWorldIdAndAccountId(worldId, accountId)
                    .filter(member -> member.getCountryId().equals(country.getId()))
                    .ifPresent(member -> {
                        cabinet.delete(member);
                        cabinet.flush();
                    });
        }
    }
}
