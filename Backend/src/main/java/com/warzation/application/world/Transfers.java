package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.MoneyTransfer;
import com.warzation.domain.world.MoneyTransferRepository;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transferência de dinheiro entre jogadores (Docs/01, seção 5.5, página
 * Bağış & Para Transferi): a partir do nível das regras (o original pede 20;
 * o Warzation usa 5 desde 09/12/2026, para o jogador novo juntar dinheiro), de 100 a 1.000.000.000 por vez, na
 * hora e sem volta; só dinheiro; não para si mesmo.
 */
@Service
public class Transfers {

    public record Line(String id, String fromId, String fromName, String toId, String toName, long amount,
            OffsetDateTime at, boolean sent) {
    }

    public record TransfersView(long money, int minLevel, int min, long max, int hours,
            /** Por que o jogador não pode enviar; nulo se pode. */
            String problem, List<Line> history) {
    }

    public record TransferResult(WorldCommandResult.Status status, TransfersView transfers) {
    }

    private final MoneyTransferRepository transfers;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final GameRules rules;
    private final Clock clock;

    public Transfers(MoneyTransferRepository transfers, WorldPlayerRepository players, AccountRepository accounts,
            WorldCommandRepository commands, WorldEventLog eventLog, PlayerService playerService, GameRules rules,
            Clock clock) {
        this.transfers = transfers;
        this.players = players;
        this.accounts = accounts;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.rules = rules;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TransfersView view(Player player, String worldId) {
        playerService.require(worldId);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        return view(me, OffsetDateTime.now(clock));
    }

    @Transactional
    public TransferResult send(Player player, UUID commandId, String worldId, String toAccountId, long amount) {
        GameRulesFile.Economy economy = rules.economy();
        if (amount < economy.transferMin() || amount > economy.transferMax()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("amount", "de " + economy.transferMin() + " a " + economy.transferMax()));
        }
        String argument = toAccountId + ":" + amount;
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.MONEY_SEND, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow(
                    PlayerService::notInWorld);
            return new TransferResult(WorldCommandResult.Status.DUPLICATE, view(me, OffsetDateTime.now(clock)));
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (toAccountId.equals(player.id())) {
            throw refused("Não dá para enviar dinheiro a si mesmo");
        }
        // Os dois travados sempre na mesma ordem.
        WorldPlayer me;
        WorldPlayer to;
        if (player.id().compareTo(toAccountId) < 0) {
            me = lockMe(worldId, player.id(), now);
            to = lockTo(worldId, toAccountId, now);
        } else {
            to = lockTo(worldId, toAccountId, now);
            me = lockMe(worldId, player.id(), now);
        }
        String problem = problem(me);
        if (problem != null) {
            throw refused(problem);
        }
        if (me.getMoney() < amount) {
            throw refused("Você tem só R$ " + me.getMoney());
        }
        me.pay(amount, MoneyMove.TRANSFERENCIA);
        to.earn(amount, MoneyMove.TRANSFERENCIA);
        transfers.save(new MoneyTransfer(UUID.randomUUID().toString(), worldId, player.id(), toAccountId, amount,
                now));
        eventLog.record(worldId, WorldEvent.MONEY_SENT, player.id(), commandId, now,
                Map.of("toAccountId", toAccountId, "amount", amount));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.MONEY_SEND, worldId, argument, now));
        transfers.flush();
        return new TransferResult(WorldCommandResult.Status.APPLIED, view(me, now));
    }

    private TransfersView view(WorldPlayer me, OffsetDateTime now) {
        GameRulesFile.Economy economy = rules.economy();
        List<MoneyTransfer> list = transfers.history(me.getWorldId(), me.getAccountId(),
                now.minusHours(economy.transferHistoryHours()));
        Set<String> ids = new HashSet<>();
        list.forEach(t -> {
            ids.add(t.getFromAccountId());
            ids.add(t.getToAccountId());
        });
        Map<String, String> names = accounts.findAllById(ids).stream()
                .collect(Collectors.toMap(Account::getId, Account::getName));
        List<Line> lines = list.stream().map(t -> new Line(t.getId(), t.getFromAccountId(),
                names.get(t.getFromAccountId()), t.getToAccountId(), names.get(t.getToAccountId()), t.getAmount(),
                t.getSentAt(), t.getFromAccountId().equals(me.getAccountId()))).toList();
        return new TransfersView(me.getMoney(), economy.transferMinLevel(), economy.transferMin(),
                economy.transferMax(), economy.transferHistoryHours(), problem(me), lines);
    }

    private String problem(WorldPlayer me) {
        int level = rules.economy().transferMinLevel();
        return me.getLevel() < level ? "envia dinheiro quem tem nível " + level + " ou mais" : null;
    }

    private WorldPlayer lockMe(String worldId, String accountId, OffsetDateTime now) {
        WorldPlayer me = players.findByIdForUpdate(worldId, accountId).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        playerService.settle(me, now);
        return me;
    }

    private WorldPlayer lockTo(String worldId, String accountId, OffsetDateTime now) {
        WorldPlayer to = players.findByIdForUpdate(worldId, accountId).filter(WorldPlayer::isActive)
                .orElseThrow(() -> refused("Jogador não encontrado neste mundo"));
        playerService.settle(to, now);
        return to;
    }

    private static WorldRuleException refused(String message) {
        return new WorldRuleException(WorldRuleException.Reason.TRANSFER_NOT_ALLOWED, message);
    }
}
