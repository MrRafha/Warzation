package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.Independence;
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

/** Eleição de fundação da província independente (Docs/01, seção 8.7). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/provinces/{provinceId}/founding")
public class FoundingController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final Independence independence;

    public FoundingController(Independence independence) {
        this.independence = independence;
    }

    public record VoteRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String candidateAccountId) {
    }

    @GetMapping
    public Independence.FoundingView founding(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String provinceId) {
        return independence.view(player, worldId, provinceId);
    }

    @PostMapping("/vote")
    public ResponseEntity<Independence.FoundingResult> vote(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String provinceId, @Valid @RequestBody VoteRequest request) {
        Independence.FoundingResult result = independence.vote(player, UUID.fromString(request.commandId()), worldId,
                provinceId, request.candidateAccountId());
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
