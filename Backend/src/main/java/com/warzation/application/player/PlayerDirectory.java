package com.warzation.application.player;

import com.warzation.domain.account.AccountSession;
import com.warzation.domain.account.AccountSessionRepository;
import com.warzation.domain.world.AccountRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Resolve o token de sessão (do login por e-mail e senha) no jogador. O banco
 * guarda só o hash SHA-256 do token, que nunca vai para o log.
 */
@Component
public class PlayerDirectory {

    /** A sessão vale 30 dias desde o último uso. */
    public static final Duration SESSION_LIFETIME = Duration.ofDays(30);
    private static final Duration TOUCH_EVERY = Duration.ofHours(1);

    private final AccountSessionRepository sessions;
    private final AccountRepository accounts;
    private final Clock clock;

    public PlayerDirectory(AccountSessionRepository sessions, AccountRepository accounts, Clock clock) {
        this.sessions = sessions;
        this.accounts = accounts;
        this.clock = clock;
    }

    /** Jogador pelo id da conta, para exibir nomes; nunca serve para autenticar. */
    public Optional<Player> findById(String id) {
        return id == null ? Optional.empty() : accounts.findById(id).map(account -> new Player(account.getId(), account.getName()));
    }

    public Optional<Player> authenticate(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Optional<AccountSession> found = sessions.findById(hash(token.strip()));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        AccountSession session = found.get();
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (session.isExpired(now)) {
            sessions.delete(session);
            return Optional.empty();
        }
        if (session.touch(now, SESSION_LIFETIME, TOUCH_EVERY)) {
            // Salva pelo repositório: este componente é criado cedo pelo resolver do MVC e fica sem proxy de transação.
            sessions.save(session);
        }
        return accounts.findById(session.getAccountId()).map(account -> new Player(account.getId(), account.getName()));
    }

    public Player require(String token) {
        return authenticate(token).orElseThrow(() -> new UnauthenticatedException(
                token == null || token.isBlank() ? "Entre com seu e-mail e senha" : "Sessão expirada. Entre de novo."));
    }

    public static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
