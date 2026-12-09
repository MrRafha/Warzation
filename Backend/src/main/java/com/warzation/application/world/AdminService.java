package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.application.player.PlayerDirectory;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldRepository;
import com.warzation.domain.world.WorldStatus;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultas e ações do painel do admin (Docs/06, seção 8, parte 1): jogadores
 * de um mundo e encerramento de mundo.
 */
@Service
public class AdminService {

    private final WorldRepository worlds;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final PlayerDirectory directory;
    private final WorldEventLog eventLog;
    private final WorldService worldService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public AdminService(WorldRepository worlds, WorldPlayerRepository players, AccountRepository accounts,
            PlayerDirectory directory, WorldEventLog eventLog, WorldService worldService,
            ApplicationEventPublisher events, Clock clock) {
        this.worlds = worlds;
        this.players = players;
        this.accounts = accounts;
        this.directory = directory;
        this.eventLog = eventLog;
        this.worldService = worldService;
        this.events = events;
        this.clock = clock;
    }

    /** Linha da lista de jogadores do painel; {@code leftAt} preenchido = saiu do mundo. */
    public record PlayerRow(String accountId, String name, String countryId, String provinceId, int level,
            long money, int diamonds, OffsetDateTime joinedAt, OffsetDateTime lastSeenAt, OffsetDateTime leftAt,
            boolean banned) {
    }

    /** Todos os jogadores que já entraram no mundo: os ativos primeiro, depois os que saíram. */
    @Transactional(readOnly = true)
    public List<PlayerRow> players(String worldId) {
        require(worldId);
        List<WorldPlayer> found = players.findByWorldId(worldId);
        java.util.Set<String> banned = new java.util.HashSet<>();
        accounts.findAllById(found.stream().map(WorldPlayer::getAccountId).toList()).stream()
                .filter(Account::isBanned).forEach(account -> banned.add(account.getId()));
        return found.stream()
                .sorted(Comparator.comparing((WorldPlayer p) -> !p.isActive())
                        .thenComparing(WorldPlayer::getJoinedAt))
                .map(p -> new PlayerRow(p.getAccountId(), nameOf(p.getAccountId()), p.getCitizenshipCountryId(),
                        p.getLocationProvinceId(), p.getLevel(), p.getMoney(), p.getDiamonds(), p.getJoinedAt(),
                        p.getLastSeenAt(), p.getLeftAt(), banned.contains(p.getAccountId())))
                .toList();
    }

