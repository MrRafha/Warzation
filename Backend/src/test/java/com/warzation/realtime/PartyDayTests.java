package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.clock.DayClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.IndexService;
import com.warzation.application.world.StateSalaryDay;
import com.warzation.application.world.WorldService;
import com.warzation.domain.politics.CabinetMember;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.CabinetRole;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import com.jayway.jsonpath.JsonPath;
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
 * Virada do dia da política (Docs/01, seções 8.2 e 8.9): salários e diamantes
 * dos membros de elite, inatividade de 14 dias e salário do Estado.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:partyday;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class PartyDayTests {

    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final Player P2 = new Player("jogador-2", "Jogador 2");
    private static final Player P3 = new Player("jogador-3", "Jogador 3");
    private static final Map<String, String> TOKENS = Map.of(
            "jogador-1", "Bearer token-de-teste-jogador-1",
            "jogador-2", "Bearer token-de-teste-jogador-2",
            "jogador-3", "Bearer token-de-teste-jogador-3");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WorldService worldService;

    @Autowired
    private WorldPlayerRepository players;

    @Autowired
    private WorldCountryRepository countries;

    @Autowired
    private WorldProvinceRepository provinces;

    @Autowired
    private CabinetMemberRepository cabinet;

    @Autowired
    private ProvinceGovernorRepository governors;

    @Autowired
    private IndexService indexService;

    @Autowired
    private StateSalaryDay stateSalary;

    @Autowired
    private DayClock days;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;

    private String worldId;
    private String partyId;

    /** Jogador 1 lidera o partido; Jogador 2 é vice e Jogador 3, membro. Todos nível 70. */
    @BeforeEach
    void foundAParty() throws Exception {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo da virada").world().id();
        for (Player player : List.of(P1, P2, P3)) {
            worldService.join(player, UUID.randomUUID(), worldId, "PI");
            setLevel(player, 70);
        }
        MvcBody founded = body(command(P1, UUID.randomUUID(), "/parties", Map.of("name", "Partido da Virada"))
                .andExpect(status().isCreated()));
        partyId = founded.read("$.party.id");
        command(P2, UUID.randomUUID(), "/parties/" + partyId + "/join", Map.of()).andExpect(status().isCreated());
        command(P3, UUID.randomUUID(), "/parties/" + partyId + "/join", Map.of()).andExpect(status().isCreated());
        command(P1, UUID.randomUUID(), "/parties/" + partyId + "/roles", Map.of("accountId", P2.id(), "role", "VICE"))
                .andExpect(status().isCreated());
    }

    @Test
    void eliteMembersShareTheTreasuryInProportionAndGenerateDiamonds() throws Exception {
        command(P2, UUID.randomUUID(), "/parties/" + partyId + "/salaries",
                Map.of("salaries", Map.of("VICE", 10)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", equalTo("PARTY_ROLE_REQUIRED")));
        command(P1, UUID.randomUUID(), "/parties/" + partyId + "/salaries",
                Map.of("salaries", Map.of("VICE", 2_500_001)))
                .andExpect(status().isBadRequest());
        command(P1, UUID.randomUUID(), "/parties/" + partyId + "/salaries",
                Map.of("salaries", Map.of("LIDER", 10)))
                .andExpect(status().isBadRequest());
        command(P1, UUID.randomUUID(), "/parties/" + partyId + "/salaries",
                Map.of("salaries", Map.of("VICE", 1000, "MEMBRO", 500)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.salaries.VICE", equalTo(1000)))
                .andExpect(jsonPath("$.party.salaries.MEMBRO", equalTo(500)))
                .andExpect(jsonPath("$.party.members[0].elite", equalTo(false)));
        command(P1, UUID.randomUUID(), "/parties/" + partyId + "/donate", Map.of("amount", 1000))
                .andExpect(status().isCreated());

        // Dias 1 e 2: ninguém tem 3 dias de partido; nada é pago.
        clock.advance(Duration.ofDays(2));
        days.processWorld(worldId, clock.offsetNow());
        assertThat(diamonds(P1)).isZero();
        party(P1).andExpect(jsonPath("$.treasury", equalTo(1000)));

        // Dia 3: os três entraram no jogo naquele dia e viraram elite.
        clock.advance(Duration.ofHours(23));
        for (Player player : List.of(P1, P2, P3)) {
            me(player);
        }
        long moneyP2 = money(P2);
        long moneyP3 = money(P3);
        clock.advance(Duration.ofHours(1));
        party(P1).andExpect(jsonPath("$.members[0].elite", equalTo(true)));
        days.processWorld(worldId, clock.offsetNow());

        // Devido 1.500, caixa 1.000: cada um recebe 2/3 do salário, arredondado para baixo.
        assertThat(money(P2) - moneyP2).isEqualTo(666);
        assertThat(money(P3) - moneyP3).isEqualTo(333);
        party(P1)
                .andExpect(jsonPath("$.treasury", equalTo(1)))
                .andExpect(jsonPath("$.ledger[0].kind", equalTo("SALARIO")));
        // 3 membros de elite = 30 diamantes: 15 ao líder e 15 ao vice, o único cargo de elite.
        assertThat(diamonds(P1)).isEqualTo(15);
        assertThat(diamonds(P2)).isEqualTo(15);
        assertThat(diamonds(P3)).isZero();

        // Dia 4: só o líder apareceu; o membro comum não recebe, o caixa quase vazio paga 0.
        clock.advance(Duration.ofHours(23));
        me(P1);
        clock.advance(Duration.ofHours(1));
        days.processWorld(worldId, clock.offsetNow());
        assertThat(diamonds(P1)).isEqualTo(25);
        assertThat(diamonds(P2)).isEqualTo(15);
    }

    @Test
    void inactiveMembersLeaveTheLeadershipPassesToTheViceAndAnEmptyPartyCloses() throws Exception {
        for (int day = 1; day <= 14; day++) {
            clock.advance(Duration.ofDays(1));
            me(P2);
            days.processWorld(worldId, clock.offsetNow());
        }
        party(P2)
                .andExpect(jsonPath("$.members", hasSize(1)))
                .andExpect(jsonPath("$.members[0].accountId", equalTo(P2.id())))
                .andExpect(jsonPath("$.members[0].role", equalTo("LIDER")));
        assertThat(player(P1).getPartyId()).isNull();
        assertThat(player(P3).getPartyId()).isNull();

        for (int day = 1; day <= 14; day++) {
            clock.advance(Duration.ofDays(1));
            days.processWorld(worldId, clock.offsetNow());
        }
        party(P2).andExpect(jsonPath("$.dissolvedAt", notNullValue()));
        assertThat(player(P2).getPartyId()).isNull();
    }

    @Test
    void theStatePaysTheHeadTheCabinetAndTheGovernorsInDiamonds() throws Exception {
        String capital = player(P3).getLocationProvinceId();
        transactions.executeWithoutResult(status -> {
            countries.findById(new WorldKey(worldId, "PI")).orElseThrow().setHead(P1.id());
            cabinet.save(new CabinetMember(worldId, "PI", CabinetRole.ECONOMIA, P2.id(), clock.offsetNow()));
            governors.save(new ProvinceGovernor(worldId, capital, P3.id(), clock.offsetNow()));
        });
        var indices = indexService.all(worldId);
        long countryValue = 0;
        for (WorldProvince province : provinces.findByWorldId(worldId)) {
            if (province.getCountryId().equals("PI")) {
                countryValue += stateSalary.provinceValue(indices.get(province.getId()));
            }
        }
        long capitalValue = stateSalary.provinceValue(indices.get(capital));

        clock.advance(Duration.ofDays(1));
        days.processWorld(worldId, clock.offsetNow());

        // Ninguém é elite do partido ainda: os diamantes vêm só do Estado.
        assertThat(diamonds(P1)).isEqualTo(countryValue * 35 / 100);
        assertThat(diamonds(P2)).isEqualTo(countryValue * 25 / 100);
        assertThat(diamonds(P3)).isEqualTo(capitalValue * 40 / 100);
        assertThat(countryValue).isPositive();
    }

    @Test
    void inParliamentarismThePrimeMinisterAndThePresidentSplitTheHeadShare() throws Exception {
        transactions.executeWithoutResult(status -> {
            var country = countries.findById(new WorldKey(worldId, "PI")).orElseThrow();
            country.changeForm(com.warzation.domain.politics.GovernmentForm.REPUBLICA_PARLAMENTARISTA,
                    clock.offsetNow());
            country.setHead(P1.id());
            country.setPrimeMinister(P2.id());
        });
        var indices = indexService.all(worldId);
        long countryValue = 0;
        for (WorldProvince province : provinces.findByWorldId(worldId)) {
            if (province.getCountryId().equals("PI")) {
                countryValue += stateSalary.provinceValue(indices.get(province.getId()));
            }
        }

        clock.advance(Duration.ofDays(1));
        days.processWorld(worldId, clock.offsetNow());

        assertThat(diamonds(P1)).isEqualTo(countryValue * 10 / 100);
        assertThat(diamonds(P2)).isEqualTo(countryValue * 25 / 100);
        assertThat(diamonds(P3)).isZero();
    }

    @Test
    void inAMonarchyTheMonarchsShareGrowsWithPrestigeAndThePrimeMinisterTakesTheRest() throws Exception {
        transactions.executeWithoutResult(status -> {
            var country = countries.findById(new WorldKey(worldId, "PI")).orElseThrow();
            country.changeForm(com.warzation.domain.politics.GovernmentForm.MONARQUIA_CONSTITUCIONAL,
                    clock.offsetNow());
            country.crown(P1.id(), clock.offsetNow().minusDays(3), true);
            country.addPrestige(50);
            country.setPrimeMinister(P2.id());
        });
        var indices = indexService.all(worldId);
        long countryValue = 0;
        for (WorldProvince province : provinces.findByWorldId(worldId)) {
            if (province.getCountryId().equals("PI")) {
                countryValue += stateSalary.provinceValue(indices.get(province.getId()));
            }
        }

        clock.advance(Duration.ofDays(1));
        days.processWorld(worldId, clock.offsetNow());

        // O monarca não votou: o prestígio cai de 50 para 47 antes do salário (10% + 10% × 47/100 = 14%).
        assertThat(diamonds(P1)).isEqualTo(countryValue * 14 / 100);
        assertThat(diamonds(P2)).isEqualTo(countryValue * 21 / 100);
    }

    @Test
    void inADictatorshipEveryStateSalaryIsHalved() throws Exception {
        transactions.executeWithoutResult(status -> {
            var country = countries.findById(new WorldKey(worldId, "PI")).orElseThrow();
            country.changeForm(com.warzation.domain.politics.GovernmentForm.DITADURA, clock.offsetNow());
            country.setHead(P1.id());
            cabinet.save(new CabinetMember(worldId, "PI", CabinetRole.ECONOMIA, P2.id(), clock.offsetNow()));
        });
        var indices = indexService.all(worldId);
        long halved = 0;
        for (WorldProvince province : provinces.findByWorldId(worldId)) {
            if (province.getCountryId().equals("PI")) {
                halved += stateSalary.provinceValue(indices.get(province.getId())) * 50 / 100;
            }
        }

        clock.advance(Duration.ofDays(1));
        days.processWorld(worldId, clock.offsetNow());

        assertThat(diamonds(P1)).isEqualTo(halved * 35 / 100);
        assertThat(diamonds(P2)).isEqualTo(halved * 25 / 100);
    }

    // ------------------------------------------------------------- auxiliares

    private void setLevel(Player player, int level) {
        transactions.executeWithoutResult(status -> ReflectionTestUtils.setField(
                players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow(), "level", level));
    }

    private WorldPlayer player(Player player) {
        return players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
    }

    private long diamonds(Player player) {
        return player(player).getDiamonds();
    }

    private long money(Player player) {
        return player(player).getMoney();
    }

    private void me(Player player) throws Exception {
        mockMvc.perform(get("/api/v1/worlds/{w}/me", worldId).header("Authorization", TOKENS.get(player.id())))
                .andExpect(status().isOk());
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

    private static MvcBody body(ResultActions actions) throws Exception {
        return new MvcBody(actions.andReturn().getResponse().getContentAsString());
    }

    private record MvcBody(String json) {
        String read(String path) {
            return JsonPath.read(json, path);
        }
    }
}
