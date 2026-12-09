package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.account.AuthService;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountPhoto;
import com.warzation.domain.world.AccountPhotoRepository;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nome e foto do jogador (pedido de 09/12/2026). O nome é da conta: trocar
 * custa diamantes do mundo ativo, de graça na tela de boas-vindas (antes da
 * classe). A foto também é da conta e troca no máximo a cada tantas horas.
 */
@Service
public class IdentityService {

    public record PlayerResult(UUID commandId, WorldCommandResult.Status status, PlayerView player) {
    }

    /** Imagem servida em GET /api/v1/photos/{accountId}. */
    public record Photo(String contentType, byte[] data, OffsetDateTime updatedAt) {
    }

    /** Hora de Brasília, como o resto das telas do servidor de teste. */
    private static final java.time.format.DateTimeFormatter WHEN =
            java.time.format.DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm");

    private static final Pattern DATA_URL = Pattern.compile("^data:(image/(?:png|jpeg|webp));base64,([A-Za-z0-9+/=\\s]+)$");

    private final AccountRepository accounts;
    private final AccountPhotoRepository photos;
    private final WorldPlayerRepository players;
    private final WorldCommandRepository commands;
    private final PlayerService playerService;
    private final GameRules rules;
    private final Clock clock;

    public IdentityService(AccountRepository accounts, AccountPhotoRepository photos, WorldPlayerRepository players,
            WorldCommandRepository commands, PlayerService playerService, GameRules rules, Clock clock) {
        this.accounts = accounts;
        this.photos = photos;
        this.players = players;
        this.commands = commands;
        this.playerService = playerService;
        this.rules = rules;
        this.clock = clock;
    }

    @Transactional
    public PlayerResult rename(Player player, UUID commandId, String worldId, String rawName) {
        String name = rawName == null ? "" : rawName.strip().replaceAll("\\s+", " ");
        Optional<PlayerResult> duplicate = duplicate(player, commandId, WorldCommand.RENAME, worldId, name);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        if (name.length() < AuthService.MIN_NAME || name.length() > AuthService.MAX_NAME) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("name", "de " + AuthService.MIN_NAME + " a " + AuthService.MAX_NAME + " caracteres"));
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        Account account = accounts.findByIdForUpdate(player.id()).orElseThrow(PlayerService::notInWorld);
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (name.equals(account.getName())) {
            throw new InvalidCommandException("Comando inválido", Map.of("name", "é o nome que você já usa"));
        }
        if (!name.equalsIgnoreCase(account.getName()) && accounts.existsByNameIgnoreCase(name)) {
            throw new WorldRuleException(WorldRuleException.Reason.NAME_TAKEN, "Já existe um jogador com esse nome");
        }
        // Na tela de boas-vindas (antes de escolher a classe) o nome sai de graça.
        int cost = me.getPlayerClass() == null ? 0 : rules.profile().renameDiamonds();
        if (me.getDiamonds() < cost) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_DIAMONDS,
                    "Trocar o nome custa " + cost + " diamantes e você tem " + me.getDiamonds());
        }
        if (cost > 0) {
            me.spendDiamonds(cost);
        }
        account.rename(name);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.RENAME, worldId, name, now));
        return new PlayerResult(commandId, WorldCommandResult.Status.APPLIED,
                playerService.view(world, new Player(player.id(), name), me, now));
    }

    @Transactional
    public PlayerResult photo(Player player, UUID commandId, String worldId, String image) {
        String argument = Integer.toHexString(image == null ? 0 : image.hashCode());
        Optional<PlayerResult> duplicate = duplicate(player, commandId, WorldCommand.PHOTO, worldId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        GameRulesFile.Profile rule = rules.profile();
        Matcher matcher = image == null ? null : DATA_URL.matcher(image);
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
        if (data.length == 0 || data.length > rule.photoMaxBytes()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("image", "até " + rule.photoMaxBytes() / 1000 + " KB depois de reduzida"));
        }
        if (!looksLike(type, data)) {
            throw new InvalidCommandException("Comando inválido", Map.of("image", "o arquivo não é a imagem que diz ser"));
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        AccountPhoto photo = photos.findById(player.id()).orElseGet(() -> new AccountPhoto(player.id()));
        if (photo.getUpdatedAt() != null) {
            OffsetDateTime next = photo.getUpdatedAt().plus(Duration.ofHours(rule.photoEveryHours()));
            if (now.isBefore(next)) {
                throw new WorldRuleException(WorldRuleException.Reason.PHOTO_COOLDOWN,
                        "A foto só troca a cada " + rule.photoEveryHours() + " horas. A próxima troca libera em "
                                + WHEN.format(next.withOffsetSameInstant(java.time.ZoneOffset.ofHours(-3))) + ".");
            }
        }
        photo.replace(type, data, now);
        photos.save(photo);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.PHOTO, worldId, argument, now));
        return new PlayerResult(commandId, WorldCommandResult.Status.APPLIED, playerService.view(world, player, me, now));
    }

    @Transactional(readOnly = true)
    public Optional<Photo> photoOf(String accountId) {
        return photos.findById(accountId).map(p -> new Photo(p.getContentType(), p.getData(), p.getUpdatedAt()));
    }

    /** Confere os primeiros bytes: PNG, JPEG ou WEBP de verdade. */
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

    private WorldPlayer lockActive(Player player, String worldId) {
        return players.findByIdForUpdate(worldId, player.id())
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    private Optional<PlayerResult> duplicate(Player player, UUID commandId, String type, String worldId,
            String argument) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        World world = playerService.require(worldId);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
        return Optional.of(new PlayerResult(commandId, WorldCommandResult.Status.DUPLICATE,
                playerService.view(world, player, me, OffsetDateTime.now(clock))));
    }
}
