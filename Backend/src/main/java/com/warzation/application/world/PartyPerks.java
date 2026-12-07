package com.warzation.application.world;

import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.politics.Party;
import com.warzation.domain.politics.PartyBuilding;
import com.warzation.domain.politics.PartyRepository;
import com.warzation.domain.world.WorldPlayer;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;

/**
 * Bônus dos prédios de partido para um membro (Docs/01, seção 8.2): só com
 * {@code partyBonusDays} dias de partido e sem dívida de manutenção. Só lê o
 * partido, sem bloquear.
 */
@Component
public class PartyPerks {

    private final PartyRepository parties;
    private final GameRules rules;

    public PartyPerks(PartyRepository parties, GameRules rules) {
        this.parties = parties;
        this.rules = rules;
    }

    /** +XP em pontos-base da Sede de formação. */
    public long xpBp(WorldPlayer member, OffsetDateTime now) {
        return bonusBp(member, PartyBuilding.SEDE_FORMACAO, rules.politics().partyXpBpPerLevel(), now);
    }

    /** Redução do tempo de viagem em pontos-base da Agência de viagens. */
    public long travelBp(WorldPlayer member, OffsetDateTime now) {
        return bonusBp(member, PartyBuilding.AGENCIA_VIAGENS, rules.politics().partyTravelBpPerLevel(), now);
    }

    /** +dano em pontos-base do Quartel-general (usado pela guerra, Etapa A3). */
    public long damageBp(WorldPlayer member, OffsetDateTime now) {
        return bonusBp(member, PartyBuilding.QUARTEL_GENERAL, rules.politics().partyDamageBpPerLevel(), now);
    }

    private long bonusBp(WorldPlayer member, PartyBuilding building, int perLevel, OffsetDateTime now) {
        if (member.getPartyId() == null || member.getPartyJoinedAt() == null) {
            return 0;
        }
        GameRulesFile.Politics politics = rules.politics();
        if (member.getPartyJoinedAt().plus(rules.seasonDuration(politics.partyBonusDays())).isAfter(now)) {
            return 0;
        }
        Party party = parties.findById(member.getPartyId()).orElse(null);
        if (party == null || party.isDissolved() || party.inDebt()) {
            return 0;
        }
        return (long) party.levelAt(building, now) * perLevel;
    }
}
