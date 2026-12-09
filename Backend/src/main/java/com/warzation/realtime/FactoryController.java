package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.FactoryCommandResult;
import com.warzation.application.world.FactoryService;
import com.warzation.application.world.FactoryView;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.economy.WageMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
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

/** Fábricas, emprego e trabalho (Docs/01, seção 5; Docs/03, seção 9). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}")
public class FactoryController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final FactoryService factoryService;

    public FactoryController(FactoryService factoryService) {
        this.factoryService = factoryService;
    }

    public record BuildRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull FactoryType type,
            @NotNull WageMode wageMode,
            @NotNull @Min(0) Long wageValue,
            @NotBlank String name) {
    }

    public record NameRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String name) {
    }

    public record IconRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String image) {
    }

    public record WageRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull WageMode mode,
            @NotNull @Min(0) Long value) {
    }

    public record AmountRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull @Min(1) Long amount) {
    }

    public record CommandOnlyRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    /** Fábricas de uma província (onde procurar emprego). */
    @GetMapping("/factories")
    public List<FactoryView> inProvince(@PathVariable String worldId, @RequestParam String province) {
        return factoryService.inProvince(worldId, province);
    }

    @GetMapping("/factories/{factoryId}")
    public FactoryView get(@PathVariable String worldId, @PathVariable String factoryId) {
        return factoryService.get(worldId, factoryId);
    }

    @GetMapping("/me/factories")
    public List<FactoryView> mine(@CurrentPlayer Player player, @PathVariable String worldId) {
        return factoryService.mine(player, worldId);
    }

    /** Abre uma fábrica na província onde o jogador está. */
    @PostMapping("/factories")
    public ResponseEntity<FactoryCommandResult> build(
            @CurrentPlayer Player player, @PathVariable String worldId, @Valid @RequestBody BuildRequest request) {
        return respond(factoryService.build(player, UUID.fromString(request.commandId()), worldId, request.type(),
                request.wageMode(), request.wageValue(), request.name()));
    }

    /** Troca o nome da fábrica (só o dono). */
    @PostMapping("/factories/{factoryId}/name")
    public ResponseEntity<FactoryCommandResult> rename(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String factoryId, @Valid @RequestBody NameRequest request) {
        return respond(factoryService.rename(player, UUID.fromString(request.commandId()), worldId, factoryId,
                request.name()));
    }

    /** Troca o ícone da fábrica (só o dono). */
    @PostMapping("/factories/{factoryId}/icon")
    public ResponseEntity<FactoryCommandResult> icon(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String factoryId, @Valid @RequestBody IconRequest request) {
        return respond(factoryService.icon(player, UUID.fromString(request.commandId()), worldId, factoryId,
                request.image()));
    }

    @PostMapping("/factories/{factoryId}/wage")
    public ResponseEntity<FactoryCommandResult> wage(
            @CurrentPlayer Player player, @PathVariable String worldId, @PathVariable String factoryId,
            @Valid @RequestBody WageRequest request) {
        return respond(factoryService.setWage(player, UUID.fromString(request.commandId()), worldId, factoryId,
                request.mode(), request.value()));
    }

    @PostMapping("/factories/{factoryId}/deposit")
    public ResponseEntity<FactoryCommandResult> deposit(
            @CurrentPlayer Player player, @PathVariable String worldId, @PathVariable String factoryId,
            @Valid @RequestBody AmountRequest request) {
        return respond(factoryService.deposit(player, UUID.fromString(request.commandId()), worldId, factoryId,
                request.amount()));
    }

    @PostMapping("/factories/{factoryId}/withdraw")
    public ResponseEntity<FactoryCommandResult> withdraw(
            @CurrentPlayer Player player, @PathVariable String worldId, @PathVariable String factoryId,
            @Valid @RequestBody AmountRequest request) {
        return respond(factoryService.withdraw(player, UUID.fromString(request.commandId()), worldId, factoryId,
                request.amount()));
    }

    @PostMapping("/factories/{factoryId}/upgrade")
    public ResponseEntity<FactoryCommandResult> upgrade(
            @CurrentPlayer Player player, @PathVariable String worldId, @PathVariable String factoryId,
            @Valid @RequestBody CommandOnlyRequest request) {
        return respond(factoryService.upgrade(player, UUID.fromString(request.commandId()), worldId, factoryId));
    }

    @PostMapping("/factories/{factoryId}/job")
    public ResponseEntity<FactoryCommandResult> takeJob(
            @CurrentPlayer Player player, @PathVariable String worldId, @PathVariable String factoryId,
            @Valid @RequestBody CommandOnlyRequest request) {
        return respond(factoryService.takeJob(player, UUID.fromString(request.commandId()), worldId, factoryId));
    }

    @PostMapping("/me/job/leave")
    public ResponseEntity<FactoryCommandResult> leaveJob(
            @CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody CommandOnlyRequest request) {
        return respond(factoryService.leaveJob(player, UUID.fromString(request.commandId()), worldId));
    }

    /** Um turno de trabalho no emprego atual. */
    @PostMapping("/me/work")
    public ResponseEntity<FactoryCommandResult> work(
            @CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody CommandOnlyRequest request) {
        return respond(factoryService.work(player, UUID.fromString(request.commandId()), worldId));
    }

    /** Estado do trabalho automático (Docs/06, T3). */
    @GetMapping("/me/work/auto")
    public FactoryService.AutoWorkView autoWork(@CurrentPlayer Player player, @PathVariable String worldId) {
        return factoryService.autoWork(player, worldId);
    }

    /** Liga o trabalho automático: 24 horas, um turno a cada 10 minutos. */
    @PostMapping("/me/work/auto")
    public FactoryService.AutoWorkView startAutoWork(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody CommandOnlyRequest request) {
        return factoryService.startAutoWork(player, UUID.fromString(request.commandId()), worldId);
    }

    @PostMapping("/me/work/auto/stop")
    public FactoryService.AutoWorkView stopAutoWork(@CurrentPlayer Player player, @PathVariable String worldId) {
        return factoryService.stopAutoWork(player, worldId);
    }

    private static ResponseEntity<FactoryCommandResult> respond(FactoryCommandResult result) {
        HttpStatus status = result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }
}
