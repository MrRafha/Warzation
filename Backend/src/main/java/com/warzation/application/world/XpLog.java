package com.warzation.application.world;

import com.warzation.application.rules.GameRules;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.XpGain;
import com.warzation.domain.world.XpGainRepository;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Dá XP ao jogador e guarda o ganho para o histórico do perfil. */
@Component
public class XpLog {

    private final XpGainRepository gains;
    private final GameRules rules;

    public XpLog(XpGainRepository gains, GameRules rules) {
        this.gains = gains;
        this.rules = rules;
    }

    public void gain(WorldPlayer player, String source, long amount, OffsetDateTime at) {
        if (amount <= 0) {
            return;
        }
        player.gainXp(amount, rules.player().xpPerLevel());
        gains.save(new XpGain(UUID.randomUUID().toString(), player.getWorldId(), player.getAccountId(), source,
                amount, at));
    }
}
