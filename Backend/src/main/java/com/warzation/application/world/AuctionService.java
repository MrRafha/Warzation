package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.CommandConflictException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.economy.Factory;
import com.warzation.domain.economy.FactoryRepository;
import com.warzation.domain.market.AuctionClock;
import com.warzation.domain.market.AuctionClockRepository;
import com.warzation.domain.market.DiamondLot;
import com.warzation.domain.market.DiamondLotRepository;
import com.warzation.domain.market.FactoryAuction;
import com.warzation.domain.market.FactoryAuctionRepository;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldRepository;
import com.warzation.domain.world.WorldStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Leilões (Docs/01, seção 5.5).
 *
 * <p>Diamantes: um lote de 500 a cada hora cheia (UTC), por 1 hora; lance de
 * nível 30+ a partir de R$ 1.000.000. O dinheiro do lance fica preso, o lance
 * superado volta na hora e o vencedor paga com o lance, que sai do jogo.
 *
 * <p>Fábricas: o dono de uma fábrica de nível 100+ a põe na fila, sem volta.
 * Às 15:00 UTC, as 2 primeiras da fila abrem por 24 horas. Lances em
 * diamantes, de nível 60+, ao menos 10% acima do atual; um lance nos últimos 5
 * minutos estende o leilão em 5. O vendedor recebe o lance menos 5%, e a
 * fábrica vai com cofre e trabalhadores; sem lance, fica com o dono. A vendida
 * volta a leilão só depois de 30 dias.
 *
 * <p>Os horários são de relógio, sem a velocidade do mundo. Os resultados saem
 * no relógio do servidor ({@link #processDue}) e antes de cada leitura ou lance.
 */
@Service
public class AuctionService {

    public record Lot(String id, OffsetDateTime startsAt, OffsetDateTime endsAt, int diamonds, long topBid,
            String topId, String topName, long nextBid, boolean mine) {
    }

    public record LastLot(long price, String winnerId, String winnerName, OffsetDateTime endedAt) {
    }

    public record FactoryLot(String id, String factoryId, String factoryName, int level, long cash,
            String sellerId, String sellerName, FactoryAuction.Status status, OffsetDateTime queuedAt,
            OffsetDateTime startsAt, OffsetDateTime endsAt, int minBid, int topBid, String topId, String topName,
            int nextBid, boolean mine) {
    }

    public record Listable(String factoryId, String name, int level) {
    }

    public record AuctionsView(Lot lot, LastLot last,
            /** Por que eu não posso dar lance no lote; nulo se posso. */
            String lotProblem, List<FactoryLot> open, List<FactoryLot> queue,
            /** Por que eu não posso dar lance nas fábricas; nulo se posso. */
            String factoryBidProblem,
            /** Minhas fábricas que podem ir à fila. */
            List<Listable> listable, OffsetDateTime nextOpening, int lotMinLevel, int factoryBidLevel,
            int factoryMinLevel, int raisePercent, int feePercent, int resaleDays, int extendMinutes,
            int perDay, long money, int diamonds) {
    }

    public record AuctionResult(WorldCommandResult.Status status, AuctionsView auctions) {
    }

    private static final Logger log = LoggerFactory.getLogger(AuctionService.class);
    private static final Set<WorldStatus> TICKING = EnumSet.of(WorldStatus.OPEN, WorldStatus.RUNNING);
    private static final Duration LOT = Duration.ofHours(1);

    private final DiamondLotRepository lots;
    private final FactoryAuctionRepository auctions;
    private final AuctionClockRepository clocks;
    private final FactoryRepository factories;
    private final WorldPlayerRepository players;
    private final WorldRepository worlds;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final ProvinceTransfers transfers;
    private final GameRules rules;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public AuctionService(DiamondLotRepository lots, FactoryAuctionRepository auctions,
            AuctionClockRepository clocks, FactoryRepository factories, WorldPlayerRepository players,
            WorldRepository worlds, AccountRepository accounts, WorldCommandRepository commands,
            WorldEventLog eventLog, PlayerService playerService, ProvinceTransfers transfers, GameRules rules,
            Clock clock, PlatformTransactionManager transactionManager) {
        this.lots = lots;
        this.auctions = auctions;
        this.clocks = clocks;
        this.factories = factories;
        this.players = players;
        this.worlds = worlds;
        this.accounts = accounts;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.transfers = transfers;
        this.rules = rules;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    // ------------------------------------------------------------------ relógio

    /** Fecha lotes e leilões vencidos e abre os do dia em todos os mundos em andamento. */
    public void processDue() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        for (String worldId : worlds.findIdsByStatusIn(TICKING)) {
            try {
                transaction.executeWithoutResult(status -> settle(worldId, now));
            } catch (RuntimeException exception) {
                log.error("Falha ao fechar os leilões do mundo {}", worldId, exception);
            }
        }
    }

    /** Fecha os lotes vencidos, abre as fábricas do dia e fecha os leilões de fábrica vencidos. */
    @Transactional
    public void settle(String worldId, OffsetDateTime now) {
        GameRulesFile.Economy rule = rules.economy();
        for (DiamondLot lot : lots.findDueForUpdate(worldId, now)) {
            if (lot.getTopAccountId() != null) {
                players.findByIdForUpdate(worldId, lot.getTopAccountId())
                        .ifPresent(winner -> winner.addDiamonds(lot.getDiamonds()));
                eventLog.record(worldId, WorldEvent.DIAMOND_LOT_WON, lot.getTopAccountId(), null, lot.getEndsAt(),
                        Map.of("lotId", lot.getId(), "price", lot.getTopBid(), "diamonds", lot.getDiamonds()));
            }
            lot.resolve(now);
        }
        OffsetDateTime opening = lastOpening(now);
        AuctionClock state = state(worldId);
        if (state.getFactoriesOpenedAt() == null || state.getFactoriesOpenedAt().isBefore(opening)) {
            List<FactoryAuction> queued = auctions.findQueuedForUpdate(worldId, opening);
            for (FactoryAuction auction : queued.subList(0, Math.min(rule.factoryAuctionPerDay(), queued.size()))) {
                auction.open(opening, opening.plusHours(rule.factoryAuctionHours()));
                eventLog.record(worldId, WorldEvent.FACTORY_AUCTION_OPENED, auction.getSellerAccountId(), null,
                        opening, Map.of("auctionId", auction.getId(), "factoryId", auction.getFactoryId()));
            }
            state.opened(opening);
        }
        for (FactoryAuction auction : auctions.findDueForUpdate(worldId, now)) {
            finish(worldId, auction, now);
        }
    }

    private void finish(String worldId, FactoryAuction auction, OffsetDateTime now) {
        auction.resolve(now);
        if (auction.getStatus() == FactoryAuction.Status.VENDIDO) {
            int price = auction.getTopBid();
            int fee = (int) ((long) price * rules.economy().factoryAuctionFeePercent() / 100);
            players.findByIdForUpdate(worldId, auction.getSellerAccountId())
                    .ifPresent(seller -> seller.addDiamonds(price - fee));
            factories.findByIdForUpdate(auction.getFactoryId())
                    .ifPresent(factory -> factory.sellTo(auction.getTopAccountId()));
        }
        eventLog.record(worldId, WorldEvent.FACTORY_AUCTION_ENDED, auction.getSellerAccountId(), null, now,
                Map.of("auctionId", auction.getId(), "status", auction.getStatus().name(),
                        "price", auction.getTopBid()));
    }

    // ------------------------------------------------------------------ leitura

    @Transactional
    public AuctionsView view(Player player, String worldId) {
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        settle(worldId, now);
        return view(worldId, active(worldId, player.id()), now);
    }

    // ----------------------------------------------------------------- comandos

    /** Lance no lote de diamantes da hora, em reais. */
    @Transactional
    public AuctionResult bidDiamonds(Player player, UUID commandId, String worldId, long amount) {
        String argument = "diamantes:" + amount;
        Optional<AuctionResult> replay = replay(player, commandId, worldId, argument);
        if (replay.isPresent()) {
            return replay.get();
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        settle(worldId, now);
        GameRulesFile.Economy rule = rules.economy();
        DiamondLot lot = lots.findByIdForUpdate(currentLot(worldId, now).getId()).orElseThrow();
        if (!lot.isOpenAt(now)) {
            throw refused("O lote desta hora já fechou");
        }
        long next = nextLotBid(lot);
        if (amount < next) {
            throw refused("O lance precisa ser de pelo menos R$ " + next);
        }
        Map<String, WorldPlayer> locked = lockPlayers(worldId, player.id(), lot.getTopAccountId(), now);
        WorldPlayer me = locked.get(player.id());
        if (me.getLevel() < rule.diamondLotMinLevel()) {
            throw refused("Dá lance quem tem nível " + rule.diamondLotMinLevel() + " ou mais");
        }
        if (lot.getTopAccountId() != null) {
            locked.get(lot.getTopAccountId()).earn(lot.getTopBid(), MoneyMove.LEILAO);
        }
        if (me.getMoney() < amount) {
            throw refused("Faltam R$ " + (amount - me.getMoney()));
        }
        me.pay(amount, MoneyMove.LEILAO);
        lot.bid(player.id(), amount);
        return done(commandId, player, worldId, argument, me, now);
    }

    /** Põe a fábrica na fila do leilão; não tem volta. */
    @Transactional
    public AuctionResult list(Player player, UUID commandId, String worldId, String factoryId) {
        String argument = "anunciar:" + factoryId;
        Optional<AuctionResult> replay = replay(player, commandId, worldId, argument);
        if (replay.isPresent()) {
            return replay.get();
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        settle(worldId, now);
        WorldPlayer me = active(worldId, player.id());
        Factory factory = factories.findByIdForUpdate(factoryId).filter(f -> f.getWorldId().equals(worldId))
                .orElseThrow(() -> refused("Fábrica não encontrada"));
        String problem = listProblem(factory, player.id(), now);
        if (problem != null) {
            throw refused(problem);
        }
        int minBid = factory.getLevel() * rules.economy().factoryAuctionMinBidPerLevel();
        FactoryAuction auction = auctions.save(new FactoryAuction(UUID.randomUUID().toString(), worldId, factoryId,
                player.id(), minBid, now));
        eventLog.record(worldId, WorldEvent.FACTORY_AUCTION_LISTED, player.id(), commandId, now,
                Map.of("auctionId", auction.getId(), "factoryId", factoryId, "minBid", minBid));
        return done(commandId, player, worldId, argument, me, now);
    }

    /** Lance numa fábrica em leilão, em diamantes. */
    @Transactional
    public AuctionResult bidFactory(Player player, UUID commandId, String worldId, String auctionId, int amount) {
        String argument = "fabrica:" + auctionId + ":" + amount;
        Optional<AuctionResult> replay = replay(player, commandId, worldId, argument);
        if (replay.isPresent()) {
            return replay.get();
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        settle(worldId, now);
        GameRulesFile.Economy rule = rules.economy();
        FactoryAuction auction = auctions.findByIdForUpdate(auctionId).filter(a -> a.getWorldId().equals(worldId))
                .orElseThrow(() -> refused("Leilão não encontrado"));
        if (!auction.isOpenAt(now)) {
            throw refused("Este leilão não está aberto");
        }
        if (auction.getSellerAccountId().equals(player.id())) {
            throw refused("O vendedor não dá lance na própria fábrica");
        }
        int next = nextFactoryBid(auction);
        if (amount < next) {
            throw refused("O lance precisa ser de pelo menos " + next + " diamantes");
        }
        Map<String, WorldPlayer> locked = lockPlayers(worldId, player.id(), auction.getTopAccountId(), now);
        WorldPlayer me = locked.get(player.id());
        if (me.getLevel() < rule.factoryAuctionBidLevel()) {
            throw refused("Dá lance quem tem nível " + rule.factoryAuctionBidLevel() + " ou mais");
        }
        if (auction.getTopAccountId() != null) {
            locked.get(auction.getTopAccountId()).addDiamonds(auction.getTopBid());
        }
        if (me.getDiamonds() < amount) {
            throw refused("Faltam " + (amount - me.getDiamonds()) + " diamantes");
        }
        me.spendDiamonds(amount);
        auction.bid(player.id(), amount);
        Duration extend = Duration.ofMinutes(rule.factoryAuctionExtendMinutes());
        if (!now.isBefore(auction.getEndsAt().minus(extend))) {
            auction.extend(extend);
        }
        return done(commandId, player, worldId, argument, me, now);
    }

    // ------------------------------------------------------------------- apoio

    private AuctionsView view(String worldId, WorldPlayer me, OffsetDateTime now) {
        GameRulesFile.Economy rule = rules.economy();
        DiamondLot lot = lots.findByWorldIdAndStartsAt(worldId, hourOf(now)).orElse(null);
        List<FactoryAuction> open = auctions.findByWorldIdAndStatusOrderByQueuedAt(worldId,
                FactoryAuction.Status.ABERTO);
        List<FactoryAuction> queue = auctions.findByWorldIdAndStatusOrderByQueuedAt(worldId,
                FactoryAuction.Status.FILA);
        Optional<DiamondLot> last = lots
                .findFirstByWorldIdAndResolvedAtIsNotNullAndTopAccountIdIsNotNullOrderByStartsAtDesc(worldId);
        Set<String> ids = new HashSet<>();
        if (lot != null && lot.getTopAccountId() != null) {
            ids.add(lot.getTopAccountId());
        }
        last.ifPresent(l -> ids.add(l.getTopAccountId()));
        Stream.concat(open.stream(), queue.stream()).forEach(a -> {
            ids.add(a.getSellerAccountId());
            if (a.getTopAccountId() != null) {
                ids.add(a.getTopAccountId());
            }
        });
        Map<String, String> names = accounts.findAllById(ids).stream()
                .collect(Collectors.toMap(Account::getId, Account::getName));
        OffsetDateTime start = hourOf(now);
        Lot current = lot == null
                ? new Lot(null, start, start.plus(LOT), rule.diamondLotSize(), 0, null, null, rule.diamondLotMinBid(),
                        false)
                : new Lot(lot.getId(), lot.getStartsAt(), lot.getEndsAt(), lot.getDiamonds(), lot.getTopBid(),
                        lot.getTopAccountId(), names.get(lot.getTopAccountId()), nextLotBid(lot),
                        me.getAccountId().equals(lot.getTopAccountId()));
        String lotProblem = me.getLevel() < rule.diamondLotMinLevel()
                ? "dá lance quem tem nível " + rule.diamondLotMinLevel() + " ou mais" : null;
        String factoryProblem = me.getLevel() < rule.factoryAuctionBidLevel()
                ? "dá lance quem tem nível " + rule.factoryAuctionBidLevel() + " ou mais" : null;
        List<Listable> listable = new ArrayList<>();
        for (Factory factory : factories.findByWorldIdAndOwnerAccountIdOrderByCreatedAt(worldId,
                me.getAccountId())) {
            if (listProblem(factory, me.getAccountId(), now) == null) {
                listable.add(new Listable(factory.getId(), factoryName(factory), factory.getLevel()));
            }
        }
        return new AuctionsView(current,
                last.map(l -> new LastLot(l.getTopBid(), l.getTopAccountId(), names.get(l.getTopAccountId()),
                        l.getEndsAt())).orElse(null),
                lotProblem, open.stream().map(a -> factoryLot(a, names, me)).toList(),
                queue.stream().map(a -> factoryLot(a, names, me)).toList(), factoryProblem, listable,
                lastOpening(now).plusDays(1), rule.diamondLotMinLevel(), rule.factoryAuctionBidLevel(),
                rule.factoryAuctionMinFactoryLevel(), rule.factoryAuctionRaisePercent(),
                rule.factoryAuctionFeePercent(), rule.factoryAuctionResaleDays(), rule.factoryAuctionExtendMinutes(),
                rule.factoryAuctionPerDay(), me.getMoney(), me.getDiamonds());
    }

    private FactoryLot factoryLot(FactoryAuction a, Map<String, String> names, WorldPlayer me) {
        Factory factory = factories.findById(a.getFactoryId()).orElse(null);
        return new FactoryLot(a.getId(), a.getFactoryId(), factory == null ? null : factoryName(factory),
                factory == null ? 0 : factory.getLevel(), factory == null ? 0 : factory.getCash(),
                a.getSellerAccountId(), names.get(a.getSellerAccountId()), a.getStatus(), a.getQueuedAt(),
                a.getStartsAt(), a.getEndsAt(), a.getMinBid(), a.getTopBid(), a.getTopAccountId(),
                names.get(a.getTopAccountId()), nextFactoryBid(a), me.getAccountId().equals(a.getTopAccountId()));
    }

    private String listProblem(Factory factory, String accountId, OffsetDateTime now) {
        GameRulesFile.Economy rule = rules.economy();
        if (!factory.isOwnedBy(accountId)) {
            return "só o dono anuncia a fábrica";
        }
        if (factory.getLevel() < rule.factoryAuctionMinFactoryLevel()) {
            return "só fábricas de nível " + rule.factoryAuctionMinFactoryLevel() + " ou mais vão a leilão";
        }
        if (auctions.existsByFactoryIdAndStatusIn(factory.getId(),
                List.of(FactoryAuction.Status.FILA, FactoryAuction.Status.ABERTO))) {
            return "a fábrica já está no leilão";
        }
        if (auctions.existsByFactoryIdAndStatusAndResolvedAtAfter(factory.getId(), FactoryAuction.Status.VENDIDO,
                now.minusDays(rule.factoryAuctionResaleDays()))) {
            return "a fábrica foi vendida há menos de " + rule.factoryAuctionResaleDays() + " dias";
        }
        return null;
    }

    private long nextLotBid(DiamondLot lot) {
        return lot.getTopAccountId() == null ? rules.economy().diamondLotMinBid() : lot.getTopBid() + 1;
    }

    private int nextFactoryBid(FactoryAuction auction) {
        if (auction.getTopAccountId() == null) {
            return auction.getMinBid();
        }
        long raised = (long) auction.getTopBid() * (100 + rules.economy().factoryAuctionRaisePercent());
        return (int) ((raised + 99) / 100);
    }

    /** O lote da hora, criado na primeira vez sob a trava do mundo. */
    private DiamondLot currentLot(String worldId, OffsetDateTime now) {
        OffsetDateTime start = hourOf(now);
        return lots.findByWorldIdAndStartsAt(worldId, start).orElseGet(() -> {
            worlds.findByIdForUpdate(worldId);
            return lots.findByWorldIdAndStartsAt(worldId, start).orElseGet(() -> lots.saveAndFlush(
                    new DiamondLot(UUID.randomUUID().toString(), worldId, start, start.plus(LOT),
                            rules.economy().diamondLotSize())));
        });
    }

    private AuctionClock state(String worldId) {
        return clocks.findForUpdate(worldId).orElseGet(() -> {
            worlds.findByIdForUpdate(worldId);
            return clocks.findForUpdate(worldId).orElseGet(() -> clocks.saveAndFlush(new AuctionClock(worldId)));
        });
    }

    private static OffsetDateTime hourOf(OffsetDateTime now) {
        return now.withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.HOURS);
    }

    /** A abertura diária mais recente até {@code now}. */
    private OffsetDateTime lastOpening(OffsetDateTime now) {
        OffsetDateTime utc = now.withOffsetSameInstant(ZoneOffset.UTC);
        OffsetDateTime today = utc.truncatedTo(ChronoUnit.DAYS).plusHours(rules.economy().factoryAuctionHourUtc());
        return utc.isBefore(today) ? today.minusDays(1) : today;
    }

    private String factoryName(Factory factory) {
        String province = transfers.provinceNameOf(factory.getWorldId(), factory.getProvinceId());
        if (factory.getName() != null) {
            return factory.getName() + " (nível " + factory.getLevel() + ", " + province + ")";
        }
        return "Fábrica de " + factory.getType().name().toLowerCase(Locale.ROOT) + " nível " + factory.getLevel()
                + " em " + province;
    }

    /** Trava o jogador e o dono do lance atual, na ordem das contas. */
    private Map<String, WorldPlayer> lockPlayers(String worldId, String me, String other, OffsetDateTime now) {
        List<String> order = Stream.of(me, other).filter(java.util.Objects::nonNull).distinct().sorted().toList();
        Map<String, WorldPlayer> locked = new java.util.HashMap<>();
        for (String id : order) {
            WorldPlayer player = players.findByIdForUpdate(worldId, id)
                    .orElseThrow(PlayerService::notInWorld);
            if (id.equals(me)) {
                if (!player.isActive()) {
                    throw PlayerService.notInWorld();
                }
                playerService.settle(player, now);
            }
            locked.put(id, player);
        }
        return locked;
    }

    private Optional<AuctionResult> replay(Player player, UUID commandId, String worldId, String argument) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), WorldCommand.AUCTION, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        return Optional.of(new AuctionResult(WorldCommandResult.Status.DUPLICATE,
                view(worldId, active(worldId, player.id()), now)));
    }

    private AuctionResult done(UUID commandId, Player player, String worldId, String argument, WorldPlayer me,
            OffsetDateTime now) {
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.AUCTION, worldId, argument, now));
        lots.flush();
        return new AuctionResult(WorldCommandResult.Status.APPLIED, view(worldId, me, now));
    }

    private WorldPlayer active(String worldId, String accountId) {
        return players.findById(new WorldPlayerKey(worldId, accountId)).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    private static WorldRuleException refused(String message) {
        return new WorldRuleException(WorldRuleException.Reason.AUCTION_NOT_ALLOWED, message);
    }
}
