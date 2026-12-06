package com.warzation.application.world;

import static org.assertj.core.api.Assertions.assertThat;

import com.warzation.WarzationApplication;
import com.warzation.application.player.Player;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/** Portão da Etapa 0: o mundo, os jogadores e o mapa sobrevivem ao reinício do servidor. */
class WorldPersistenceAfterRestartTests {

    private static final Player ONE = new Player("jogador-1", "Jogador 1");
    private static final Player TWO = new Player("jogador-2", "Jogador 2");

    @TempDir
    Path databaseDirectory;

    @Test
    void worldStateSurvivesRestart() {
        String jdbcUrl = "jdbc:h2:file:" + databaseDirectory.resolve("warzation").toAbsolutePath() + ";MODE=PostgreSQL";
        UUID joinCommand = UUID.randomUUID();
        String worldId;
        WorldMapView mapBefore;

        try (ConfigurableApplicationContext firstRun = start(jdbcUrl)) {
            WorldService worlds = firstRun.getBean(WorldService.class);
            worldId = worlds.create(ONE, UUID.randomUUID(), "nordeste-teste", "Persistente").world().id();
            worlds.join(ONE, joinCommand, worldId, "PI");
            worlds.join(TWO, UUID.randomUUID(), worldId, "BA");
            mapBefore = worlds.map(worldId);
        }

        try (ConfigurableApplicationContext secondRun = start(jdbcUrl)) {
            WorldService worlds = secondRun.getBean(WorldService.class);
            WorldView recovered = worlds.get(worldId);

            assertThat(recovered.name()).isEqualTo("Persistente");
            assertThat(recovered.players()).isEqualTo(2);
            assertThat(worlds.map(worldId)).isEqualTo(mapBefore);
            assertThat(secondRun.getBean(PlayerService.class).me(TWO, worldId).citizenship().id()).isEqualTo("BA");
            assertThat(worlds.account(ONE).activeWorldId()).isEqualTo(worldId);
            assertThat(worlds.events(worldId)).extracting(WorldEventView::type)
                    .containsExactly("WORLD_CREATED", "PLAYER_JOINED", "PLAYER_JOINED");

            WorldCommandResult resent = worlds.join(ONE, joinCommand, worldId, "PI");
            assertThat(resent.status()).isEqualTo(WorldCommandResult.Status.DUPLICATE);
            assertThat(worlds.get(worldId).players()).isEqualTo(2);
        }
    }

    private static ConfigurableApplicationContext start(String jdbcUrl) {
        return new SpringApplicationBuilder(WarzationApplication.class)
                .profiles("test")
                .run("--spring.datasource.url=" + jdbcUrl, "--server.port=0", "--spring.main.banner-mode=off");
    }
}
