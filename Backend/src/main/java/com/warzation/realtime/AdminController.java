package com.warzation.realtime;

import com.warzation.application.player.UnauthenticatedException;
import com.warzation.application.world.EventWarService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rotas do admin, provisórias até existir o painel (Docs/02, seção 4.20).
 * Pedem o cabeçalho {@code X-Admin-Token} igual a {@code application.admin.token};
 * com o token vazio na configuração, ficam desligadas.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final EventWarService eventWars;
    private final byte[] token;

    public AdminController(EventWarService eventWars, @Value("${application.admin.token:}") String token) {
        this.eventWars = eventWars;
        this.token = token == null ? new byte[0] : token.strip().getBytes(StandardCharsets.UTF_8);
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
