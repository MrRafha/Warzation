package com.warzation.realtime;

import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Regras v0 em vigor. A duração do dia já vem em segundos e com a velocidade do
 * servidor aplicada, para o cliente não refazer a conta.
 */
@RestController
@RequestMapping("/api/v1/rules")
public class RulesController {

    private final GameRules rules;

    public RulesController(GameRules rules) {
        this.rules = rules;
    }

    public record RulesView(
            boolean provisional,
            int speed,
            long daySeconds,
            GameRulesFile.World world,
            GameRulesFile.Clock clock,
            GameRulesFile.Player player,
            GameRulesFile.Travel travel,
            GameRulesFile.Skills skills,
            GameRulesFile.Buildings buildings,
            GameRulesFile.Economy economy,
            GameRulesFile.Politics politics,
            GameRulesFile.Classes classes,
            GameRulesFile.Profile profile,
            GameRulesFile.ProvinceIncome provinceIncome) {
    }

    @GetMapping
    public RulesView rules() {
        return new RulesView(rules.provisional(), rules.speed(), rules.dayDuration().toSeconds(), rules.world(),
                rules.clock(), rules.player(), rules.travel(), rules.skills(), rules.buildings(), rules.economy(),
                rules.politics(), rules.classes(), rules.profile(), rules.provinceIncome());
    }
}
