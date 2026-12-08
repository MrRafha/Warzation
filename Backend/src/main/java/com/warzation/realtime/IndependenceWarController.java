package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.IndependenceWar;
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

/** Declaração e guerra de independência de uma província (Docs/01, seção 9.6). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/provinces/{provinceId}/independence")
public class IndependenceWarController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final IndependenceWar independence;

    public IndependenceWarController(IndependenceWar independence) {
        this.independence = independence;
    }

    public record SignRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String motto) {
    }

    @GetMapping
    public IndependenceWar.View view(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String provinceId) {
        return independence.view(player, worldId, provinceId);
    }

    @PostMapping("/sign")
    public ResponseEntity<IndependenceWar.SignResult> sign(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String provinceId, @Valid @RequestBody SignRequest request) {
        IndependenceWar.SignResult result = independence.sign(player, UUID.fromString(request.commandId()), worldId,
                provinceId, request.motto());
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
