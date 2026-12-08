package com.warzation.application.world;

import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.economy.FactoryRepository;
import com.warzation.domain.military.WarParticipantRepository;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.ParliamentSeatRepository;
import com.warzation.domain.politics.Party;
import com.warzation.domain.politics.PartyRepository;
import com.warzation.domain.politics.PartyRole;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.skill.Passive;
import com.warzation.domain.skill.Skill;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Perfil público de um jogador (Docs/01, seção 13.3, página Oyuncu Profili).
 * Não mostra saldo nem diamantes: esses só o próprio jogador vê, em
 * {@code GET /me}.
 */
@Service
public class ProfileService {

    public record Place(String id, String name) {
    }

    /** Cargo político: chefe de Estado, primeiro-ministro, ministro, governador ou deputado. */
    public record Office(String kind, String role, Place country, Place province) {
    }

    public record PartyInfo(String id, String name, String acronym, boolean leader) {
    }

    public record Academic(Place province) {
    }

    public record War(long wins, long losses, long wars) {
    }

    public record Profile(String accountId, String name, boolean self, String playerClass, Place citizenship,
            Place location, long rank, int level, long xp, long xpToNextLevel, long totalXp, List<Office> offices,
            PartyInfo party, Map<String, Integer> skills, Map<String, Integer> passives, Academic academic,
            int factories, long reputation, OffsetDateTime joinedAt, War war, List<Badges.Earned> badges) {
    }

    /** Resultado da busca de jogador por nome. */
    public record Found(String accountId, String name, int level, Place citizenship) {
    }

    private static final int SEARCH_LIMIT = 20;

    private final PlayerService playerService;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final WorldCountryRepository countries;
    private final CabinetMemberRepository cabinet;
    private final ProvinceGovernorRepository governors;
    private final ParliamentSeatRepository seats;
    private final PartyRepository parties;
    private final FactoryRepository factories;
    private final WarParticipantRepository participants;
    private final Badges badges;
    private final GameRules rules;
    private final Clock clock;

    public ProfileService(PlayerService playerService, WorldPlayerRepository players, AccountRepository accounts,
            WorldCountryRepository countries, CabinetMemberRepository cabinet, ProvinceGovernorRepository governors,
            ParliamentSeatRepository seats, PartyRepository parties, FactoryRepository factories,
            WarParticipantRepository participants, Badges badges, GameRules rules, Clock clock) {
        this.playerService = playerService;
        this.players = players;
        this.accounts = accounts;
        this.countries = countries;
        this.cabinet = cabinet;
        this.governors = governors;
        this.seats = seats;
        this.parties = parties;
        this.factories = factories;
        this.participants = participants;
        this.badges = badges;
        this.rules = rules;
        this.clock = clock;
    }

