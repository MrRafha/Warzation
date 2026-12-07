package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.GovernmentService;
import com.warzation.application.world.VoteResult;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.politics.CabinetRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Gabinete, chefe de Estado, governadores e carreira acadêmica (Docs/01, seções 6, 8.6 e 8.10). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/countries/{countryId}")
public class GovernmentController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final GovernmentService governmentService;

    public GovernmentController(GovernmentService governmentService) {
        this.governmentService = governmentService;
    }

    /** {@code accountId} nulo deixa o cargo vago. */
    public record AppointRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String accountId) {
    }

    public record HeadRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String accountId) {
    }

    public record CommandRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    public record AnswerRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Boolean approve) {
    }

    @PostMapping("/cabinet/{role}")
    public ResponseEntity<VoteResult> appoint(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable CabinetRole role,
            @Valid @RequestBody AppointRequest request) {
        return respond(governmentService.appoint(player, UUID.fromString(request.commandId()), worldId, countryId,
                role, blankToNull(request.accountId())));
    }

    @PostMapping("/cabinet/resign")
    public ResponseEntity<VoteResult> resign(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody CommandRequest request) {
        return respond(governmentService.resign(player, UUID.fromString(request.commandId()), worldId, countryId));
    }

    @PostMapping("/head")
    public ResponseEntity<VoteResult> transferHead(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody HeadRequest request) {
        return respond(governmentService.transferHead(player, UUID.fromString(request.commandId()), worldId,
                countryId, request.accountId()));
    }

    @PostMapping("/prime-minister")
    public ResponseEntity<VoteResult> appointPrimeMinister(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody HeadRequest request) {
        return respond(governmentService.appointPrimeMinister(player, UUID.fromString(request.commandId()), worldId,
                countryId, request.accountId()));
    }

    /** {@code rank} nulo tira o título. */
    public record TitleRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String accountId,
            com.warzation.domain.politics.NobleTitle.Rank rank) {
    }

    @PostMapping("/titles")
    public ResponseEntity<VoteResult> grantTitle(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody TitleRequest request) {
        return respond(governmentService.grantTitle(player, UUID.fromString(request.commandId()), worldId,
                countryId, request.accountId(), request.rank()));
    }

    @PostMapping("/governors/{provinceId}")
    public ResponseEntity<VoteResult> appointGovernor(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String provinceId,
            @Valid @RequestBody AppointRequest request) {
        return respond(governmentService.appointGovernor(player, UUID.fromString(request.commandId()), worldId,
                countryId, provinceId, blankToNull(request.accountId())));
    }

    @PostMapping("/academic/{accountId}")
    public ResponseEntity<VoteResult> answerAcademic(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String accountId,
            @Valid @RequestBody AnswerRequest request) {
        return respond(governmentService.answerAcademic(player, UUID.fromString(request.commandId()), worldId,
                countryId, accountId, request.approve()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static ResponseEntity<VoteResult> respond(VoteResult result) {
        HttpStatus status = result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }
}
