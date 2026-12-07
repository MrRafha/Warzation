package com.warzation.application.world;

import com.warzation.application.clock.DayStep;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Taxa das fronteiras fechadas na virada do dia (Docs/01, seção 8.8): cada
 * província do país paga, do próprio tesouro, a taxa por província vezes o
 * número de países fechados (provisório). Se alguma não tem saldo, ninguém
 * paga e as fronteiras abrem.
 */
@Component
@Order(25)
public class BordersDay implements DayStep {

    private final WorldCountryRepository countries;
    private final WorldProvinceRepository provinces;
    private final ElectionService electionService;
    private final WorldEventLog eventLog;
    private final GameRules rules;

    public BordersDay(WorldCountryRepository countries, WorldProvinceRepository provinces,
            ElectionService electionService, WorldEventLog eventLog, GameRules rules) {
        this.countries = countries;
        this.provinces = provinces;
        this.electionService = electionService;
        this.eventLog = eventLog;
        this.rules = rules;
    }

    @Override
    public void apply(World world, long day, OffsetDateTime at) {
        List<String> closed = countries.findByWorldId(world.getId()).stream()
                .filter(WorldCountry::isBordersClosed).map(WorldCountry::getId).sorted().toList();
        if (closed.isEmpty()) {
            return;
        }
        long fee = (long) rules.politics().bordersFeePerProvince() * closed.size();
        for (String countryId : closed) {
            WorldCountry country = electionService.lockCountry(world, countryId, at);
            if (!country.isBordersClosed()) {
                continue;
            }
            List<WorldProvince> owned = provinces.findByWorldId(world.getId()).stream()
                    .filter(p -> countryId.equals(p.getCountryId()))
                    .map(p -> provinces.findByIdForUpdate(world.getId(), p.getId()).orElseThrow())
                    .sorted(java.util.Comparator.comparing(WorldProvince::getId)).toList();
            if (owned.stream().anyMatch(p -> p.treasuryMoney() < fee)) {
                country.setBordersClosed(false);
                eventLog.record(world.getId(), WorldEvent.BORDERS_OPENED_UNPAID, null, null, at,
                        Map.of("countryId", countryId, "fee", fee));
                continue;
            }
            owned.forEach(p -> p.changeTreasury(-fee, Map.of()));
            eventLog.record(world.getId(), WorldEvent.BORDERS_FEE_PAID, null, null, at,
                    Map.of("countryId", countryId, "fee", fee, "provinces", owned.size()));
        }
    }
}
