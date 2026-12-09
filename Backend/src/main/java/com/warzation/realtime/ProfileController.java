package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.IdentityService;
import com.warzation.application.world.MessageService;
import com.warzation.application.world.ProfileService;
import com.warzation.application.world.WorldCommandResult;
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

/** Perfil de jogadores, busca, configurações, bloqueio e históricos (Docs/01, seção 13.3, Oyuncu Profili). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}")
public class ProfileController {

    private static final String UUID_PATTERN =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";

    private final ProfileService profiles;
    private final IdentityService identity;

    public ProfileController(ProfileService profiles, IdentityService identity) {
        this.profiles = profiles;
        this.identity = identity;
    }

    public record NameRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String name) {
    }

    public record PhotoRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotBlank String image) {
    }

    /** Troca o nome: diamantes das regras, de graça antes de escolher a classe. */
    @PostMapping("/me/name")
    public ResponseEntity<IdentityService.PlayerResult> rename(@CurrentPlayer Player player,
            @PathVariable String worldId, @Valid @RequestBody NameRequest request) {
        return respondPlayer(identity.rename(player, UUID.fromString(request.commandId()), worldId, request.name()));
    }

    /** Troca a foto (data URL já reduzida pelo navegador), no máximo uma vez no prazo das regras. */
    @PostMapping("/me/photo")
    public ResponseEntity<IdentityService.PlayerResult> photo(@CurrentPlayer Player player,
            @PathVariable String worldId, @Valid @RequestBody PhotoRequest request) {
        return respondPlayer(identity.photo(player, UUID.fromString(request.commandId()), worldId, request.image()));
    }

    private static ResponseEntity<IdentityService.PlayerResult> respondPlayer(IdentityService.PlayerResult result) {
        HttpStatus status = result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }

    public record SettingsRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            String bio,
            String telegram,
            @NotNull Boolean showPartyPrefix) {
    }

    public record BlockRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId,
            @NotNull Boolean blocked) {
    }

    public record CommandRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN, message = "deve ser um UUID") String commandId) {
    }

    /** Busca jogadores ativos pelo nome (até 20). */
    @GetMapping("/players")
    public List<ProfileService.Found> search(@CurrentPlayer Player player, @PathVariable String worldId,
            @RequestParam(name = "name", defaultValue = "") String name) {
        return profiles.search(worldId, name);
    }

    /** Perfil público; saldo e diamantes ficam de fora. */
    @GetMapping("/players/{accountId}")
    public ProfileService.Profile profile(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String accountId) {
        return profiles.profile(player.id(), worldId, accountId);
    }

    /** Um histórico do perfil: XP, PARTIDOS, DOACOES, GUERRAS, ARTIGOS ou FABRICAS. */
    @GetMapping("/players/{accountId}/history/{kind}")
    public ProfileService.History history(@CurrentPlayer Player player, @PathVariable String worldId,
            @PathVariable String accountId, @PathVariable ProfileService.HistoryKind kind) {
        return profiles.history(worldId, accountId, kind);
    }

    /** Bloqueia ou desbloqueia as mensagens privadas deste jogador. */
    @PostMapping("/players/{accountId}/block")
    public ResponseEntity<ProfileService.ProfileResult> block(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String accountId, @Valid @RequestBody BlockRequest request) {
        return respond(profiles.block(player, UUID.fromString(request.commandId()), worldId, accountId,
                request.blocked()));
    }

    /** Botão Telegram de quem não cadastrou o nome: mensagem automática pedindo o nome. */
    @PostMapping("/players/{accountId}/telegram")
    public ResponseEntity<MessageService.InboxResult> askTelegram(@CurrentPlayer Player player,
            @PathVariable String worldId, @PathVariable String accountId, @Valid @RequestBody CommandRequest request) {
        MessageService.InboxResult result = profiles.askTelegram(player, UUID.fromString(request.commandId()),
                worldId, accountId);
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }

    /** Biografia, Telegram e sigla do partido antes do nome (Configurações). */
    @PostMapping("/me/profile-settings")
    public ResponseEntity<ProfileService.ProfileResult> settings(@CurrentPlayer Player player,
            @PathVariable String worldId, @Valid @RequestBody SettingsRequest request) {
        return respond(profiles.saveSettings(player, UUID.fromString(request.commandId()), worldId, request.bio(),
                request.telegram(), request.showPartyPrefix()));
    }

    private static ResponseEntity<ProfileService.ProfileResult> respond(ProfileService.ProfileResult result) {
        HttpStatus status = result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result);
    }
}