    /**
     * Encerra o mundo: a virada do dia para e os jogadores ativos saem, com o
     * personagem guardado. Ninguém entra mais nele. Encerrar de novo não muda nada.
     */
    @Transactional
    public WorldView finish(String worldId) {
        World world = worlds.findByIdForUpdate(worldId)
                .orElseThrow(() -> new ResourceNotFoundException("Mundo não encontrado: " + worldId));
        if (world.getStatus() == WorldStatus.FINISHED || world.getStatus() == WorldStatus.ARCHIVED) {
            return worldService.get(worldId);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<WorldPlayer> active = players.findActive(worldId);
        for (WorldPlayer player : active) {
            player.leave(now);
            accounts.findByIdForUpdate(player.getAccountId())
                    .filter(account -> worldId.equals(account.getActiveWorldId()))
                    .ifPresent(Account::leaveWorld);
        }
        world.changeStatus(WorldStatus.FINISHED);
        world.touch(now);
        eventLog.record(worldId, WorldEvent.WORLD_FINISHED, null, null, now, Map.of("players", active.size()));
        events.publishEvent(new WorldChanged(worldId));
        return worldService.get(worldId);
    }

    static final int MAX_NOTICE = 500;
    static final int MAX_REASON = 200;

    /**
     * Dá (positivo) ou tira (negativo) dinheiro do jogador, com motivo. Não
     * deixa o saldo negativo. Fica no log de eventos do mundo como {@code ADMIN_MONEY}.
     */
    @Transactional
    public PlayerRow adjustMoney(String worldId, String accountId, long amount, String reason) {
        String why = reason == null ? "" : reason.strip();
        if (amount == 0) {
            throw new com.warzation.application.InvalidCommandException("Comando inválido",
                    Map.of("amount", "diferente de zero"));
        }
        if (why.isEmpty() || why.length() > MAX_REASON) {
            throw new com.warzation.application.InvalidCommandException("Comando inválido",
                    Map.of("reason", "obrigatório, até " + MAX_REASON + " caracteres"));
        }
        require(worldId);
        WorldPlayer player = players.findByIdForUpdate(worldId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Jogador não encontrado neste mundo: " + accountId));
        if (amount > 0) {
            player.earn(amount, MoneyMove.ADMIN);
        } else if (-amount > player.getMoney()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_MONEY,
                    "O jogador só tem R$ " + player.getMoney());
        } else {
            player.pay(-amount, MoneyMove.ADMIN);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        eventLog.record(worldId, WorldEvent.ADMIN_MONEY, accountId, null, now,
                Map.of("amount", amount, "reason", why));
        events.publishEvent(new WorldChanged(worldId));
        return players(worldId).stream().filter(row -> row.accountId().equals(accountId)).findFirst()
                .orElseThrow();
    }

    /**
     * Dá (positivo) ou tira (negativo) diamantes do jogador, com motivo; nunca
     * deixa o saldo negativo. Fica no log de eventos como {@code ADMIN_DIAMONDS}.
     */
    @Transactional
    public PlayerRow adjustDiamonds(String worldId, String accountId, int amount, String reason) {
        String why = reason == null ? "" : reason.strip();
        if (amount == 0) {
            throw new com.warzation.application.InvalidCommandException("Comando inválido",
                    Map.of("amount", "diferente de zero"));
        }
        if (why.isEmpty() || why.length() > MAX_REASON) {
            throw new com.warzation.application.InvalidCommandException("Comando inválido",
                    Map.of("reason", "obrigatório, até " + MAX_REASON + " caracteres"));
        }
        require(worldId);
        WorldPlayer player = players.findByIdForUpdate(worldId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Jogador não encontrado neste mundo: " + accountId));
        if (amount > 0) {
            player.addDiamonds(amount);
        } else if (-amount > player.getDiamonds()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_DIAMONDS,
                    "O jogador só tem " + player.getDiamonds() + " diamantes");
        } else {
            player.spendDiamonds(-amount);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        eventLog.record(worldId, WorldEvent.ADMIN_DIAMONDS, accountId, null, now,
                Map.of("amount", amount, "reason", why));
        events.publishEvent(new WorldChanged(worldId));
        return players(worldId).stream().filter(row -> row.accountId().equals(accountId)).findFirst()
                .orElseThrow();
    }

    /** Põe (ou tira, com texto vazio) o aviso do admin para todos os jogadores do mundo. */
    @Transactional
    public WorldView notice(String worldId, String text) {
        String clean = text == null ? "" : text.strip();
        if (clean.length() > MAX_NOTICE) {
            throw new com.warzation.application.InvalidCommandException("Comando inválido",
                    Map.of("text", "no máximo " + MAX_NOTICE + " caracteres"));
        }
        World world = worlds.findByIdForUpdate(worldId)
                .orElseThrow(() -> new ResourceNotFoundException("Mundo não encontrado: " + worldId));
        OffsetDateTime now = OffsetDateTime.now(clock);
        world.notice(clean.isEmpty() ? null : clean, now);
        world.touch(now);
        if (!clean.isEmpty()) {
            eventLog.record(worldId, WorldEvent.ADMIN_NOTICE, null, null, now, Map.of("text", clean));
        }
        events.publishEvent(new WorldChanged(worldId));
        return worldService.get(worldId);
    }

    private void require(String worldId) {
        if (!worlds.existsById(worldId)) {
            throw new ResourceNotFoundException("Mundo não encontrado: " + worldId);
        }
    }

    private String nameOf(String accountId) {
        return directory.findById(accountId).map(Player::name)
                .or(() -> accounts.findById(accountId).map(Account::getName))
                .orElse(accountId);
    }
}
