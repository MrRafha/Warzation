package com.warzation.application.account;

import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.PlayerDirectory;
import com.warzation.application.player.UnauthenticatedException;
import com.warzation.domain.account.AccountSession;
import com.warzation.domain.account.AccountSessionRepository;
import com.warzation.domain.account.PasswordResetRequest;
import com.warzation.domain.account.PasswordResetRequestRepository;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Contas com e-mail e senha. O login devolve um token aleatório de sessão; o
 * banco guarda só o hash dele ({@link PlayerDirectory}). Sem serviço de e-mail:
 * "Esqueci minha senha" vira um pedido que o admin atende no painel.
 */
@Service
public class AuthService {

    /** Versão dos Termos e regras (a data em Frontend/src/features/legal/TermsPage.tsx). */
    public static final String TERMS_VERSION = "2026-12-09";

    public static final int MIN_PASSWORD = 8;
    /** BCrypt só considera os primeiros 72 bytes. */
    public static final int MAX_PASSWORD_BYTES = 72;
    public static final int MIN_NAME = 3;
    public static final int MAX_NAME = 50;
    public static final int MAX_EMAIL = 254;

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final String TEMP_ALPHABET = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int TEMP_LENGTH = 12;

    public record Session(String token) {
    }

    /** Senha provisória gerada pelo admin; só aparece nesta resposta. */
    public record Credentials(String accountId, String name, String email, String password) {
    }

    public record AccountSummary(String id, String name, String email, boolean hasPassword, boolean banned,
            OffsetDateTime createdAt) {
    }

    public record ResetRequestView(String id, String accountId, String name, String email, OffsetDateTime requestedAt) {
    }

    private final AccountRepository accounts;
    private final AccountSessionRepository sessions;
    private final PasswordResetRequestRepository resets;
    private final LoginThrottle throttle;
    private final Clock clock;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();
    /** Comparado quando o e-mail não existe, para a resposta levar o mesmo tempo. */
    private final String dummyHash = encoder.encode("senha-que-ninguem-usa");

