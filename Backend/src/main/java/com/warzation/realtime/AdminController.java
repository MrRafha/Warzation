package com.warzation.realtime;

import com.warzation.application.account.AuthService;
import com.warzation.application.player.UnauthenticatedException;
import com.warzation.application.player.Player;
import com.warzation.application.world.AdminService;
import com.warzation.application.world.EventWarService;
import com.warzation.application.world.MetricsService;
import com.warzation.application.world.ModerationService;
import com.warzation.application.world.WorldCommandResult;
import com.warzation.application.world.WorldService;
import com.warzation.application.world.WorldView;
import java.util.List;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rotas do admin, usadas pelo painel em {@code /admin} (Docs/06, seção 8).
 * Pedem o cabeçalho {@code X-Admin-Token} igual a {@code application.admin.token};
 * com o token vazio na configuração, ficam desligadas.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    /** Quem fica como autor dos comandos do admin. */
    static final Player ADMIN = new Player("admin", "Admin");

    private final EventWarService eventWars;
    private final WorldService worlds;
    private final AdminService admin;
    private final MetricsService metrics;
    private final ModerationService moderation;
    private final byte[] token;
    private final AuthService auth;

    /** Cargos pelo admin (pedido de 09/12/2026), fora do construtor antigo. */
    @org.springframework.beans.factory.annotation.Autowired
    private com.warzation.application.world.AdminOffices offices;

    public AdminController(EventWarService eventWars, WorldService worlds, AdminService admin,
            MetricsService metrics, ModerationService moderation, AuthService auth,
            @Value("${application.admin.token:}") String token) {
        this.auth = auth;
        this.moderation = moderation;
        this.metrics = metrics;
        this.eventWars = eventWars;
        this.worlds = worlds;
        this.admin = admin;
        this.token = token == null ? new byte[0] : token.strip().getBytes(StandardCharsets.UTF_8);
    }

    public record CreateWorldRequest(
            @NotBlank @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                    message = "deve ser um UUID") String commandId,
            @NotBlank String scenarioId,
            @Size(max = WorldService.MAX_NAME_LENGTH) String name) {
    }

    /** Todos os mundos, inclusive os encerrados. O painel também usa esta rota para conferir o token. */
    @GetMapping("/worlds")
    public List<WorldView> listWorlds(@RequestHeader(name = "X-Admin-Token", required = false) String given) {
        requireAdmin(given);
        return worlds.list(null);
    }

    /** Jogadores do mundo, ativos e os que saíram. */
    @GetMapping("/worlds/{worldId}/players")
    public List<AdminService.PlayerRow> listPlayers(
            @RequestHeader(name = "X-Admin-Token", required = false) String given, @PathVariable String worldId) {
        requireAdmin(given);
        return admin.players(worldId);
    }

    /** Encerra o mundo: para a virada do dia e tira os jogadores ativos dele. */
    @PostMapping("/worlds/{worldId}/finish")
    public WorldView finishWorld(@RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String worldId) {
        requireAdmin(given);
        return admin.finish(worldId);
    }

    /** Métricas de linha de base do portão da A5, calculadas agora. */
    @GetMapping("/worlds/{worldId}/metrics")
    public MetricsService.Metrics currentMetrics(
            @RequestHeader(name = "X-Admin-Token", required = false) String given, @PathVariable String worldId) {
        requireAdmin(given);
        return metrics.current(worldId);
    }

    /** Fotos diárias guardadas, da mais antiga para a mais nova. */
    @GetMapping("/worlds/{worldId}/metrics/history")
    public List<MetricsService.Snapshot> metricsHistory(
            @RequestHeader(name = "X-Admin-Token", required = false) String given, @PathVariable String worldId) {
        requireAdmin(given);
        return metrics.history(worldId);
    }

    /** Guarda a foto de hoje agora (substitui a do mesmo dia). */
    @PostMapping("/worlds/{worldId}/metrics/snapshot")
    public MetricsService.Snapshot saveMetrics(
            @RequestHeader(name = "X-Admin-Token", required = false) String given, @PathVariable String worldId) {
        requireAdmin(given);
        return metrics.save(worldId);
    }

    /** Expulsa o jogador do mundo; ele pode voltar. Devolve a lista de jogadores. */
    @PostMapping("/worlds/{worldId}/players/{accountId}/kick")
    public List<AdminService.PlayerRow> kick(@RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String worldId, @PathVariable String accountId) {
        requireAdmin(given);
        moderation.kick(worldId, accountId);
        return admin.players(worldId);
    }

    public record BanRequest(@Size(max = 200) String reason) {
    }

    /** Bane a conta: sai do mundo e não entra mais em nenhum até ser liberada. */
    @PostMapping("/accounts/{accountId}/ban")
    public ModerationService.Ban ban(@RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String accountId, @Valid @RequestBody(required = false) BanRequest request) {
        requireAdmin(given);
        return moderation.ban(accountId, request == null ? null : request.reason());
    }

    /** Libera a conta banida. Devolve os banidos que sobram. */
    @PostMapping("/accounts/{accountId}/unban")
    public List<ModerationService.Ban> unban(@RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String accountId) {
        requireAdmin(given);
        moderation.unban(accountId);
        return moderation.bans();
    }

    /** Contas do jogo, com e-mail e se já têm senha. */
    @GetMapping("/accounts")
    public List<AuthService.AccountSummary> accounts(
            @RequestHeader(name = "X-Admin-Token", required = false) String given) {
        requireAdmin(given);
        return auth.listAccounts();
    }

    /** Pedidos de "Esqueci minha senha" ainda não atendidos, os mais antigos primeiro. */
    @GetMapping("/password-requests")
    public List<AuthService.ResetRequestView> passwordRequests(
            @RequestHeader(name = "X-Admin-Token", required = false) String given) {
        requireAdmin(given);
        return auth.openResetRequests();
    }

    public record CredentialsRequest(@Size(max = AuthService.MAX_EMAIL) String email) {
    }

    /**
     * Gera uma senha provisória (e liga o e-mail, se vier). Atende os pedidos
     * de senha da conta e derruba as sessões abertas.
     */
    @PostMapping("/accounts/{accountId}/credentials")
    public AuthService.Credentials credentials(
            @RequestHeader(name = "X-Admin-Token", required = false) String given, @PathVariable String accountId,
            @Valid @RequestBody(required = false) CredentialsRequest request) {
        requireAdmin(given);
        return auth.setCredentials(accountId, request == null ? null : request.email());
    }

    @GetMapping("/bans")
    public List<ModerationService.Ban> bans(@RequestHeader(name = "X-Admin-Token", required = false) String given) {
        requireAdmin(given);
        return moderation.bans();
    }

    /** Mensagens recentes do chat de todos os países do mundo; as denunciadas primeiro. */
    @GetMapping("/worlds/{worldId}/chat")
    public List<ModerationService.ChatLine> chat(@RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String worldId) {
        requireAdmin(given);
        return moderation.chat(worldId);
    }

    @PostMapping("/worlds/{worldId}/chat/{messageId}/remove")
    public List<ModerationService.ChatLine> removeChat(
            @RequestHeader(name = "X-Admin-Token", required = false) String given, @PathVariable String worldId,
            @PathVariable String messageId) {
        requireAdmin(given);
        moderation.removeChat(worldId, messageId);
        return moderation.chat(worldId);
    }

    @GetMapping("/worlds/{worldId}/articles")
    public List<ModerationService.ArticleLine> articles(
            @RequestHeader(name = "X-Admin-Token", required = false) String given, @PathVariable String worldId) {
        requireAdmin(given);
        return moderation.articles(worldId);
    }

    @PostMapping("/worlds/{worldId}/articles/{articleId}/delete")
    public List<ModerationService.ArticleLine> deleteArticle(
            @RequestHeader(name = "X-Admin-Token", required = false) String given, @PathVariable String worldId,
            @PathVariable String articleId) {
        requireAdmin(given);
        moderation.deleteArticle(worldId, articleId);
        return moderation.articles(worldId);
    }

    public record MoneyRequest(long amount, @Size(max = 200) String reason) {
    }

    /** Dá (positivo) ou tira (negativo) dinheiro do jogador, com motivo. */
    @PostMapping("/worlds/{worldId}/players/{accountId}/money")
    public AdminService.PlayerRow adjustMoney(@RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String worldId, @PathVariable String accountId, @Valid @RequestBody MoneyRequest request) {
        requireAdmin(given);
        return admin.adjustMoney(worldId, accountId, request.amount(), request.reason());
    }

    public record DiamondsRequest(int amount, @Size(max = 200) String reason) {
    }

    /** Dá (positivo) ou tira (negativo) diamantes do jogador, com motivo. */
    @PostMapping("/worlds/{worldId}/players/{accountId}/diamonds")
    public AdminService.PlayerRow adjustDiamonds(
            @RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String worldId, @PathVariable String accountId, @Valid @RequestBody DiamondsRequest request) {
        requireAdmin(given);
        return admin.adjustDiamonds(worldId, accountId, request.amount(), request.reason());
    }

    /** País do jogador, quem é o chefe de Estado e os governadores, para nomear. */
    @GetMapping("/worlds/{worldId}/players/{accountId}/offices")
    public com.warzation.application.world.AdminOffices.OfficeOptions offices(
            @RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String worldId, @PathVariable String accountId) {
        requireAdmin(given);
        return offices.options(worldId, accountId);
    }

    /** Põe o jogador como chefe de Estado do país dele, no lugar de quem estiver. */
    @PostMapping("/worlds/{worldId}/players/{accountId}/head")
    public com.warzation.application.world.AdminOffices.OfficeOptions setHead(
            @RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String worldId, @PathVariable String accountId) {
        requireAdmin(given);
        return offices.setHead(worldId, accountId);
    }

    public record GovernorRequest(@jakarta.validation.constraints.NotBlank String provinceId) {
    }

    /** Põe o jogador como governador de uma província do país dele. */
    @PostMapping("/worlds/{worldId}/players/{accountId}/governor")
    public com.warzation.application.world.AdminOffices.OfficeOptions setGovernor(
            @RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String worldId, @PathVariable String accountId,
            @Valid @RequestBody GovernorRequest request) {
        requireAdmin(given);
        return offices.setGovernor(worldId, accountId, request.provinceId());
    }

    public record NoticeRequest(@Size(max = 500) String text) {
    }

    /** Aviso para todos os jogadores do mundo; texto vazio tira o aviso. */
    @PostMapping("/worlds/{worldId}/notice")
    public WorldView notice(@RequestHeader(name = "X-Admin-Token", required = false) String given,
            @PathVariable String worldId, @Valid @RequestBody NoticeRequest request) {
        requireAdmin(given);
        return admin.notice(worldId, request.text());
    }

    /** Abre um mundo (Docs/06, E1): os jogadores entram nele pela entrada automática. */
    @PostMapping("/worlds")
    public ResponseEntity<WorldCommandResult> createWorld(
            @RequestHeader(name = "X-Admin-Token", required = false) String given,
            @Valid @RequestBody CreateWorldRequest request) {
        requireAdmin(given);
        WorldCommandResult result = worlds.create(ADMIN, UUID.fromString(request.commandId()), request.scenarioId(),
                request.name());
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }

    /** Horas e multiplicador nulos usam o padrão das regras; prêmio nulo é zero. */
    public record EventWarRequest(String name, String attackLabel, String defenseLabel, Integer hours,
            Integer xpMultiplier, Long prizeMoney) {
    }

    /** Abre uma guerra de evento no mundo (Docs/01, seção 9.4). */
    @PostMapping("/worlds/{worldId}/event-wars")
    public ResponseEntity<EventWarService.Opened> openEventWar(
            @RequestHeader(name = "X-Admin-Token", required = false) String given, @PathVariable String worldId,
            @Valid @RequestBody EventWarRequest request) {
        requireAdmin(given);
        return ResponseEntity.status(HttpStatus.CREATED).body(eventWars.open(worldId, request.name(),
                request.attackLabel(), request.defenseLabel(), request.hours(), request.xpMultiplier(),
                request.prizeMoney()));
    }

    private void requireAdmin(String given) {
        if (token.length == 0 || given == null
                || !MessageDigest.isEqual(token, given.strip().getBytes(StandardCharsets.UTF_8))) {
            throw new UnauthenticatedException("Token de admin inválido");
        }
    }
}
