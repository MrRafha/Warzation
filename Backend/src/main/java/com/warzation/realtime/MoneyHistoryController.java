package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.MoneyHistoryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Histórico econômico de 48 horas do próprio jogador (Docs/06, T4). */
@RestController
public class MoneyHistoryController {

    private final MoneyHistoryService history;

    public MoneyHistoryController(MoneyHistoryService history) {
        this.history = history;
    }

    @GetMapping("/api/v1/worlds/{worldId}/me/money-history")
    public MoneyHistoryService.History history(@CurrentPlayer Player player, @PathVariable String worldId) {
        return history.history(player, worldId);
    }
}
