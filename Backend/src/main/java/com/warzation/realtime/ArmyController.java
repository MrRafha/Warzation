package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.ArmyService;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.military.UnitType;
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

/** Quartel do jogador (Docs/01, seção 9.1). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/me/army")
public class ArmyController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final ArmyService army;

    public ArmyController(ArmyService army) {
        this.army = army;
    }

    public record TrainRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull UnitType unit, @NotNull Long amount, ArmyService.Target target) {
    }

    public record DismissRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull UnitType unit, @NotNull Long amount) {
    }

    public record MoveRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull UnitType unit, @NotNull Long amount, @NotNull ArmyService.Target to) {
    }

    @GetMapping
    public ArmyService.ArmyView army(@CurrentPlayer Player player, @PathVariable String worldId) {
        return army.view(player, worldId);
    }

    @PostMapping("/train")
    public ResponseEntity<ArmyService.ArmyResult> train(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody TrainRequest request) {
        return respond(army.train(player, UUID.fromString(request.commandId()), worldId, request.unit(),
                request.amount(), request.target() == null ? ArmyService.Target.MAIN : request.target()));
    }

    @PostMapping("/dismiss")
    public ResponseEntity<ArmyService.ArmyResult> dismiss(@CurrentPlayer Player player,
            @PathVariable String worldId, @Valid @RequestBody DismissRequest request) {
        return respond(army.dismiss(player, UUID.fromString(request.commandId()), worldId, request.unit(),
                request.amount()));
    }

    @PostMapping("/move")
    public ResponseEntity<ArmyService.ArmyResult> move(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody MoveRequest request) {
        return respond(army.move(player, UUID.fromString(request.commandId()), worldId, request.unit(),
                request.amount(), request.to()));
    }

    private static ResponseEntity<ArmyService.ArmyResult> respond(ArmyService.ArmyResult result) {
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
