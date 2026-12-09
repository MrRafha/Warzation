package com.warzation.application.world;

import com.warzation.application.map.LoadedScenario;
import com.warzation.application.map.ScenarioCatalog;
import com.warzation.application.map.ScenarioFile;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.economy.Factory;
import com.warzation.domain.economy.FactoryRepository;
import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldRepository;
import com.warzation.domain.world.WorldStatus;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fábricas do Estado (decisão de 09/12/2026): uma por província, do tipo com
 * o maior bônus da região; no empate, a primeira na ordem de
 * {@link FactoryType} (diamante antes dos recursos). Criadas com o mundo e,
 * ao subir o servidor, nos mundos que ainda não as têm. O id sai do mundo e da
 * província, então criar de novo não duplica.
 */
@Component
public class StateFactories {

    private static final Logger log = LoggerFactory.getLogger(StateFactories.class);

    private final FactoryRepository factories;
    private final WorldRepository worlds;
    private final ScenarioCatalog scenarios;
    private final GameRules rules;
    private final Clock clock;

    public StateFactories(FactoryRepository factories, WorldRepository worlds, ScenarioCatalog scenarios,
            GameRules rules, Clock clock) {
        this.factories = factories;
        this.worlds = worlds;
        this.scenarios = scenarios;
        this.rules = rules;
        this.clock = clock;
    }

    /** Cria as que faltam no mundo; devolve quantas criou. */
    @Transactional
    public int ensure(World world) {
        LoadedScenario scenario = scenarios.get(world.getScenarioId());
        OffsetDateTime now = OffsetDateTime.now(clock);
        int created = 0;
        for (ScenarioFile.Province province : scenario.file().provinces()) {
            String id = idOf(world.getId(), province.id());
            if (factories.existsById(id)) {
                continue;
            }
            factories.save(Factory.ofState(id, world.getId(), province.id(), typeFor(province),
                    rules.stateFactories().level(), rules.stateFactories().workerPercent(), now));
            created++;
        }
        return created;
    }

    /** Mundos abertos antes da fábrica do Estado existir ganham as suas ao subir o servidor. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void backfill() {
        for (World world : worlds.findAllByOrderByCreatedAtDesc()) {
            if (world.getStatus() == WorldStatus.FINISHED || world.getStatus() == WorldStatus.ARCHIVED) {
                continue;
            }
            int created = ensure(world);
            if (created > 0) {
                log.info("Mundo {}: {} fábricas do Estado criadas", world.getId(), created);
            }
        }
    }

    static FactoryType typeFor(ScenarioFile.Province province) {
        FactoryType best = FactoryType.DIAMANTE;
        for (FactoryType type : FactoryType.values()) {
            if (province.factoryBonusBp(type) > province.factoryBonusBp(best)) {
                best = type;
            }
        }
        return best;
    }

    static String idOf(String worldId, String provinceId) {
        return UUID.nameUUIDFromBytes(("estado:" + worldId + ":" + provinceId).getBytes(StandardCharsets.UTF_8))
                .toString();
    }
}
