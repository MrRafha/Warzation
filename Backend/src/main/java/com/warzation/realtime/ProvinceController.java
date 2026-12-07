package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.PlayerCommandResult;
import com.warzation.application.world.ProvinceCommandResult;
import com.warzation.application.world.ProvinceService;
import com.warzation.application.world.ProvinceView;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.province.BuildingType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Província: leitura, doação ao tesouro, prédios e carreira acadêmica (Docs/01, seção 7). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}")
public class ProvinceController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final ProvinceService provinceService;

    public ProvinceController(ProvinceService provinceService) {
        this.provinceService = provinceService;
    }

    public record DonateRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            Long money, Long couro, Long trm, Long petroleo, Long ouro) {
    }

    public record BuildRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull BuildingType type,
            @NotNull Integer count) {
    }

    /** {@code provinceId} nulo cancela a carreira. */
    public record AcademicRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String provinceId) {
    }

    @GetMapping("/provinces/{provinceId}")
    public ProvinceView province(@PathVariable String worldId, @PathVariable String provinceId) {
        return provinceService.view(worldId, provinceId);
    }

    @PostMapping("/provinces/{provinceId}/donate")
    public ResponseEntity<ProvinceCommandResult> donate(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String provinceId, @Valid @RequestBody DonateRequest request) {
        Map<Resource, Long> resources = new EnumMap<>(Resource.class);
        resources.put(Resource.COURO, orZero(request.couro()));
        resources.put(Resource.TRM, orZero(request.trm()));
        resources.put(Resource.PETROLEO, orZero(request.petroleo()));
        resources.put(Resource.OURO, orZero(request.ouro()));
        return respond(provinceService.donate(player, UUID.fromString(request.commandId()), worldId, provinceId,
                orZero(request.money()), resources));
    }

    @PostMapping("/provinces/{provinceId}/build")
    public ResponseEntity<ProvinceCommandResult> build(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String provinceId, @Valid @RequestBody BuildRequest request) {
        return respond(provinceService.build(player, UUID.fromString(request.commandId()), worldId, provinceId,
                request.type(), request.count()));
    }

    @PostMapping("/me/academic")
    public ResponseEntity<PlayerCommandResult> academic(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody AcademicRequest request) {
        PlayerCommandResult result = provinceService.setAcademic(player, UUID.fromString(request.commandId()),
                worldId, request.provinceId() == null || request.provinceId().isBlank() ? null : request.provinceId());
        return ResponseEntity.status(status(result.status())).body(result);
    }

    private static long orZero(Long value) {
        return value == null ? 0 : value;
    }

    private static HttpStatus status(WorldCommandResult.Status status) {
        return status == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED : HttpStatus.OK;
    }

    private static ResponseEntity<ProvinceCommandResult> respond(ProvinceCommandResult result) {
        return ResponseEntity.status(status(result.status())).body(result);
    }
}
