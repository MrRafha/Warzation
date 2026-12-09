package com.warzation.application.rules;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Regras do jogo (v0), lidas de Backend/data/rules/game-rules.json e validadas
 * no startup. Dados inválidos impedem a subida.
 *
 * <p>{@code application.rules.speed} ({@code GAME_SPEED}) acelera todos os
 * prazos (temporada, cadastro, virada do dia) para testes; em jogo de verdade
 * vale 1.
 */
@Component
@Lazy(false) // valida no startup mesmo com spring.main.lazy-initialization
public class GameRules implements InitializingBean {

    /** Velocidade máxima: o dia do mundo dura 1 s. */
    static final int MAX_SPEED = 86_400;
    private static final Logger log = LoggerFactory.getLogger(GameRules.class);

    private final ResourceLoader resources;
    private final ObjectMapper strictMapper;
    private final String location;
    private final int speed;

    private GameRulesFile file;

    public GameRules(
            ResourceLoader resources,
            ObjectMapper objectMapper,
            @Value("${application.rules.location:classpath:data/rules/game-rules.json}") String location,
            @Value("${application.rules.speed:1}") int speed) {
        this.resources = resources;
        this.strictMapper = objectMapper.copy()
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.location = location;
        this.speed = speed;
    }

    @Override
    public void afterPropertiesSet() {
        if (speed < 1 || speed > MAX_SPEED) {
            throw new GameRulesValidationException("application.rules.speed",
                    List.of("precisa estar entre 1 e " + MAX_SPEED + " (atual: " + speed + ")"));
        }
        GameRulesFile loaded = read(resources.getResource(location));
        List<String> problems = GameRulesValidator.validate(loaded);
        if (!problems.isEmpty()) {
            throw new GameRulesValidationException(location, problems);
        }
        file = loaded;
        log.info("Regras de jogo carregadas: {}, dia de {}{}{}",
                Boolean.TRUE.equals(loaded.world().seasonEnabled())
                        ? "temporada de " + loaded.world().seasonDays() + " dias" : "mundo sem temporada",
                dayDuration(), speed > 1 ? " (velocidade x" + speed + ")" : "",
                Boolean.TRUE.equals(loaded.provisional()) ? ", valores provisórios para teste" : "");
    }

    private GameRulesFile read(Resource resource) {
        if (!resource.exists()) {
            throw new GameRulesValidationException(location, List.of("arquivo não encontrado"));
        }
        try (InputStream input = resource.getInputStream()) {
            return strictMapper.readValue(input, GameRulesFile.class);
        } catch (JsonMappingException exception) {
            String path = "$" + exception.getPath().stream()
                    .map(ref -> ref.getFieldName() != null ? "." + ref.getFieldName() : "[" + ref.getIndex() + "]")
                    .collect(Collectors.joining());
            throw new GameRulesValidationException(location,
                    List.of(exception.getOriginalMessage().split("\n")[0] + " em " + path));
        } catch (IOException exception) {
            throw new GameRulesValidationException(location, List.of("JSON inválido: " + exception.getMessage()));
        }
    }

    public GameRulesFile.World world() {
        return file.world();
    }

    public GameRulesFile.Clock clock() {
        return file.clock();
    }

    /** Duração real de {@code days} dias de temporada, já com a velocidade aplicada. */
    public Duration seasonDuration(int days) {
        return Duration.ofDays(days).dividedBy(speed);
    }

    private com.warzation.domain.world.Progression progression;

    /** Curva de XP por nível montada das regras (Docs/01, seção 4.2). */
    public synchronized com.warzation.domain.world.Progression progression() {
        if (progression == null) {
            progression = new com.warzation.domain.world.Progression(file.player().xpFirstLevel(),
                    file.player().xpBands().stream()
                            .map(b -> new com.warzation.domain.world.Progression.Band(b.toLevel(), b.multiplier()))
                            .toList());
        }
        return progression;
    }

    public GameRulesFile.Player player() {
        return file.player();
    }

    public GameRulesFile.Travel travel() {
        return file.travel();
    }

    public GameRulesFile.Skills skills() {
        return file.skills();
    }

    public GameRulesFile.Buildings buildings() {
        return file.buildings();
    }

    public GameRulesFile.Economy economy() {
        return file.economy();
    }

    public GameRulesFile.Politics politics() {
        return file.politics();
    }

    public GameRulesFile.Press press() {
        return file.press();
    }

    public GameRulesFile.Classes classes() {
        return file.classes();
    }

    public GameRulesFile.Profile profile() {
        return file.profile();
    }

    public GameRulesFile.ProvinceIncome provinceIncome() {
        return file.provinceIncome();
    }

    public GameRulesFile.FactoryGrowth factoryGrowth() {
        return file.factoryGrowth();
    }

    public GameRulesFile.StateFactories stateFactories() {
        return file.stateFactories();
    }

    public GameRulesFile.EventWars eventWars() {
        return file.eventWars();
    }

    public GameRulesFile.Military military() {
        return file.military();
    }

    /** Duração real de {@code minutes} minutos de jogo, já com a velocidade aplicada. */
    /** Duração real de {@code seconds} segundos de jogo, já com a velocidade aplicada. */
    public Duration gameSeconds(long seconds) {
        return Duration.ofSeconds(seconds).dividedBy(speed);
    }

    public Duration gameMinutes(long minutes) {
        return Duration.ofMinutes(minutes).dividedBy(speed);
    }

    /** Duração real de um dia do mundo (intervalo entre viradas do dia). */
    public Duration dayDuration() {
        return seasonDuration(1);
    }

    public boolean provisional() {
        return Boolean.TRUE.equals(file.provisional());
    }

    public int speed() {
        return speed;
    }
}
