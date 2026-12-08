package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.Embargoes;
import com.warzation.application.world.WorldCommandResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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

/** Embargos do país, na aba de diplomacia (Docs/01, seção 5.4). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/countries/{countryId}/embargoes")
public class EmbargoController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final Embargoes embargoes;

    public EmbargoController(Embargoes embargoes) {
        this.embargoes = embargoes;
    }

    public record EmbargoRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String targetCountryId, @NotNull Embargoes.Action action) {
    }

    @GetMapping
    public Embargoes.EmbargoesView view(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId) {
        return embargoes.view(player, worldId, countryId);
    }

    @PostMapping
    public ResponseEntity<Embargoes.EmbargoResult> act(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody EmbargoRequest request) {
        Embargoes.EmbargoResult result = embargoes.act(player, UUID.fromString(request.commandId()), worldId,
                countryId, request.targetCountryId(), request.action());
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
