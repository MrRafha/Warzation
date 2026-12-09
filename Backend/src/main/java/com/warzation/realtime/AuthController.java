package com.warzation.realtime;

import com.warzation.application.account.AuthService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Entrada por e-mail e senha. As respostas trazem o token de sessão usado em {@code Authorization: Bearer}. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final String BEARER = "Bearer ";

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    public record RegisterRequest(String name, String email, String password, Boolean acceptTerms) {
    }

    public record LoginRequest(String email, String password) {
    }

    public record ForgotRequest(String email) {
    }

    @PostMapping("/register")
    public ResponseEntity<AuthService.Session> register(@RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(auth.register(request.name(), request.email(), request.password(),
                        Boolean.TRUE.equals(request.acceptTerms())));
    }

    @PostMapping("/login")
    public AuthService.Session login(@RequestBody LoginRequest request) {
        return auth.login(request.email(), request.password());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String header) {
        if (header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            auth.logout(header.substring(BEARER.length()));
        }
        return ResponseEntity.noContent().build();
    }

    /** Responde 204 sempre, para não revelar quais e-mails têm conta. */
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@RequestBody ForgotRequest request) {
        auth.requestPasswordReset(request.email());
        return ResponseEntity.noContent().build();
    }
}
