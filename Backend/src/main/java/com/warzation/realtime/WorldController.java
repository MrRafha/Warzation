package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.AccountView;
import com.warzation.application.world.PlayerView;
import com.warzation.application.world.ProvinceView;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.application.world.WorldEventView;
import com.warzation.application.world.WorldMapView;
import com.warzation.application.world.WorldService;
import com.warzation.application.world.WorldView;
import com.warzation.domain.world.WorldStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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

/** Lobby de mundos, entrada e saída, mapa e painel da província (Docs/03, seção 8.1). */
@RestController
@RequestMapping("/api/v1")
public class WorldController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final WorldService worldService;

    public WorldController(WorldService worldService) {
        this.worldService = worldService;
    }

    public record CreateWorldRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String scenarioId,
            @Size(max = WorldService.MAX_NAME_LENGTH) String name) {
    }

    public record JoinWorldRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String countryId) {
    }

    public record CommandOnlyRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    /** Conta do token e o mundo ativo dela. */
    @GetMapping("/accounts/me")
    public AccountView account(@CurrentPlayer Player player) {
        return worldService.account(player);
    }

    @GetMapping("/worlds")
    public List<WorldView> list(@RequestParam(required = false) WorldStatus status) {
        return worldService.list(status);
    }

    @GetMapping("/worlds/{worldId}")
    public WorldView get(@PathVariable String worldId) {
        return worldService.get(worldId);
    }

    /** Abre um mundo novo. Provisório: qualquer conta pode abrir até existir o painel de admin. */
    @PostMapping("/worlds")
    public ResponseEntity<WorldCommandResult> create(
            @CurrentPlayer Player player,
            @Valid @RequestBody CreateWorldRequest request) {
        return respond(worldService.create(
                player, UUID.fromString(request.commandId()), request.scenarioId(), request.name()));
    }

    @PostMapping("/worlds/{worldId}/join")
    public ResponseEntity<WorldCommandResult> join(
            @CurrentPlayer Player player,
            @PathVariable String worldId,
            @Valid @RequestBody JoinWorldRequest request) {
        return respond(worldService.join(player, UUID.fromString(request.commandId()), worldId, request.countryId()));
    }

    @PostMapping("/worlds/{worldId}/leave")
    public ResponseEntity<WorldCommandResult> leave(
            @CurrentPlayer Player player,
            @PathVariable String worldId,
            @Valid @RequestBody CommandOnlyRequest request) {
        return respond(worldService.leave(player, UUID.fromString(request.commandId()), worldId));
    }

    /** Estado do próprio jogador (só jogadores ativos do mundo). */
    @GetMapping("/worlds/{worldId}/me")
    public PlayerView me(@CurrentPlayer Player player, @PathVariable String worldId) {
        return worldService.me(player, worldId);
    }

    @GetMapping("/worlds/{worldId}/map")
    public WorldMapView map(@PathVariable String worldId) {
        return worldService.map(worldId);
    }

    @GetMapping("/worlds/{worldId}/provinces/{provinceId}")
    public ProvinceView province(@PathVariable String worldId, @PathVariable String provinceId) {
        return worldService.province(worldId, provinceId);
    }

    @GetMapping("/worlds/{worldId}/events")
    public List<WorldEventView> events(@PathVariable String worldId) {
        return worldService.events(worldId);
    }

    private static ResponseEntity<WorldCommandResult> respond(WorldCommandResult result) {
        HttpStatus status = result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }
}
