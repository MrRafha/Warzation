package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.PlayerCommandResult;
import com.warzation.application.world.SkillService;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.domain.skill.Passive;
import com.warzation.domain.skill.PlayerClass;
import com.warzation.domain.skill.Skill;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Habilidades, passivas e classe (Docs/01, seções 5.6 e 6). O estado aparece em {@code GET /worlds/{id}/me}. */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/me")
public class SkillController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final SkillService skillService;

    public SkillController(SkillService skillService) {
        this.skillService = skillService;
    }

    public record UpgradeRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Skill skill) {
    }

    public record PassivesRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Integer propaganda,
            @NotNull Integer impostos,
            @NotNull Integer vooRapido,
            @NotNull Integer armazemGrande) {
    }

    public record ClassRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull PlayerClass playerClass) {
    }

    /** Escolhe ou troca a classe (trava de 7 dias depois de cada escolha). */
    @PostMapping("/class")
    public ResponseEntity<PlayerCommandResult> chooseClass(
            @CurrentPlayer Player player, @PathVariable String worldId, @Valid @RequestBody ClassRequest request) {
        return respond(skillService.chooseClass(player, UUID.fromString(request.commandId()), worldId,
                request.playerClass()));
    }

    /** Começa a subir uma habilidade um nível (uma por vez). */
    @PostMapping("/skills/upgrade")
    public ResponseEntity<PlayerCommandResult> upgrade(
            @CurrentPlayer Player player, @PathVariable String worldId, @Valid @RequestBody UpgradeRequest request) {
        return respond(skillService.upgrade(player, UUID.fromString(request.commandId()), worldId, request.skill()));
    }

    /** Distribui os pontos passivos; trocar a distribuição é grátis. */
    @PostMapping("/passives")
    public ResponseEntity<PlayerCommandResult> passives(
            @CurrentPlayer Player player, @PathVariable String worldId, @Valid @RequestBody PassivesRequest request) {
        Map<Passive, Integer> values = new EnumMap<>(Passive.class);
        values.put(Passive.PROPAGANDA, request.propaganda());
        values.put(Passive.IMPOSTOS, request.impostos());
        values.put(Passive.VOO_RAPIDO, request.vooRapido());
        values.put(Passive.ARMAZEM_GRANDE, request.armazemGrande());
        return respond(skillService.setPassives(player, UUID.fromString(request.commandId()), worldId, values));
    }

    private static ResponseEntity<PlayerCommandResult> respond(PlayerCommandResult result) {
        HttpStatus status = result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }
}
