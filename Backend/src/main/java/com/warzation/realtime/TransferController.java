package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.Transfers;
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

/** Transferência de dinheiro entre jogadores (Docs/01, seção 5.5). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/me/transfers")
public class TransferController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final Transfers transfers;

    public TransferController(Transfers transfers) {
        this.transfers = transfers;
    }

    public record SendRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String toAccountId, @NotNull Long amount) {
    }

    @GetMapping
    public Transfers.TransfersView view(@CurrentPlayer Player player, @PathVariable String worldId) {
        return transfers.view(player, worldId);
    }

    @PostMapping
    public ResponseEntity<Transfers.TransferResult> send(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody SendRequest request) {
        Transfers.TransferResult result = transfers.send(player, UUID.fromString(request.commandId()), worldId,
                request.toAccountId(), request.amount());
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
