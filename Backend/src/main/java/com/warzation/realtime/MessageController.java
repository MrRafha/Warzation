package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.MessageService;
import com.warzation.application.world.MessageService.InboxResult;
import com.warzation.application.world.MessageService.InboxView;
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

/** Mensagens privadas e mensagem de Estado (Docs/01, seções 8.6 e 12). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}")
public class MessageController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    public record SendRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String toAccountId,
            String body) {
    }

    public record CommandRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    public record StateRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String body) {
    }

    @GetMapping("/messages")
    public InboxView inbox(@CurrentPlayer Player player, @PathVariable String worldId) {
        return messageService.inbox(player, worldId);
    }

    @PostMapping("/messages")
    public ResponseEntity<InboxResult> send(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody SendRequest request) {
        return respond(messageService.send(player, UUID.fromString(request.commandId()), worldId,
                request.toAccountId(), request.body()));
    }

    @PostMapping("/messages/read")
    public ResponseEntity<InboxResult> read(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody CommandRequest request) {
        return respond(messageService.read(player, UUID.fromString(request.commandId()), worldId));
    }

    @PostMapping("/countries/{countryId}/state-message")
    public ResponseEntity<InboxResult> stateMessage(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody StateRequest request) {
        return respond(messageService.stateMessage(player, UUID.fromString(request.commandId()), worldId,
                countryId, request.body()));
    }

    private static ResponseEntity<InboxResult> respond(InboxResult result) {
        HttpStatus status = result.status() == WorldCommandResult.Status.DUPLICATE ? HttpStatus.OK
                : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(result);
    }
}
