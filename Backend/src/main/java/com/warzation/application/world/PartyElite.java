package com.warzation.application.world;

import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.world.WorldPlayer;
import java.time.Duration;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;

/** Quem é membro de elite do partido e quem caiu por inatividade (Docs/01, seção 8.2). */
@Component
public class PartyElite {

    private final GameRules rules;

    public PartyElite(GameRules rules) {
        this.rules = rules;
    }

    /**
     * Membro de elite: está no mundo, tem nível e dias de partido suficientes
     * e entrou no jogo no dia que termina em {@code at}.
     */
    public boolean isElite(WorldPlayer player, OffsetDateTime at) {
        GameRulesFile.Politics politics = rules.politics();
        return player.isActive()
                && player.getPartyJoinedAt() != null
                && player.getLevel() >= politics.partyEliteLevel()
                && !player.getPartyJoinedAt().plus(rules.seasonDuration(politics.partyEliteDays())).isAfter(at)
                && player.getLastSeenAt().isAfter(at.minus(rules.dayDuration()));
    }

    /** Ficou {@code partyInactiveDays} dias sem entrar no jogo, ou saiu do mundo. */
    public boolean isInactive(WorldPlayer player, OffsetDateTime at) {
        Duration limit = rules.seasonDuration(rules.politics().partyInactiveDays());
        return !player.isActive() || !player.getLastSeenAt().plus(limit).isAfter(at);
    }
}
