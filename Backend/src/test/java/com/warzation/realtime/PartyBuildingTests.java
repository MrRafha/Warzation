package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.clock.DayClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import com.warzation.domain.politics.ParliamentSeatRepository;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Prédios de partido, manutenção e mudança de sede (Docs/01, seção 8.2).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:partybuildings;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class PartyBuildingTests {

    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final Player P2 = new Player("jogador-2", "Jogador 2");
    private static final Map<String, String> TOKENS = Map.of(
            "jogador-1", "Bearer token-de-teste-jogador-1",
            "jogador-2", "Bearer token-de-teste-jogador-2");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WorldService worldService;

    @Autowired
    private WorldPlayerRepository players;

    @Autowired
    private ParliamentSeatRepository seats;

    @Autowired
    private DayClock days;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;

    private String worldId;
    private String partyId;

    /** Jogador 1 funda o partido em Teresina; Jogador 2 é membro. Os dois com nível 70 e muito dinheiro. */
    @BeforeEach
    void foundAParty() throws Exception {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo dos prédios").world().id();
        for (Player player : List.of(P1, P2)) {
            worldService.join(player, UUID.randomUUID(), worldId, "PI");
            transactions.executeWithoutResult(status -> {
                var row = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
                ReflectionTestUtils.setField(row, "level", 70);
                ReflectionTestUtils.setField(row, "money", 200_000_000L);
            });
        }
        partyId = objectMapper.readTree(command(P1, UUID.randomUUID(), "/parties", Map.of("name", "Partido das Obras"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .at("/party/id").asText();
        command(P2, UUID.randomUUID(), "/parties/" + partyId + "/join", Map.of()).andExpect(status().isCreated());
    }

    @Test
    void buildingsCostTheTreasuryTakeTimeChargeMaintenanceAndStopInDebt() throws Exception {
        build(P2, "AGENCIA_VIAGENS")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", equalTo("PARTY_ROLE_REQUIRED")));
        build(P1, "AGENCIA_VIAGENS")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_PARTY_TREASURY")));
        donate(P2, 30_000_000);
        clock.advance(Duration.ofMinutes(1));

        build(P1, "AGENCIA_VIAGENS")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.treasury", equalTo(25_000_000)))
                .andExpect(jsonPath("$.party.invested", equalTo(5_000_000)))
                .andExpect(jsonPath("$.party.maintenancePerDay", equalTo(25_000)))
                .andExpect(jsonPath("$.party.buildings.AGENCIA_VIAGENS", equalTo(0)))
                .andExpect(jsonPath("$.party.construction.building", equalTo("AGENCIA_VIAGENS")))
                .andExpect(jsonPath("$.party.construction.startedAt", equalTo("2026-11-16T12:01:00Z")))
                .andExpect(jsonPath("$.party.construction.endsAt", equalTo("2026-11-16T13:01:00Z")))
                .andExpect(jsonPath("$.party.ledger[0].kind", equalTo("PREDIO")));
        build(P1, "SEDE_FORMACAO")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("PARTY_BUILD_IN_PROGRESS")));

        clock.advance(Duration.ofHours(1));
        party(P1)
                .andExpect(jsonPath("$.buildings.AGENCIA_VIAGENS", equalTo(1)))
                .andExpect(jsonPath("$.construction", nullValue()));
        // Membro há menos de 3 dias: sem bônus. Um salto leva 10 minutos.
        quote(P2).andExpect(jsonPath("$.seconds", equalTo(600)));

        // Três viradas: 25.000 de manutenção por noite.
        clock.set(ClockTestSupport.T0.plus(Duration.ofDays(3)));
        days.processWorld(worldId, clock.offsetNow());
        party(P1).andExpect(jsonPath("$.treasury", equalTo(25_000_000 - 75_000)));
        // Agência nível 1: −3% no tempo de viagem.
        quote(P2).andExpect(jsonPath("$.seconds", equalTo(582)));

        // Sem caixa, a manutenção vira dívida: sem bônus e sem obra.
        command(P1, UUID.randomUUID(), "/parties/" + partyId + "/withdraw", Map.of("amount", 24_925_000))
                .andExpect(status().isCreated());
        clock.advance(Duration.ofDays(1));
        days.processWorld(worldId, clock.offsetNow());
        party(P1).andExpect(jsonPath("$.maintenanceDebt", equalTo(25_000)));
        quote(P2).andExpect(jsonPath("$.seconds", equalTo(600)));
        build(P1, "SEDE_FORMACAO")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("PARTY_IN_DEBT")));

        // A doação paga a dívida primeiro.
        donate(P2, 30_000);
        party(P1)
                .andExpect(jsonPath("$.maintenanceDebt", equalTo(0)))
                .andExpect(jsonPath("$.treasury", equalTo(5_000)));
        quote(P2).andExpect(jsonPath("$.seconds", equalTo(582)));
    }

    @Test
    void theHeadquartersMovesWhereTheLeaderIsOutsideVotingAndLosesTheSeatsAbroad() throws Exception {
        donate(P2, 100_000_000);
        moveHq().andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("PARTY_HQ_LOCKED")));
        travel(P1, "pi-floriano");

        // Votação de 24 h a partir de T0 + 24 h: a sede não muda.
        clock.set(ClockTestSupport.T0.plus(Duration.ofHours(25)));
        moveHq().andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("ELECTION_IN_PROGRESS")));
        for (Player player : List.of(P1, P2)) {
            command(player, UUID.randomUUID(), "/countries/PI/vote", Map.of("kind", "PARLAMENTAR", "partyId", partyId))
                    .andExpect(status().isCreated());
        }

        // Fim da votação: o partido tem as cadeiras do PI. Mudança no mesmo país: R$ 5 mi.
        clock.set(ClockTestSupport.T0.plus(Duration.ofHours(49)));
        // Só o líder vê a cotação: a província onde ele está e o custo.
        party(P1)
                .andExpect(jsonPath("$.hqMove.provinceId", equalTo("pi-floriano")))
                .andExpect(jsonPath("$.hqMove.otherCountry", equalTo(false)))
                .andExpect(jsonPath("$.hqMove.cost", equalTo(5_000_000)))
                .andExpect(jsonPath("$.hqMove.traveling", equalTo(false)));
        party(P2).andExpect(jsonPath("$.hqMove", nullValue()));
        moveHq()
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.hqProvinceId", equalTo("pi-floriano")))
                .andExpect(jsonPath("$.party.treasury", equalTo(95_000_000)))
                .andExpect(jsonPath("$.party.hqMoveAllowedAt", equalTo("2026-11-25T13:00:00Z")))
                .andExpect(jsonPath("$.party.ledger[0].kind", equalTo("SEDE")));
        assertThat(seatsInPi()).isPositive();

        travel(P1, "ce-sobral");
        moveHq().andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("PARTY_HQ_LOCKED")));

        // Sete dias depois, a próxima votação (T0 + 9 d a T0 + 10 d) ainda trava.
        clock.set(ClockTestSupport.T0.plus(Duration.ofDays(9)).plus(Duration.ofHours(2)));
        moveHq().andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("ELECTION_IN_PROGRESS")));

        // Para outro país: R$ 25 mi, e o partido perde as cadeiras no antigo.
        clock.set(ClockTestSupport.T0.plus(Duration.ofDays(10)).plus(Duration.ofHours(1)));
        party(P1)
                .andExpect(jsonPath("$.hqMove.countryId", equalTo("CE")))
                .andExpect(jsonPath("$.hqMove.otherCountry", equalTo(true)))
                .andExpect(jsonPath("$.hqMove.cost", equalTo(25_000_000)));
        moveHq()
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.hqProvinceId", equalTo("ce-sobral")))
                .andExpect(jsonPath("$.party.countryId", equalTo("CE")))
                .andExpect(jsonPath("$.party.treasury", equalTo(70_000_000)));
        assertThat(seatsInPi()).isZero();
    }

    // ------------------------------------------------------------- auxiliares

    private long seatsInPi() {
        return seats.findByWorldIdAndCountryIdOrderBySeatNo(worldId, "PI").stream()
                .filter(seat -> partyId.equals(seat.getPartyId()))
                .count();
    }

    private void travel(Player player, String provinceId) throws Exception {
        command(player, UUID.randomUUID(), "/me/travel", Map.of("provinceId", provinceId))
                .andExpect(status().isCreated());
        clock.advance(Duration.ofMinutes(30));
    }

    private void donate(Player player, long amount) throws Exception {
        command(player, UUID.randomUUID(), "/parties/" + partyId + "/donate", Map.of("amount", amount))
                .andExpect(status().isCreated());
    }

    private ResultActions build(Player player, String building) throws Exception {
        return command(player, UUID.randomUUID(), "/parties/" + partyId + "/buildings", Map.of("building", building));
    }

    private ResultActions moveHq() throws Exception {
        return command(P1, UUID.randomUUID(), "/parties/" + partyId + "/hq", Map.of());
    }

    private ResultActions quote(Player player) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/me/travel", worldId).param("to", "pi-parnaiba")
                .header("Authorization", TOKENS.get(player.id())));
    }

    private ResultActions party(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/parties/{p}", worldId, partyId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions command(Player player, UUID commandId, String path, Map<String, Object> body)
            throws Exception {
        Map<String, Object> payload = new HashMap<>(body);
        payload.put("commandId", commandId.toString());
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + path)
                .header("Authorization", TOKENS.get(player.id()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }
}
