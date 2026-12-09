package com.warzation.application.world;

import com.warzation.application.clock.DayStep;
import com.warzation.application.map.LoadedScenario;
import com.warzation.application.map.ScenarioCatalog;
import com.warzation.application.map.ScenarioFile;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Produção própria das províncias na virada do dia (pedido de 09/12/2026):
 * cada província põe no tesouro {@code unitsPerBonusPercent} unidades de cada
 * recurso por ponto percentual do bônus da região para aquele recurso
 * (couro +8% → 80 de couro). Diamante fica de fora: o tesouro não guarda.
 * Roda antes da taxa das fronteiras. Sem evento por província, para não
 * encher o histórico.
 */
@Component
@Order(22)
public class ProvinceProductionDay implements DayStep {

    private final WorldProvinceRepository provinces;
    private final ScenarioCatalog scenarios;
    private final GameRules rules;

    public ProvinceProductionDay(WorldProvinceRepository provinces, ScenarioCatalog scenarios, GameRules rules) {
        this.provinces = provinces;
        this.scenarios = scenarios;
        this.rules = rules;
    }

    @Override
    public void apply(World world, long day, OffsetDateTime at) {
        int perPercent = rules.provinceIncome().unitsPerBonusPercent();
        if (perPercent <= 0) {
            return;
        }
        LoadedScenario scenario = scenarios.get(world.getScenarioId());
        provinces.findByWorldId(world.getId()).stream()
                .map(WorldProvince::getId)
                .sorted(Comparator.naturalOrder())
                .forEach(id -> {
                    Map<Resource, Long> made = production(scenario, id, perPercent);
                    if (!made.isEmpty()) {
                        provinces.findByIdForUpdate(world.getId(), id)
                                .ifPresent(province -> province.changeTreasury(0, made));
                    }
                });
    }

    /** O que a província produz por dia, só os recursos com bônus. */
    static Map<Resource, Long> production(LoadedScenario scenario, String provinceId, int perPercent) {
        Map<Resource, Long> made = new EnumMap<>(Resource.class);
        ScenarioFile.Province province = scenario.province(provinceId).orElse(null);
        if (province == null) {
            return made;
        }
        for (FactoryType type : FactoryType.values()) {
            if (type.resource() == null) {
                continue;
            }
            long units = (long) province.factoryBonusBp(type) / 100 * perPercent;
            if (units > 0) {
                made.put(type.resource(), units);
            }
        }
        return made;
    }
}
