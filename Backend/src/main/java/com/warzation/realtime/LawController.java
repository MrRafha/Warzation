package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.BillCommandResult;
import com.warzation.application.world.BillsView;
import com.warzation.application.world.LawService;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.politics.BillKind;
import com.warzation.domain.politics.GovernmentForm;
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

/** Projetos de lei de um país (Docs/01, seção 8.5). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/countries/{countryId}/bills")
public class LawController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final LawService lawService;

    public LawController(LawService lawService) {
        this.lawService = lawService;
    }

    public record ProposeRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull BillKind kind,
            String title,
            String description,
            String resource,
            Integer percent,
            Integer size,
            String name,
            GovernmentForm form,
            String accountId,
            String provinceId,
            String countryId,
            Boolean closed,
            String targetProvinceId) {
    }

    public record VoteRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Boolean approve) {
    }

    public record CommandRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    @GetMapping
    public BillsView bills(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId) {
        return lawService.bills(player, worldId, countryId);
    }

    @PostMapping
    public ResponseEntity<BillCommandResult> propose(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @Valid @RequestBody ProposeRequest request) {
        return respond(lawService.propose(player, UUID.fromString(request.commandId()), worldId, countryId,
                new LawService.Proposal(request.kind(), request.title(), request.description(), request.resource(),
                        request.percent(), request.size(), request.name(), request.form(), request.accountId(),
                        request.provinceId(), request.countryId(), request.closed(),
                        request.targetProvinceId())));
    }

    @PostMapping("/{billId}/vote")
    public ResponseEntity<BillCommandResult> vote(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String billId, @Valid @RequestBody VoteRequest request) {
        return respond(lawService.vote(player, UUID.fromString(request.commandId()), worldId, countryId, billId,
                request.approve()));
    }

    @PostMapping("/{billId}/veto")
    public ResponseEntity<BillCommandResult> veto(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String billId,
            @Valid @RequestBody CommandRequest request) {
        return respond(lawService.veto(player, UUID.fromString(request.commandId()), worldId, countryId, billId));
    }

    @PostMapping("/{billId}/return")
    public ResponseEntity<BillCommandResult> returnBill(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String billId,
            @Valid @RequestBody CommandRequest request) {
        return respond(lawService.returnBill(player, UUID.fromString(request.commandId()), worldId, countryId,
                billId));
    }

    @PostMapping("/{billId}/withdraw")
    public ResponseEntity<BillCommandResult> withdraw(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String countryId, @PathVariable String billId,
            @Valid @RequestBody CommandRequest request) {
        return respond(lawService.withdraw(player, UUID.fromString(request.commandId()), worldId, countryId,
                billId));
    }

    private static ResponseEntity<BillCommandResult> respond(BillCommandResult result) {
        HttpStatus status = result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }
}
