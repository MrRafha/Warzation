package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RulesControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void exposesTheV0RulesWithTheDayInSeconds() throws Exception {
        mockMvc.perform(get("/api/v1/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provisional", equalTo(true)))
                .andExpect(jsonPath("$.speed", equalTo(1)))
                .andExpect(jsonPath("$.daySeconds", equalTo(86400)))
                .andExpect(jsonPath("$.world.seasonDays", equalTo(45)))
                .andExpect(jsonPath("$.world.registrationDays", equalTo(15)))
                .andExpect(jsonPath("$.world.maxPlayers", equalTo(300)))
                .andExpect(jsonPath("$.world.startingMoney", equalTo(5000)))
                .andExpect(jsonPath("$.clock.maxCatchUpDays", equalTo(3)))
                .andExpect(jsonPath("$.buildings.types.ESCOLA.money", equalTo(100000)))
                .andExpect(jsonPath("$.buildings.types.HOSPITAL.resources.OURO", equalTo(440)))
                .andExpect(jsonPath("$.buildings.healthRegenTop", equalTo(7)))
                .andExpect(jsonPath("$.economy.workHpCost", equalTo(100)))
                .andExpect(jsonPath("$.economy.factories.DIAMANTE.buildCost", equalTo(10000)))
                .andExpect(jsonPath("$.economy.factories.OURO.scientistRequired", equalTo(100)))
                .andExpect(jsonPath("$.politics.partySalaryMax", equalTo(2500000)))
                .andExpect(jsonPath("$.politics.partyBuildingCosts[0]", equalTo(5000000)))
                .andExpect(jsonPath("$.classes.changeLockDays", equalTo(7)))
                .andExpect(jsonPath("$.classes.rebelIndependenceDiamonds", equalTo(125)));
    }
}
