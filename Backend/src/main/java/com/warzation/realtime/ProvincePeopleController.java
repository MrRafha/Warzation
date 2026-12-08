package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.ProvincePeopleService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Jogadores, partidos com sede e governador de uma província (Docs/06, T5). */
@RestController
public class ProvincePeopleController {

    private final ProvincePeopleService people;

    public ProvincePeopleController(ProvincePeopleService people) {
        this.people = people;
    }

    @GetMapping("/api/v1/worlds/{worldId}/provinces/{provinceId}/people")
    public ProvincePeopleService.People people(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String provinceId) {
        return people.people(worldId, provinceId);
    }
}
