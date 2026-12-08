package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.NewspaperService;
import com.warzation.application.world.PressService;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.press.AdLink;
import com.warzation.domain.press.NewspaperRole;
import java.util.Map;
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

/** Jornais (Docs/01, seção 10). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/newspapers")
public class NewspaperController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final NewspaperService newspapers;

    public NewspaperController(NewspaperService newspapers) {
        this.newspapers = newspapers;
    }

    public record CreateRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String name, String slogan, String language) {
    }

    public record InviteRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String accountId, @NotNull NewspaperRole role) {
    }

    public record AnswerRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Boolean accept) {
    }

    public record CommandRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    public record PublishRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String language, String title, String body) {
    }

    public record HeadlineRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String articleId) {
    }

    public record SubscribeRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Boolean subscribe) {
    }

    public record AdRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String text, @NotNull AdLink linkType, String linkId, @NotNull Integer hours) {
    }

    public record AdPolicyRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Long price, @NotNull Boolean paused) {
    }

    public record SalariesRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Map<NewspaperRole, Long> salaries) {
    }

    public record AmountRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Long amount) {
    }

    @PostMapping("/{newspaperId}/ads")
    public ResponseEntity<NewspaperService.NewspaperResult> advertise(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId, @Valid @RequestBody AdRequest request) {
        return respond(newspapers.advertise(player, id(request.commandId()), worldId, newspaperId, request.text(),
                request.linkType(), request.linkId(), request.hours()));
    }

    @PostMapping("/{newspaperId}/ad-policy")
    public ResponseEntity<NewspaperService.NewspaperResult> adPolicy(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody AdPolicyRequest request) {
        return respond(newspapers.adPolicy(player, id(request.commandId()), worldId, newspaperId, request.price(),
                request.paused()));
    }

    @PostMapping("/{newspaperId}/salaries")
    public ResponseEntity<NewspaperService.NewspaperResult> salaries(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody SalariesRequest request) {
        return respond(newspapers.salaries(player, id(request.commandId()), worldId, newspaperId,
                request.salaries()));
    }

    @PostMapping("/{newspaperId}/withdraw")
    public ResponseEntity<NewspaperService.NewspaperResult> withdrawCash(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody AmountRequest request) {
        return respond(newspapers.withdrawCash(player, id(request.commandId()), worldId, newspaperId,
                request.amount()));
    }

    @PostMapping("/{newspaperId}/official")
    public ResponseEntity<NewspaperService.NewspaperResult> inviteOfficial(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody CommandRequest request) {
        return respond(newspapers.inviteOfficial(player, id(request.commandId()), worldId, newspaperId));
    }

    @PostMapping("/{newspaperId}/official/answer")
    public ResponseEntity<NewspaperService.NewspaperResult> answerOfficial(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody AnswerRequest request) {
        return respond(newspapers.answerOfficial(player, id(request.commandId()), worldId, newspaperId,
                request.accept()));
    }

    @PostMapping("/{newspaperId}/move")
    public ResponseEntity<NewspaperService.NewspaperResult> move(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody CommandRequest request) {
        return respond(newspapers.move(player, id(request.commandId()), worldId, newspaperId));
    }

    @GetMapping
    public NewspaperService.ListView list(@CurrentPlayer Player player, @PathVariable String worldId) {
        return newspapers.list(player, worldId);
    }

    @GetMapping("/{newspaperId}")
    public NewspaperService.NewspaperView view(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String newspaperId) {
        return newspapers.view(player, worldId, newspaperId);
    }

    @PostMapping
    public ResponseEntity<NewspaperService.NewspaperResult> create(@CurrentPlayer Player player,
            @PathVariable String worldId, @Valid @RequestBody CreateRequest request) {
        return respond(newspapers.create(player, id(request.commandId()), worldId, request.name(), request.slogan(),
                request.language()));
    }

    @PostMapping("/{newspaperId}/invites")
    public ResponseEntity<NewspaperService.NewspaperResult> invite(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody InviteRequest request) {
        return respond(newspapers.invite(player, id(request.commandId()), worldId, newspaperId, request.accountId(),
                request.role()));
    }

    @PostMapping("/{newspaperId}/invites/answer")
    public ResponseEntity<NewspaperService.NewspaperResult> answer(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody AnswerRequest request) {
        return respond(newspapers.answer(player, id(request.commandId()), worldId, newspaperId, request.accept()));
    }

    @PostMapping("/{newspaperId}/staff/{accountId}/remove")
    public ResponseEntity<NewspaperService.NewspaperResult> remove(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId, @PathVariable String accountId,
            @Valid @RequestBody CommandRequest request) {
        return respond(newspapers.removeStaff(player, id(request.commandId()), worldId, newspaperId, accountId));
    }

    @PostMapping("/{newspaperId}/articles")
    public ResponseEntity<PressService.PressResult> publish(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody PublishRequest request) {
        PressService.PressResult result = newspapers.publish(player, id(request.commandId()), worldId, newspaperId,
                request.language(), request.title(), request.body());
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }

    @PostMapping("/{newspaperId}/headline")
    public ResponseEntity<NewspaperService.NewspaperResult> headline(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody HeadlineRequest request) {
        return respond(newspapers.headline(player, id(request.commandId()), worldId, newspaperId,
                request.articleId()));
    }

    @PostMapping("/{newspaperId}/articles/{articleId}/withdraw")
    public ResponseEntity<NewspaperService.NewspaperResult> withdraw(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId, @PathVariable String articleId,
            @Valid @RequestBody CommandRequest request) {
        return respond(newspapers.withdraw(player, id(request.commandId()), worldId, newspaperId, articleId));
    }

    @PostMapping("/{newspaperId}/subscribe")
    public ResponseEntity<NewspaperService.NewspaperResult> subscribe(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody SubscribeRequest request) {
        return respond(newspapers.subscribe(player, id(request.commandId()), worldId, newspaperId,
                request.subscribe()));
    }

    @PostMapping("/{newspaperId}/close")
    public ResponseEntity<NewspaperService.NewspaperResult> close(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String newspaperId,
            @Valid @RequestBody CommandRequest request) {
        return respond(newspapers.close(player, id(request.commandId()), worldId, newspaperId));
    }

    private static UUID id(String commandId) {
        return UUID.fromString(commandId);
    }

    private static ResponseEntity<NewspaperService.NewspaperResult> respond(
            NewspaperService.NewspaperResult result) {
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
