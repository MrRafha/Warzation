package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.ProfileService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Perfil de outros jogadores e busca por nome (Docs/01, seção 13.3, página Oyuncu Profili). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/players")
public class ProfileController {

    private final ProfileService profiles;

    public ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    /** Busca jogadores ativos pelo nome (até 20). */
    @GetMapping
    public List<ProfileService.Found> search(@CurrentPlayer Player player, @PathVariable String worldId,
            @RequestParam(name = "name", defaultValue = "") String name) {
        return profiles.search(worldId, name);
    }

    /** Perfil público; saldo e diamantes ficam de fora. */
    @GetMapping("/{accountId}")
    public ProfileService.Profile profile(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String accountId) {
        return profiles.profile(player.id(), worldId, accountId);
    }
}