    public AuthService(AccountRepository accounts, AccountSessionRepository sessions,
            PasswordResetRequestRepository resets, LoginThrottle throttle, Clock clock) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.resets = resets;
        this.throttle = throttle;
        this.clock = clock;
    }

    @Transactional
    public Session register(String rawName, String rawEmail, String password, boolean acceptTerms) {
        String name = rawName == null ? "" : rawName.strip().replaceAll("\\s+", " ");
        String email = normalizeEmail(rawEmail);
        if (name.length() < MIN_NAME || name.length() > MAX_NAME) {
            throw invalid("name", "O nome precisa ter de " + MIN_NAME + " a " + MAX_NAME + " caracteres.");
        }
        requireEmail(email);
        requirePassword(password);
        if (!acceptTerms) {
            throw invalid("acceptTerms", "Para criar a conta, aceite os Termos e regras.");
        }
        if (accounts.existsByEmail(email)) {
            throw new AccountConflictException("EMAIL_TAKEN", "Já existe uma conta com esse e-mail.");
        }
        if (accounts.existsByNameIgnoreCase(name)) {
            throw new AccountConflictException("NAME_TAKEN", "Já existe uma conta com esse nome.");
        }
        Account account = new Account(UUID.randomUUID().toString(), name, now());
        account.setCredentials(email, encoder.encode(password));
        account.acceptTerms(TERMS_VERSION, now());
        accounts.saveAndFlush(account);
        return openSession(account.getId());
    }

    @Transactional
    public Session login(String rawEmail, String password) {
        String email = normalizeEmail(rawEmail);
        throttle.check(email);
        Account account = email.isEmpty() ? null : accounts.findByEmail(email).orElse(null);
        String hash = account == null || account.getPasswordHash() == null ? dummyHash : account.getPasswordHash();
        boolean matches = password != null && !password.isEmpty() && encoder.matches(password, hash);
        if (account == null || account.getPasswordHash() == null || !matches) {
            throttle.failed(email);
            throw new UnauthenticatedException("E-mail ou senha incorretos.");
        }
        throttle.succeeded(email);
        sessions.deleteExpired(now());
        return openSession(account.getId());
    }

    @Transactional
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            sessions.deleteById(PlayerDirectory.hash(token.strip()));
        }
    }

    /** Sempre "deu certo" para quem pede, para não revelar quais e-mails têm conta. */
    @Transactional
    public void requestPasswordReset(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        if (email.isEmpty()) {
            return;
        }
        accounts.findByEmail(email).ifPresent(account -> {
            if (resets.findByAccountIdAndHandledAtIsNull(account.getId()).isEmpty()) {
                resets.save(new PasswordResetRequest(UUID.randomUUID().toString(), account.getId(), email, now()));
            }
        });
    }

    /** Admin: as contas mais novas primeiro, para achar o id de quem pediu ajuda. */
    @Transactional(readOnly = true)
    public List<AccountSummary> listAccounts() {
        return accounts.findAll(org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Direction.DESC, "createdAt")).stream()
                .map(account -> new AccountSummary(account.getId(), account.getName(), account.getEmail(),
                        account.getPasswordHash() != null, account.isBanned(), account.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ResetRequestView> openResetRequests() {
        return resets.findByHandledAtIsNullOrderByRequestedAtAsc().stream()
                .map(request -> new ResetRequestView(request.getId(), request.getAccountId(),
                        accounts.findById(request.getAccountId()).map(Account::getName).orElse(request.getAccountId()),
                        request.getEmail(), request.getRequestedAt()))
                .toList();
    }

    /**
     * Admin: gera uma senha provisória para a conta e, se vier e-mail, liga ou
     * troca o e-mail dela (contas antigas dos jogadores de teste). Derruba as
     * sessões abertas e fecha os pedidos de senha da conta.
     */
    @Transactional
    public Credentials setCredentials(String accountId, String rawEmail) {
        Account account = accounts.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada"));
        String email = rawEmail == null || rawEmail.isBlank() ? account.getEmail() : normalizeEmail(rawEmail);
        if (email == null) {
            throw invalid("email", "Esta conta ainda não tem e-mail: informe um.");
        }
        requireEmail(email);
        accounts.findByEmail(email).filter(other -> !other.getId().equals(accountId)).ifPresent(other -> {
            throw new AccountConflictException("EMAIL_TAKEN", "Esse e-mail já é de outra conta.");
        });
        String password = temporaryPassword();
        account.setCredentials(email, encoder.encode(password));
        sessions.deleteByAccountId(accountId);
        OffsetDateTime now = now();
        resets.findByAccountIdAndHandledAtIsNull(accountId).forEach(request -> request.handle(now));
        return new Credentials(account.getId(), account.getName(), email, password);
    }

    private Session openSession(String accountId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.save(new AccountSession(PlayerDirectory.hash(token), accountId, now(), PlayerDirectory.SESSION_LIFETIME));
        return new Session(token);
    }

    private String temporaryPassword() {
        StringBuilder password = new StringBuilder(TEMP_LENGTH);
        for (int i = 0; i < TEMP_LENGTH; i++) {
            password.append(TEMP_ALPHABET.charAt(random.nextInt(TEMP_ALPHABET.length())));
        }
        return password.toString();
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    private static void requireEmail(String email) {
        if (email.length() > MAX_EMAIL || !EMAIL.matcher(email).matches()) {
            throw invalid("email", "Informe um e-mail válido.");
        }
    }

    private static void requirePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw invalid("password", "A senha precisa ter ao menos " + MIN_PASSWORD + " caracteres.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw invalid("password", "A senha pode ter no máximo " + MAX_PASSWORD_BYTES + " caracteres.");
        }
    }

    private static InvalidCommandException invalid(String field, String message) {
        return new InvalidCommandException(message, Map.of(field, message));
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }
}
