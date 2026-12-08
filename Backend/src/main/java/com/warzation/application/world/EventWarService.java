package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.military.War;
import com.warzation.domain.military.WarEvent;
import com.warzation.domain.military.WarEventRepository;
import com.warzation.domain.military.WarParticipant;
import com.warzation.domain.military.WarParticipantRepository;
import com.warzation.domain.military.WarRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guerras de evento (Docs/01, seção 9.4, parte 5e da Etapa A5): o admin abre
 * uma guerra entre dois lados com nome; cada jogador escolhe um lado e não
 * troca; luta-se de qualquer lugar, sem efeito no mapa; o XP dos golpes é
 * multiplicado e, no fim, o prêmio em dinheiro é repartido entre os do lado
 * vencedor pela porcentagem do dano de cada um.
 */
@Service
public class EventWarService {

    /** País e província de mentira da linha de {@code wars}: o evento não está no mapa. */
    public static final String NO_PLACE = "EVENTO";

    public record Opened(String warId, String name, String attackLabel, String defenseLabel,
            OffsetDateTime startsAt, OffsetDateTime endsAt, int xpMultiplier, long prizeMoney) {
    }

    private final WarRepository wars;
    private final WarEventRepository events;
    private final WarParticipantRepository participants;
    private final WorldPlayerRepository players;
    private final PlayerService playerService;
    private final WorldEventLog eventLog;
    private final GameRules rules;
    private final Clock clock;

    public EventWarService(WarRepository wars, WarEventRepository events, WarParticipantRepository participants,
            WorldPlayerRepository players, PlayerService playerService, WorldEventLog eventLog, GameRules rules,
            Clock clock) {
        this.wars = wars;
        this.events = events;
        this.participants = participants;
        this.players = players;
        this.playerService = playerService;
        this.eventLog = eventLog;
        this.rules = rules;
        this.clock = clock;
    }

    /** Abre a guerra de evento agora. Horas e multiplicador nulos usam o padrão das regras. */
    @Transactional
    public Opened open(String worldId, String name, String attackLabel, String defenseLabel, Integer hours,
            Integer xpMultiplier, Long prizeMoney) {
        playerService.require(worldId);
        GameRulesFile.EventWars config = rules.eventWars();
        int duration = hours == null ? config.defaultHours() : hours;
        int multiplier = xpMultiplier == null ? config.defaultXpMultiplier() : xpMultiplier;
        long prize = prizeMoney == null ? 0 : prizeMoney;
        Map<String, String> problems = new LinkedHashMap<>();
        text("name", name, 80, problems);
        text("attackLabel", attackLabel, 40, problems);
        text("defenseLabel", defenseLabel, 40, problems);
        if (attackLabel != null && attackLabel.strip().equalsIgnoreCase(defenseLabel == null ? "" : defenseLabel.strip())) {
            problems.put("defenseLabel", "os lados precisam de nomes diferentes");
        }
        if (duration < 1 || duration > config.maxHours()) {
            problems.put("hours", "de 1 a " + config.maxHours() + " horas");
        }
        if (multiplier < 1 || multiplier > config.maxXpMultiplier()) {
            problems.put("xpMultiplier", "de 1 a " + config.maxXpMultiplier());
        }
        if (prize < 0) {
            problems.put("prizeMoney", "não pode ser negativo");
        }
        if (!problems.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", problems);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime endsAt = now.plus(rules.gameMinutes(duration * 60L));
        String id = UUID.randomUUID().toString();
        wars.save(new War(id, worldId, War.Kind.EVENTO, NO_PLACE, NO_PLACE, NO_PLACE, NO_PLACE, now, now, endsAt));
        WarEvent event = events.save(new WarEvent(id, name.strip(), attackLabel.strip(), defenseLabel.strip(),
                multiplier, prize));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("warId", id);
        data.put("name", event.getName());
        data.put("attackLabel", event.getAttackLabel());
        data.put("defenseLabel", event.getDefenseLabel());
        data.put("xpMultiplier", multiplier);
        data.put("prizeMoney", prize);
        data.put("endsAt", endsAt.toString());
        eventLog.record(worldId, WorldEvent.EVENT_WAR_OPENED, null, null, now, data);
        return new Opened(id, event.getName(), event.getAttackLabel(), event.getDefenseLabel(), now, endsAt,
                multiplier, prize);
    }

    /** Multiplicador de XP do golpe: 1 fora das guerras de evento. */
    public int xpMultiplier(War war) {
        if (war.getKind() != War.Kind.EVENTO) {
            return 1;
        }
        return events.findById(war.getId()).map(WarEvent::getXpMultiplier).orElse(1);
    }

    /**
     * Prêmio no fim: repartido entre os do lado vencedor pela porcentagem do
     * dano de cada um (arredondado para baixo; o que sobra vai a quem causou
     * mais dano). No empate, entre todos que lutaram (provisório).
     */
    public void payPrize(War war, OffsetDateTime at) {
        WarEvent event = events.findById(war.getId()).orElse(null);
        if (event == null || event.getPrizePaidAt() != null) {
            return;
        }
        event.prizePaid(at);
        if (event.getPrizeMoney() <= 0) {
            return;
        }
        War.Side winner = war.getResult() == War.Result.ATAQUE ? War.Side.ATAQUE
                : war.getResult() == War.Result.DEFESA ? War.Side.DEFESA : null;
        List<WarParticipant> paid = participants.findByWarIdOrderByDamageDesc(war.getId()).stream()
                .filter(p -> p.getDamage() > 0 && (winner == null || p.getSide() == winner)).toList();
        long total = paid.stream().mapToLong(WarParticipant::getDamage).sum();
        if (total <= 0) {
            return;
        }
        long prize = event.getPrizeMoney();
        long given = 0;
        Map<String, Long> shares = new LinkedHashMap<>();
        for (WarParticipant fighter : paid) {
            long share = java.math.BigInteger.valueOf(prize)
                    .multiply(java.math.BigInteger.valueOf(fighter.getDamage()))
                    .divide(java.math.BigInteger.valueOf(total)).longValue();
            shares.put(fighter.getAccountId(), share);
            given += share;
        }
        shares.merge(paid.get(0).getAccountId(), prize - given, Long::sum);
        shares.forEach((accountId, amount) -> {
            if (amount > 0) {
                players.findByIdForUpdate(war.getWorldId(), accountId).ifPresent(p -> p.earn(amount, MoneyMove.GUERRA));
            }
        });
    }

    public java.util.Optional<WarEvent> of(String warId) {
        return events.findById(warId);
    }

    private static void text(String field, String value, int max, Map<String, String> problems) {
        if (value == null || value.isBlank() || value.strip().length() > max) {
            problems.put(field, "de 1 a " + max + " caracteres");
        }
    }
}
