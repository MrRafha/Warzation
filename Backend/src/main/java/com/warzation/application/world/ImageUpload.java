package com.warzation.application.world;

import com.warzation.application.InvalidCommandException;
import java.util.Base64;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Imagem enviada como data URL (foto do jogador, ícone da fábrica): só PNG,
 * JPG ou WEBP de verdade, conferidos pelos primeiros bytes, até um tamanho.
 */
final class ImageUpload {

    record Image(String contentType, byte[] data) {
    }

    private static final Pattern DATA_URL =
            Pattern.compile("^data:(image/(?:png|jpeg|webp));base64,([A-Za-z0-9+/=\\s]+)$");

    private ImageUpload() {
    }

    static Image parse(String dataUrl, int maxBytes) {
        Matcher matcher = dataUrl == null ? null : DATA_URL.matcher(dataUrl);
        if (matcher == null || !matcher.matches()) {
            throw new InvalidCommandException("Comando inválido", Map.of("image", "imagem PNG, JPG ou WEBP"));
        }
        byte[] data;
        try {
            data = Base64.getMimeDecoder().decode(matcher.group(2));
        } catch (IllegalArgumentException exception) {
            throw new InvalidCommandException("Comando inválido", Map.of("image", "imagem corrompida"));
        }
        String type = matcher.group(1);
        if (data.length == 0 || data.length > maxBytes) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("image", "até " + maxBytes / 1000 + " KB depois de reduzida"));
        }
        if (!looksLike(type, data)) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("image", "o arquivo não é a imagem que diz ser"));
        }
        return new Image(type, data);
    }

    /** Hash curto da data URL, para o commandId idempotente. */
    static String argument(String dataUrl) {
        return Integer.toHexString(dataUrl == null ? 0 : dataUrl.hashCode());
    }

    private static boolean looksLike(String type, byte[] data) {
        return switch (type) {
            case "image/png" -> data.length > 8 && (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N'
                    && data[3] == 'G';
            case "image/jpeg" -> data.length > 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8;
            case "image/webp" -> data.length > 12 && data[0] == 'R' && data[1] == 'I' && data[2] == 'F'
                    && data[3] == 'F' && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P';
            default -> false;
        };
    }
}