    /** Perfil de um jogador que está ou já esteve no mundo. */
    @Transactional(readOnly = true)
    public Profile profile(String viewerId, String worldId, String accountId) {
        World world = playerService.require(worldId);
        WorldPlayer them = players.findById(new WorldPlayerKey(worldId, accountId))
                .orElseThrow(() -> new ResourceNotFoundException("Jogador não encontrado neste mundo: " + accountId));
        OffsetDateTime now = OffsetDateTime.now(clock);
        String name = accounts.findById(accountId).map(Account::getName).orElse(accountId);
        Map<String, WorldCountry> countryById = countries.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldCountry::getId, Function.identity()));
        Function<String, Place> country = id -> id == null ? null
                : new Place(id, countryById.containsKey(id) ? countryById.get(id).getName() : id);
        Function<String, Place> province = id -> id == null ? null
                : new Place(id, playerService.provinceName(world, id));

        Map<String, Integer> skills = new LinkedHashMap<>();
        for (Skill skill : Skill.values()) {
            skills.put(skill.name(), them.skillAt(skill, now));
        }
        Map<String, Integer> passives = new LinkedHashMap<>();
        for (Passive passive : Passive.values()) {
            passives.put(passive.name(), them.passive(passive));
        }
        PartyInfo party = them.getPartyId() == null ? null
                : parties.findByWorldIdAndId(worldId, them.getPartyId())
                        .map(p -> partyInfo(p, them.getPartyRole()))
                        .orElse(null);
        return new Profile(accountId, name, accountId.equals(viewerId),
                them.getPlayerClass() == null ? null : them.getPlayerClass().name(),
                country.apply(them.getCitizenshipCountryId()), province.apply(them.locationAt(now)),
                rank(worldId, them), them.getLevel(), them.getXp(), rules.progression().xpToNext(them.getLevel()),
                totalXp(them), offices(worldId, accountId, countryById, country, province), party, skills, passives,
                them.getAcademicProvinceId() == null ? null
                        : new Academic(province.apply(them.getAcademicProvinceId())),
                factories.findByWorldIdAndOwnerAccountIdOrderByCreatedAt(worldId, accountId).size(),
                them.getReputation(), them.getJoinedAt(),
                new War(participants.countWins(worldId, accountId), participants.countLosses(worldId, accountId),
                        participants.countWars(worldId, accountId)),
                badges.of(worldId, accountId));
    }

    /** Busca jogadores ativos do mundo pelo nome (parte do nome, sem diferenciar maiúsculas). */
    @Transactional(readOnly = true)
    public List<Found> search(String worldId, String text) {
        playerService.require(worldId);
        String query = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return List.of();
        }
        List<WorldPlayer> active = players.findActive(worldId);
        Map<String, String> names = accounts.findAllById(active.stream().map(WorldPlayer::getAccountId).toList())
                .stream().collect(Collectors.toMap(Account::getId, Account::getName));
        Map<String, String> countryNames = countries.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldCountry::getId, WorldCountry::getName));
        return active.stream()
                .filter(p -> names.getOrDefault(p.getAccountId(), "").toLowerCase(Locale.ROOT).contains(query))
                .sorted(Comparator.comparing((WorldPlayer p) -> names.get(p.getAccountId()),
                        String.CASE_INSENSITIVE_ORDER))
                .limit(SEARCH_LIMIT)
                .map(p -> new Found(p.getAccountId(), names.get(p.getAccountId()), p.getLevel(),
                        new Place(p.getCitizenshipCountryId(), countryNames.get(p.getCitizenshipCountryId()))))
                .toList();
    }

    /** Posição no ranking mundial pelo XP total, entre os jogadores ativos (1 = mais XP). */
    private long rank(String worldId, WorldPlayer them) {
        long mine = totalXp(them);
        return 1 + players.findActive(worldId).stream()
                .filter(p -> !p.getAccountId().equals(them.getAccountId()))
                .filter(p -> totalXp(p) > mine)
                .count();
    }

    private long totalXp(WorldPlayer player) {
        return rules.progression().totalTo(player.getLevel()) + player.getXp();
    }

    private List<Office> offices(String worldId, String accountId, Map<String, WorldCountry> countryById,
            Function<String, Place> country, Function<String, Place> province) {
        List<Office> offices = new ArrayList<>();
        for (WorldCountry c : countryById.values().stream()
                .sorted(Comparator.comparing(WorldCountry::getId)).toList()) {
            if (accountId.equals(c.getHeadAccountId())) {
                offices.add(new Office("CHEFE_DE_ESTADO", null, country.apply(c.getId()), null));
            }
            if (accountId.equals(c.getPrimeMinisterAccountId())) {
                offices.add(new Office("PRIMEIRO_MINISTRO", null, country.apply(c.getId()), null));
            }
        }
        cabinet.findByWorldIdAndAccountId(worldId, accountId).ifPresent(m ->
                offices.add(new Office("MINISTRO", m.getRole().name(), country.apply(m.getCountryId()), null)));
        governors.findByWorldId(worldId).stream()
                .filter(g -> accountId.equals(g.getAccountId()))
                .sorted(Comparator.comparing(g -> g.getProvinceId()))
                .forEach(g -> offices.add(new Office("GOVERNADOR", null, null, province.apply(g.getProvinceId()))));
        seats.findByWorldIdAndAccountId(worldId, accountId).stream()
                .map(seat -> seat.getCountryId())
                .filter(Objects::nonNull)
                .distinct()
                .forEach(id -> offices.add(new Office("DEPUTADO", null, country.apply(id), null)));
        return offices;
    }

    private static PartyInfo partyInfo(Party party, PartyRole role) {
        return new PartyInfo(party.getId(), party.getName(), party.getAcronym(), role == PartyRole.LIDER);
    }
}
