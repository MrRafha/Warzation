package com.warzation.realtime;

import com.warzation.application.world.IdentityService;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Foto do jogador, aberta como imagem comum (a tag img não manda o token).
 * Sem foto, 404 guardado em cache por pouco tempo: a tela mostra as iniciais.
 */
@RestController
public class PhotoController {

    private final IdentityService identity;

    public PhotoController(IdentityService identity) {
        this.identity = identity;
    }

    @GetMapping("/api/v1/photos/{accountId}")
    public ResponseEntity<byte[]> photo(@PathVariable String accountId) {
        return identity.photoOf(accountId)
                .map(photo -> ResponseEntity.ok()
                        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                        .eTag(Long.toString(photo.updatedAt().toEpochSecond()))
                        .contentType(MediaType.parseMediaType(photo.contentType()))
                        .body(photo.data()))
                .orElseGet(() -> ResponseEntity.notFound()
                        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                        .build());
    }
}
