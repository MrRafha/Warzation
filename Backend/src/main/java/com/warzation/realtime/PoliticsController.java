package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.ElectionService;
import com.warzation.application.world.PoliticsView;
import com.warzation.application.world.VoteResult;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.politics.ElectionKind;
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

/** Governo, eleições e parlamento de um país (Docs/01, seções 8.1 e 8.4). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/countries/{countryId}")
public class PoliticsController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final ElectionService electionService;

    public PoliticsController(ElectionService electionService) {
        this.electionService = electionService;
    }

    public record VoteRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull ElectionKind kind,
            @NotBlank String partyId) {
    }

    @GetMapping("/politics")
    public PoliticsView politics(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId) {
        return electionService.politics(player, worldId, countryId);
    }

    /** Cidadãos ativos do país, para escolher ministros e governadores. */
    @GetMapping("/citizens")
    public java.util.List<PoliticsView.Citizen> citizens(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId) {
        return electionService.citizens(worldId, countryId);
    }

    /** Vota na eleição aberta: presidencial (no candidato do partido) ou parlamentar (na lista). */
    @PostMapping("/vote")
    public ResponseEntity<VoteResult> vote(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody VoteRequest request) {
        VoteResult result = electionService.vote(player, UUID.fromString(request.commandId()), worldId, countryId,
                request.kind(), request.partyId());
        HttpStatus status = result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }
}
