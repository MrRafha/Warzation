package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.Visas;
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

/** Vistos de um país (Docs/01, seção 8.8). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/countries/{countryId}/visas")
public class VisaController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final Visas visas;

    public VisaController(Visas visas) {
        this.visas = visas;
    }

    public record CommandRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    @GetMapping
    public Visas.VisasView visas(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId) {
        return visas.view(player, worldId, countryId);
    }

    @PostMapping
    public ResponseEntity<Visas.VisaResult> request(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody CommandRequest request) {
        return respond(visas.request(player, UUID.fromString(request.commandId()), worldId, countryId));
    }

    @PostMapping("/{accountId}/approve")
    public ResponseEntity<Visas.VisaResult> approve(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String accountId,
            @Valid @RequestBody CommandRequest request) {
        return decide(player, worldId, countryId, accountId, request, Visas.Decision.APROVAR);
    }

    @PostMapping("/{accountId}/refuse")
    public ResponseEntity<Visas.VisaResult> refuse(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String accountId,
            @Valid @RequestBody CommandRequest request) {
        return decide(player, worldId, countryId, accountId, request, Visas.Decision.RECUSAR);
    }

    @PostMapping("/{accountId}/revoke")
    public ResponseEntity<Visas.VisaResult> revoke(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String accountId,
            @Valid @RequestBody CommandRequest request) {
        return decide(player, worldId, countryId, accountId, request, Visas.Decision.REVOGAR);
    }

    private ResponseEntity<Visas.VisaResult> decide(Player player, String worldId, String countryId,
            String accountId, CommandRequest request, Visas.Decision decision) {
        return respond(visas.decide(player, UUID.fromString(request.commandId()), worldId, countryId, accountId,
                decision));
    }

    private static ResponseEntity<Visas.VisaResult> respond(Visas.VisaResult result) {
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
