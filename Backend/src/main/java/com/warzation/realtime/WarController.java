package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.WarRoomService;
import com.warzation.application.world.WarService;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.military.War;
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

/** Guerras do mundo (Docs/01, seção 9.3). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/wars")
public class WarController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final WarService wars;
    private final WarRoomService rooms;

    public WarController(WarService wars, WarRoomService rooms) {
        this.wars = wars;
        this.rooms = rooms;
    }

    public record ChatRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String body) {
    }

    /** Sala da guerra (Docs/06, T2): danos, partidos, gráfico por hora e chat. */
    @GetMapping("/{warId}/room")
    public WarRoomService.Room room(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String warId) {
        return rooms.room(player, worldId, warId);
    }

    /** Denuncia uma mensagem do chat da guerra; vai para a moderação do painel do admin. */
    @PostMapping("/{warId}/chat/{messageId}/report")
    public WarRoomService.Room report(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String warId, @PathVariable String messageId) {
        return rooms.report(player, worldId, warId, messageId);
    }

    /** Escreve no chat da guerra. */
    @PostMapping("/{warId}/chat")
    public ResponseEntity<WarRoomService.RoomResult> chat(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String warId, @Valid @RequestBody ChatRequest request) {
        WarRoomService.RoomResult result = rooms.post(player, UUID.fromString(request.commandId()), worldId, warId,
                request.body());
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }

    public record AttackRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull War.Side side) {
    }

    public record AutoRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull War.Side side,
            @NotNull WarService.AutoMode mode) {
    }

    public record CommandRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    /** Liga a guerra automática nesta guerra, substituindo a que estiver em curso. */
    @PostMapping("/{warId}/auto")
    public WarService.WarsView auto(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String warId, @Valid @RequestBody AutoRequest request) {
        return wars.startAuto(player, UUID.fromString(request.commandId()), worldId, warId, request.side(),
                request.mode());
    }

    /** Desliga a guerra automática ou sai da operação militar. */
    @PostMapping("/auto/stop")
    public WarService.WarsView stopAuto(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody CommandRequest request) {
        return wars.stopAuto(player, UUID.fromString(request.commandId()), worldId);
    }

    public record CeasefireRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull WarService.CeasefireAction action) {
    }

    /** Propõe, aceita, recusa ou retira o cessar-fogo de uma guerra de conquista. */
    @PostMapping("/{warId}/ceasefire")
    public WarService.WarsView ceasefire(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String warId, @Valid @RequestBody CeasefireRequest request) {
        return wars.ceasefire(player, UUID.fromString(request.commandId()), worldId, warId, request.action());
    }

    /** Abre a revolta contra o governo do próprio país. */
    @PostMapping("/revolt")
    public WarService.WarsView revolt(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody CommandRequest request) {
        return wars.startRevolt(player, UUID.fromString(request.commandId()), worldId);
    }

    /** Entra na operação militar da província onde o jogador está. */
    @PostMapping("/operation")
    public WarService.WarsView operation(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody CommandRequest request) {
        return wars.joinOperation(player, UUID.fromString(request.commandId()), worldId);
    }

    @GetMapping
    public WarService.WarsView wars(@CurrentPlayer Player player, @PathVariable String worldId) {
        return wars.view(player, worldId);
    }

    @PostMapping("/{warId}/attack")
    public ResponseEntity<WarService.AttackResult> attack(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String warId, @Valid @RequestBody AttackRequest request) {
        WarService.AttackResult result = wars.attack(player, UUID.fromString(request.commandId()), worldId, warId,
                request.side());
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }
}
