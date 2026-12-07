package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.PartyCommandResult;
import com.warzation.application.world.PartyService;
import com.warzation.application.world.PartyView;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.politics.PartyRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;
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

/** Partidos políticos (Docs/01, seção 8.2). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/parties")
public class PartyController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final PartyService partyService;

    public PartyController(PartyService partyService) {
        this.partyService = partyService;
    }

    public record CommandRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    public record FoundRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull String name) {
    }

    public record MemberRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String accountId) {
    }

    public record AnswerRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String accountId,
            @NotNull Boolean approve) {
    }

    public record RoleRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String accountId,
            @NotNull PartyRole role) {
    }

    public record SettingsRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Boolean openAccess,
            String acronym,
            String manifesto,
            String ideology) {
    }

    /** Salário diário por pessoa de cada cargo; cargo ausente fica com R$ 0. */
    public record SalariesRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull java.util.Map<PartyRole, Long> salaries) {
    }

    public record BuildRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull com.warzation.domain.politics.PartyBuilding building) {
    }

    public record AmountRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Long amount) {
    }

    /** Partidos ativos do mundo; {@code country} filtra pelo país da sede. */
    @GetMapping
    public List<PartyView.Summary> list(@PathVariable String worldId,
            @RequestParam(name = "country", required = false) String country) {
        return partyService.list(worldId, country);
    }

    @GetMapping("/{partyId}")
    public PartyView party(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId) {
        return partyService.view(player, worldId, partyId);
    }

    /** Funda um partido com sede na província onde o jogador está. */
    @PostMapping
    public ResponseEntity<PartyCommandResult> found(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody FoundRequest request) {
        return respond(partyService.found(player, UUID.fromString(request.commandId()), worldId, request.name()));
    }

    /** Entra (partido aberto) ou pede entrada (fechado). */
    @PostMapping("/{partyId}/join")
    public ResponseEntity<PartyCommandResult> join(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody CommandRequest request) {
        return respond(partyService.join(player, UUID.fromString(request.commandId()), worldId, partyId));
    }

    @PostMapping("/{partyId}/requests")
    public ResponseEntity<PartyCommandResult> answer(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody AnswerRequest request) {
        return respond(partyService.answer(player, UUID.fromString(request.commandId()), worldId, partyId,
                request.accountId(), request.approve()));
    }

    /** Sai do partido ou cancela o pedido de entrada. */
    @PostMapping("/{partyId}/leave")
    public ResponseEntity<PartyCommandResult> leave(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody CommandRequest request) {
        return respond(partyService.leave(player, UUID.fromString(request.commandId()), worldId, partyId));
    }

    @PostMapping("/{partyId}/kick")
    public ResponseEntity<PartyCommandResult> kick(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody MemberRequest request) {
        return respond(partyService.kick(player, UUID.fromString(request.commandId()), worldId, partyId,
                request.accountId()));
    }

    @PostMapping("/{partyId}/roles")
    public ResponseEntity<PartyCommandResult> role(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody RoleRequest request) {
        return respond(partyService.setRole(player, UUID.fromString(request.commandId()), worldId, partyId,
                request.accountId(), request.role()));
    }

    @PostMapping("/{partyId}/leader")
    public ResponseEntity<PartyCommandResult> leader(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody MemberRequest request) {
        return respond(partyService.transferLeadership(player, UUID.fromString(request.commandId()), worldId,
                partyId, request.accountId()));
    }

    @PostMapping("/{partyId}/settings")
    public ResponseEntity<PartyCommandResult> settings(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody SettingsRequest request) {
        return respond(partyService.configure(player, UUID.fromString(request.commandId()), worldId, partyId,
                request.openAccess(), request.acronym(), request.manifesto(), request.ideology()));
    }

    @PostMapping("/{partyId}/salaries")
    public ResponseEntity<PartyCommandResult> salaries(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody SalariesRequest request) {
        return respond(partyService.setSalaries(player, UUID.fromString(request.commandId()), worldId, partyId,
                request.salaries()));
    }

    @PostMapping("/{partyId}/buildings")
    public ResponseEntity<PartyCommandResult> build(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody BuildRequest request) {
        return respond(partyService.build(player, UUID.fromString(request.commandId()), worldId, partyId,
                request.building()));
    }

    /** Muda a sede para a província onde o líder está. */
    @PostMapping("/{partyId}/hq")
    public ResponseEntity<PartyCommandResult> moveHq(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody CommandRequest request) {
        return respond(partyService.moveHq(player, UUID.fromString(request.commandId()), worldId, partyId));
    }

    @PostMapping("/{partyId}/donate")
    public ResponseEntity<PartyCommandResult> donate(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody AmountRequest request) {
        return respond(partyService.donate(player, UUID.fromString(request.commandId()), worldId, partyId,
                request.amount()));
    }

    @PostMapping("/{partyId}/withdraw")
    public ResponseEntity<PartyCommandResult> withdraw(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody AmountRequest request) {
        return respond(partyService.withdraw(player, UUID.fromString(request.commandId()), worldId, partyId,
                request.amount()));
    }

    @PostMapping("/{partyId}/dissolve")
    public ResponseEntity<PartyCommandResult> dissolve(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String partyId, @Valid @RequestBody CommandRequest request) {
        return respond(partyService.dissolve(player, UUID.fromString(request.commandId()), worldId, partyId));
    }

    private static ResponseEntity<PartyCommandResult> respond(PartyCommandResult result) {
        HttpStatus status = result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }
}
