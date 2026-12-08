package com.warzation.application.world;

import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.military.War;
import com.warzation.domain.military.WarRepository;
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.politics.ParliamentSeat;
import com.warzation.domain.politics.ParliamentSeatRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * Felicidade do povo (HALK HUZURU, Docs/01, seção 8.3): 100 − soma dos
 * impostos do país × 0,2 − 20 por guerra em que o país ataca − 10 por guerra
 * em que defende (preparação conta; a revolta conta as duas), mais o
 * prestígio da monarquia e a maioria do primeiro-ministro; de 0 a 100.
 */
@Component
public class Happiness {

    public record View(int value, int taxes, int wars, int bonus) {
    }

    private final WarRepository wars;
    private final ParliamentSeatRepository seats;
    private final WorldPlayerRepository players;
    private final GameRules rules;

    public Happiness(WarRepository wars, ParliamentSeatRepository seats, WorldPlayerRepository players,
            GameRules rules) {
        this.wars = wars;
        this.seats = seats;
        this.players = players;
        this.rules = rules;
    }

    public int of(WorldCountry country) {
        return view(country).value();
    }

    public View view(WorldCountry country) {
        GameRulesFile.Military m = rules.military();
        int taxSum = 0;
        for (FactoryType type : FactoryType.values()) {
            taxSum += country.tax(type);
        }
        int taxes = taxSum * m.happinessTaxPercent() / 100;
        int warPenalty = 0;
        for (War war : wars.findByWorldIdAndClosedAtIsNullOrderByEndsAt(country.getWorldId())) {
            if (war.getKind() == War.Kind.OPERACAO || war.getKind() == War.Kind.EVENTO) {
                continue;
            }
            if (country.getId().equals(war.getAttackerCountryId()) && war.getKind() != War.Kind.INDEPENDENCIA) {
                warPenalty += m.happinessAttackPenalty();
            }
            if (country.getId().equals(war.getDefenderCountryId())) {
                warPenalty += m.happinessDefensePenalty();
            }
        }
        int bonus = 0;
        if (country.getGovernmentForm() == GovernmentForm.MONARQUIA_CONSTITUCIONAL) {
            bonus += Math.min(m.happinessPrestigeMax(), country.getDynastyPrestige() / m.happinessPrestigeDivisor());
        }
        if (country.getGovernmentForm().parliamentary() && pmHasMajority(country)) {
            bonus += m.happinessMajorityBonus();
        }
        int value = Math.max(0, Math.min(100, 100 - taxes - warPenalty + bonus));
        return new View(value, taxes, warPenalty, bonus);
    }

    private boolean pmHasMajority(WorldCountry country) {
        String pm = country.getPrimeMinisterAccountId();
        if (pm == null) {
            return false;
        }
        String party = players.findById(new WorldPlayerKey(country.getWorldId(), pm))
                .map(p -> p.getPartyId()).orElse(null);
        if (party == null) {
            return false;
        }
        List<ParliamentSeat> all = seats.findByWorldIdAndCountryIdOrderBySeatNo(country.getWorldId(),
                country.getId());
        long mine = all.stream().filter(seat -> Objects.equals(party, seat.getPartyId())).count();
        return !all.isEmpty() && mine * 2 > all.size();
    }
}
