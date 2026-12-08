package com.warzation.application.world;

import com.warzation.domain.economy.Factory;
import com.warzation.domain.economy.FactoryRepository;
import com.warzation.domain.military.WarParticipantRepository;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.world.Badge;
import com.warzation.domain.world.PlayerBadge;
import com.warzation.domain.world.PlayerBadgeRepository;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldEventRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Insígnias (Docs/01, seção 13.2, página Rozetler & Başarımlar). A conferência
 * roda nas ações que a wiki cita: entrar no mundo, abrir e subir fábrica,
 * trabalhar, ser nomeado ministro e vencer eleição. As de nível, saldo e
 * guerra são conferidas nessas mesmas ações. Uma vez ganha, nunca se perde.
 */
@Component
public class Badges {

    /** Insígnia de um jogador, para o perfil. */
    public record Earned(String badge, String category, OffsetDateTime earnedAt) {
    }

    private final PlayerBadgeRepository badges;
    private final WorldPlayerRepository players;
    private final FactoryRepository factories;
    private final WorldEventRepository events;
    private final WarParticipantRepository participants;
    private final CabinetMemberRepository cabinet;
    private final WorldCountryRepository countries;

    public Badges(PlayerBadgeRepository badges, WorldPlayerRepository players, FactoryRepository factories,
            WorldEventRepository events, WarParticipantRepository participants, CabinetMemberRepository cabinet,
            WorldCountryRepository countries) {
        this.badges = badges;
        this.players = players;
        this.factories = factories;
        this.events = events;
        this.participants = participants;
        this.cabinet = cabinet;
        this.countries = countries;
    }

    /** Confere todas as condições e dá as insígnias que faltam; devolve as novas. */
    public List<Badge> check(String worldId, String accountId, OffsetDateTime now) {
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, accountId)).orElse(null);
        if (me == null) {
            return List.of();
        }
        Set<Badge> owned = owned(worldId, accountId);
        Set<Badge> missing = EnumSet.allOf(Badge.class);
        missing.removeAll(owned);
        missing.remove(Badge.ISYANCI);
        if (missing.isEmpty()) {
            return List.of();
        }
        List<Factory> mine = factories.findByWorldIdAndOwnerAccountIdOrderByCreatedAt(worldId, accountId);
        int topFactory = mine.stream().mapToInt(Factory::getLevel).max().orElse(0);
        Long works = null;
        Long wins = null;
        List<Badge> earned = new ArrayList<>();
        for (Badge badge : missing) {
            boolean done = switch (badge.kind()) {
                case ENTRAR, CIDADANIA -> true;
                case NIVEL -> me.getLevel() >= badge.goal();
                case FABRICAS -> mine.size() >= badge.goal();
                case NIVEL_DA_FABRICA -> topFactory >= badge.goal();
                case SALDO -> me.getMoney() >= badge.goal();
                case TRABALHOS -> {
                    if (works == null) {
                        works = events.countByWorldIdAndAccountIdAndEventTypeAndOccurredAtGreaterThanEqual(worldId,
                                accountId, WorldEvent.WORKED, me.getJoinedAt());
                    }
                    yield works >= badge.goal();
                }
                case VITORIAS -> {
                    if (wins == null) {
                        wins = participants.countWins(worldId, accountId);
                    }
                    yield wins >= badge.goal();
                }
                case MINISTRO -> cabinet.findByWorldIdAndAccountId(worldId, accountId).isPresent();
                case CHEFE_DE_ESTADO -> countries.existsByWorldIdAndHeadAccountId(worldId, accountId);
                case INDEPENDENCIA -> false;
            };
            if (done) {
                save(worldId, accountId, badge, now);
                earned.add(badge);
            }
        }
        return earned;
    }

    /** Dá uma insígnia que não sai da conferência (İsyancı); não repete. */
    public boolean award(String worldId, String accountId, Badge badge, OffsetDateTime now) {
        if (badges.existsById(new PlayerBadge.Key(worldId, accountId, badge))) {
            return false;
        }
        save(worldId, accountId, badge, now);
        return true;
    }

    /** Guerras vencidas, pela mesma regra da insígnia (o perfil mostra o total). */
    public long warWins(String worldId, String accountId) {
        return participants.countWins(worldId, accountId);
    }

    /** Insígnias do jogador, da mais antiga à mais nova; as do mesmo instante, na ordem da lista da wiki. */
    public List<Earned> of(String worldId, String accountId) {
        return badges.findByWorldIdAndAccountIdOrderByEarnedAt(worldId, accountId).stream()
                .sorted(java.util.Comparator.comparing(PlayerBadge::getEarnedAt)
                        .thenComparing(PlayerBadge::getBadge))
                .map(b -> new Earned(b.getBadge().name(), b.getBadge().category().name(), b.getEarnedAt()))
                .toList();
    }

    private Set<Badge> owned(String worldId, String accountId) {
        return badges.findByWorldIdAndAccountIdOrderByEarnedAt(worldId, accountId).stream()
                .map(PlayerBadge::getBadge)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Badge.class)));
    }

    /** A data fica na própria linha; não vira evento do mundo, que é público e tem ordem fixa no smoke. */
    private void save(String worldId, String accountId, Badge badge, OffsetDateTime now) {
        badges.save(new PlayerBadge(worldId, accountId, badge, now));
    }
}
