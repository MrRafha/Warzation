package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.PressService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Imprensa: artigos, votos e comentários (Docs/01, seção 10). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}")
public class PressController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final PressService press;

    public PressController(PressService press) {
        this.press = press;
    }

    public record PublishRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String language, String title, String body) {
    }

    public record EditRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String title, String body) {
    }

    public record VoteRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Boolean up) {
    }

    public record CommentRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String parentId, String body) {
    }

    public record LikeRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    @GetMapping("/articles")
    public PressService.FeedView feed(@CurrentPlayer Player player, @PathVariable String worldId,
            @RequestParam(required = false) String language,
            @RequestParam(defaultValue = "RECENTES") PressService.Sort sort,
            @RequestParam(defaultValue = "0") int page) {
        return press.feed(player, worldId, language, sort, page);
    }

    @GetMapping("/articles/{articleId}")
    public PressService.ArticleView article(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String articleId) {
        return press.article(player, worldId, articleId);
    }

    @PostMapping("/articles")
    public ResponseEntity<PressService.PressResult> publish(@CurrentPlayer Player player,
            @PathVariable String worldId, @Valid @RequestBody PublishRequest request) {
        return respond(press.publish(player, UUID.fromString(request.commandId()), worldId, request.language(),
                request.title(), request.body()));
    }

    @PostMapping("/articles/{articleId}/edit")
    public ResponseEntity<PressService.PressResult> edit(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String articleId, @Valid @RequestBody EditRequest request) {
        return respond(press.edit(player, UUID.fromString(request.commandId()), worldId, articleId, request.title(),
                request.body()));
    }

    @PostMapping("/articles/{articleId}/vote")
    public ResponseEntity<PressService.PressResult> vote(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String articleId, @Valid @RequestBody VoteRequest request) {
        return respond(press.vote(player, UUID.fromString(request.commandId()), worldId, articleId, request.up()));
    }

    @PostMapping("/articles/{articleId}/comments")
    public ResponseEntity<PressService.PressResult> comment(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String articleId, @Valid @RequestBody CommentRequest request) {
        return respond(press.comment(player, UUID.fromString(request.commandId()), worldId, articleId,
                request.parentId(), request.body()));
    }

    @PostMapping("/comments/{commentId}/like")
    public ResponseEntity<PressService.PressResult> like(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String commentId, @Valid @RequestBody LikeRequest request) {
        return respond(press.like(player, UUID.fromString(request.commandId()), worldId, commentId));
    }

    private static ResponseEntity<PressService.PressResult> respond(PressService.PressResult result) {
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
