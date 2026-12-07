package com.warzation.domain.world;

import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * HP do jogador (Docs/01, seção 4.3). O HP não é gravado a cada minuto: é
 * calculado na leitura a partir do último valor salvo e do tempo passado.
 */
public final class Energy {

    private Energy() {
    }

    /**
     * HP depois da regeneração. {@code since} é o início do intervalo em curso:
     * avança só por intervalos inteiros, para o tempo parcial não se perder.
     * Com o HP cheio, o intervalo recomeça em {@code now}.
     */
    public record State(int hp, OffsetDateTime since) {
    }

    public static State regenerate(int hp, OffsetDateTime since, OffsetDateTime now, int maxHp, int perTick,
            Duration tick) {
        if (hp >= maxHp) {
            return new State(maxHp, now.isAfter(since) ? now : since);
        }
        if (!now.isAfter(since)) {
            return new State(hp, since);
        }
        long ticks = Duration.between(since, now).toNanos() / tick.toNanos();
        long regenerated = hp + ticks * perTick;
        if (regenerated >= maxHp) {
            return new State(maxHp, now);
        }
        return new State((int) regenerated, since.plus(tick.multipliedBy(ticks)));
    }

    /** Quando o HP fica cheio, ou {@code null} se já está cheio. */
    public static OffsetDateTime fullAt(State state, int maxHp, int perTick, Duration tick) {
        if (state.hp() >= maxHp) {
            return null;
        }
        long ticks = (maxHp - state.hp() + perTick - 1) / perTick;
        return state.since().plus(tick.multipliedBy(ticks));
    }
}
