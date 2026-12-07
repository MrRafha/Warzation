package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.ChatService;
import com.warzation.application.world.ChatService.ChatResult;
import com.warzation.application.world.ChatService.ChatView;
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

/** Chat do país e anúncio fixo (Docs/01, seção 12). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/countries/{countryId}")
public class ChatController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    public record PostRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String body) {
    }

    public record CommandRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    /** {@code text} vazio ou nulo tira o anúncio. */
    public record AnnouncementRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String text) {
    }

    @GetMapping("/chat")
    public ChatView chat(@CurrentPlayer Player player, @PathVariable String worldId, @PathVariable String countryId) {
        return chatService.chat(player, worldId, countryId);
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResult> post(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody PostRequest request) {
        return respond(chatService.post(player, UUID.fromString(request.commandId()), worldId, countryId,
                request.body()));
    }

    @PostMapping("/chat/{messageId}/report")
    public ResponseEntity<ChatResult> report(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String messageId,
            @Valid @RequestBody CommandRequest request) {
        return respond(chatService.report(player, UUID.fromString(request.commandId()), worldId, countryId,
                messageId));
    }

    @PostMapping("/chat/{messageId}/remove")
    public ResponseEntity<ChatResult> remove(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String messageId,
            @Valid @RequestBody CommandRequest request) {
        return respond(chatService.remove(player, UUID.fromString(request.commandId()), worldId, countryId,
                messageId));
    }

    @PostMapping("/announcement")
    public ResponseEntity<ChatResult> announce(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody AnnouncementRequest request) {
        return respond(chatService.announce(player, UUID.fromString(request.commandId()), worldId, countryId,
                request.text()));
    }

    private static ResponseEntity<ChatResult> respond(ChatResult result) {
        HttpStatus status = result.status() == WorldCommandResult.Status.DUPLICATE ? HttpStatus.OK
                : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(result);
    }
}
