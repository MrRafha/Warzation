package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.HomeService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Dados do Início (Docs/06, T1): posição no país, situação mundial e notícias mundiais. */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}")
public class HomeController {

    private final HomeService home;

    public HomeController(HomeService home) {
        this.home = home;
    }

    @GetMapping("/home")
    public HomeService.Home home(@CurrentPlayer Player player, @PathVariable String worldId) {
        return home.home(player, worldId);
    }

    /** Mais notícias mundiais, das mais novas para as mais antigas. */
    @GetMapping("/news")
    public List<HomeService.News> news(@CurrentPlayer Player player, @PathVariable String worldId,
            @RequestParam(name = "limit", defaultValue = "30") int limit) {
        return home.news(player, worldId, limit);
    }
}
