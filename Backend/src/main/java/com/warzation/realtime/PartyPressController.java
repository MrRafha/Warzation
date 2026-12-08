package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.PartyPressService;
import com.warzation.application.world.PressService;
import com.warzation.application.world.WorldCommandResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Imprensa do partido: o porta-voz publica em nome do partido (Docs/01, seção 10). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/party-press")
public class PartyPressController {

    private final PartyPressService partyPress;

    public PartyPressController(PartyPressService partyPress) {
        this.partyPress = partyPress;
    }

    public record PublishRequest(
            @NotBlank @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                    message = "deve ser um UUID") String commandId,
            String language, String title, String body) {
    }

    /** Situação do porta-voz; para quem não é porta-voz, o partido vem nulo. */
    @GetMapping
    public PartyPressService.Status status(@CurrentPlayer Player player, @PathVariable String worldId) {
        return partyPress.status(player, worldId);
    }

    @PostMapping
    public ResponseEntity<PressService.PressResult> publish(@CurrentPlayer Player player,
            @PathVariable String worldId, @Valid @RequestBody PublishRequest request) {
        PressService.PressResult result = partyPress.publish(player, UUID.fromString(request.commandId()), worldId,
                request.language(), request.title(), request.body());
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
