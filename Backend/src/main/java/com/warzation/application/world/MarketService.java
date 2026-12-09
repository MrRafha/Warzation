package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.market.MarketBook;
import com.warzation.domain.market.MarketBookRepository;
import com.warzation.domain.market.MarketOffer;
import com.warzation.domain.market.MarketOfferRepository;
import com.warzation.domain.market.MarketPoint;
import com.warzation.domain.market.MarketPointRepository;
import com.warzation.domain.market.MarketSale;
import com.warzation.domain.market.MarketSaleRepository;
import com.warzation.domain.politics.Embargo;
import com.warzation.domain.politics.EmbargoRepository;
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
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mercado de recursos (Docs/01, seção 5.4, página Pazar): um anúncio aberto
 * por recurso, de 1 a 40.000 unidades a 1–1.000.000 cada; o recurso sai do
 * armazém ao anunciar; compra parcial; sem taxa (a província de quem vende
 * ganha 10% em dinheiro novo, pedido de 09/12/2026); cancelar devolve o resto se
 * couber no armazém; 10 minutos entre anúncios do mesmo recurso; não se
 * compra o próprio anúncio.
 *
 * <p>Toda mudança num livro trava a linha {@link MarketBook} dele antes de
 * travar jogadores, e grava antes os pontos do gráfico vencidos.
 */
@Service
public class MarketService {

    private static final int BOOK_PAGE = 50;

    public record Offer(String id, String sellerId, String sellerName, Resource resource, long price, long units,
            long unitsLeft, String status, OffsetDateTime createdAt, boolean mine) {
    }

    public record Point(OffsetDateTime at, Long price, Long saleAverage, long volume, int trades) {
    }

    public record MarketView(Resource resource,
            /** Média ponderada pela quantidade dos anúncios mais baratos agora (todos, inclusive os embargados); nula sem anúncio. */
            Long price, List<Offer> offers, List<Offer> myOffers, List<Offer> myHistory,
            /** Quando cada recurso pode ser anunciado de novo; ausente se já pode. */
            Map<Resource, OffsetDateTime> nextListingAt, long money, Map<Resource, Long> stock, long room,
            int minPrice, int maxPrice, int maxUnits) {
    }

    public record ChartView(Resource resource, int minutes, List<Point> points) {
    }

    public record MarketResult(WorldCommandResult.Status status, MarketView market) {
    }

    private final MarketOfferRepository offers;
    private final MarketSaleRepository sales;
    private final MarketBookRepository books;
    private final MarketPointRepository points;
    private final EmbargoRepository embargoes;
    private final WorldPlayerRepository players;
    private final WorldRepository worlds;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final GameRules rules;
    private final Clock clock;

    /** Tesouro da província do vendedor (pedido de 09/12/2026), fora do construtor antigo. */
    @org.springframework.beans.factory.annotation.Autowired
    private com.warzation.domain.world.WorldProvinceRepository provinces;

    public MarketService(MarketOfferRepository offers, MarketSaleRepository sales, MarketBookRepository books,
            MarketPointRepository points, WorldPlayerRepository players, WorldRepository worlds,
            AccountRepository accounts, WorldCommandRepository commands, WorldEventLog eventLog,
            PlayerService playerService, GameRules rules, Clock clock, EmbargoRepository embargoes) {
        this.embargoes = embargoes;
        this.offers = offers;
        this.sales = sales;
        this.books = books;
        this.points = points;
        this.players = players;
        this.worlds = worlds;
        this.accounts = accounts;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.rules = rules;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ leitura

    @Transactional
    public MarketView view(Player player, String worldId, Resource resource) {
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        chartUntil(lockBook(worldId, resource), now);
        return view(world, me, resource, now);
    }

    @Transactional
    public ChartView chart(Player player, String worldId, Resource resource, int days) {
        playerService.require(worldId);
        players.findById(new WorldPlayerKey(worldId, player.id())).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        OffsetDateTime now = OffsetDateTime.now(clock);
        chartUntil(lockBook(worldId, resource), now);
        GameRulesFile.Economy economy = rules.economy();
        int span = Math.max(1, Math.min(days, economy.marketChartDays()));
        List<Point> list = points.findByWorldIdAndResourceAndAtGreaterThanEqualOrderByAt(worldId, resource,
                now.minusDays(span)).stream()
                .map(p -> new Point(p.getAt(), p.getPrice(), p.getSaleAverage(), p.getVolume(), p.getTrades()))
                .toList();
        return new ChartView(resource, economy.marketChartMinutes(), list);
    }

    // ----------------------------------------------------------------- comandos

    /** Anuncia {@code units} unidades a {@code price} cada; o recurso sai do armazém. */
    @Transactional
    public MarketResult sell(Player player, UUID commandId, String worldId, Resource resource, long units,
            long price) {
        GameRulesFile.Economy economy = rules.economy();
        Map<String, String> fields = new LinkedHashMap<>();
        if (resource == null) {
            fields.put("resource", "escolha um recurso");
        }
        if (units < 1 || units > economy.marketMaxUnits()) {
            fields.put("units", "de 1 a " + economy.marketMaxUnits() + " unidades");
        }
        if (price < economy.marketMinPrice() || price > economy.marketMaxPrice()) {
            fields.put("price", "de " + economy.marketMinPrice() + " a " + economy.marketMaxPrice() + " por unidade");
        }
        if (!fields.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", fields);
        }
        String argument = resource + ":" + units + ":" + price;
        if (duplicate(player, commandId, WorldCommand.MARKET_SELL, worldId, argument)) {
            return replay(player, worldId, resource);
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        chartUntil(lockBook(worldId, resource), now);
        WorldPlayer me = lock(worldId, player.id(), now);
        Optional<MarketOffer> last = offers.findFirstByWorldIdAndSellerAccountIdAndResourceOrderByCreatedAtDesc(
                worldId, player.id(), resource);
        if (last.filter(MarketOffer::isOpen).isPresent()) {
            throw refused("Você já tem um anúncio aberto deste recurso: cancele-o antes");
        }
        OffsetDateTime next = last.map(o -> o.getCreatedAt().plus(cooldown())).orElse(null);
        if (next != null && now.isBefore(next)) {
            throw refused("Espere " + rules.economy().marketCooldownMinutes()
                    + " minutos entre anúncios do mesmo recurso");
        }
        if (me.stock(resource) < units) {
            throw refused("Você tem só " + me.stock(resource) + " unidades no armazém");
        }
        me.store(resource, -units);
        MarketOffer offer = offers.save(new MarketOffer(UUID.randomUUID().toString(), worldId, player.id(),
                resource, price, units, now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("offerId", offer.getId());
        data.put("resource", resource.name());
        data.put("units", units);
        data.put("price", price);
        eventLog.record(worldId, WorldEvent.MARKET_LISTED, player.id(), commandId, now, data);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.MARKET_SELL, worldId, argument, now));
        return new MarketResult(WorldCommandResult.Status.APPLIED, view(world, me, resource, now));
    }

    /** Compra {@code units} unidades de um anúncio, até o que resta nele e o que cabe no armazém. */
    @Transactional
    public MarketResult buy(Player player, UUID commandId, String worldId, String offerId, long units) {
        if (units < 1) {
            throw new InvalidCommandException("Comando inválido", Map.of("units", "compre ao menos 1 unidade"));
        }
        String argument = offerId + ":" + units;
        if (duplicate(player, commandId, WorldCommand.MARKET_BUY, worldId, argument)) {
            Resource resource = offers.findById(offerId).map(MarketOffer::getResource).orElse(Resource.COURO);
            return replay(player, worldId, resource);
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        MarketOffer peek = offers.findById(offerId).filter(o -> o.getWorldId().equals(worldId))
                .orElseThrow(() -> refused("Anúncio não encontrado"));
        Resource resource = peek.getResource();
        chartUntil(lockBook(worldId, resource), now);
        MarketOffer offer = offers.findByIdForUpdate(offerId).orElseThrow();
        if (offer.getSellerAccountId().equals(player.id())) {
            throw refused("Não dá para comprar o próprio anúncio");
        }
        // Jogadores travados sempre na mesma ordem, para duas compras cruzadas não se travarem.
        WorldPlayer me;
        WorldPlayer seller;
        if (player.id().compareTo(offer.getSellerAccountId()) < 0) {
            me = lock(worldId, player.id(), now);
            seller = lockAny(worldId, offer.getSellerAccountId(), now);
        } else {
            seller = lockAny(worldId, offer.getSellerAccountId(), now);
            me = lock(worldId, player.id(), now);
        }
        if (!offer.isOpen()) {
            throw refused("Este anúncio já foi vendido ou cancelado");
        }
        if (embargoes.existsById(new Embargo.Key(worldId, seller.getCitizenshipCountryId(),
                me.getCitizenshipCountryId()))) {
            throw refused("O país do vendedor embargou o seu: não dá para comprar dele");
        }
        if (units > offer.getUnitsLeft()) {
            throw refused("O anúncio tem só " + offer.getUnitsLeft() + " unidades");
        }
        long room = room(me, offer.getResource(), now);
        if (units > room) {
            throw refused("Cabem só " + room + " unidades no seu armazém");
        }
        long total = Math.multiplyExact(units, offer.getPrice());
        if (me.getMoney() < total) {
            throw refused("Faltam R$ " + (total - me.getMoney()) + " para esta compra");
        }
        me.pay(total, MoneyMove.MERCADO);
        me.store(resource, units);
        seller.earn(total, MoneyMove.MERCADO);
        // A província onde o vendedor está ganha uma parte da venda, em dinheiro novo.
        long provinceShare = total * rules.provinceIncome().marketPercent() / 100;
        if (provinceShare > 0 && seller.getLocationProvinceId() != null) {
            provinces.findByIdForUpdate(worldId, seller.getLocationProvinceId())
                    .ifPresent(province -> province.changeTreasury(provinceShare, Map.of()));
        }
        offer.sell(units, now);
        sales.save(new MarketSale(UUID.randomUUID().toString(), offer, player.id(), units, now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("offerId", offerId);
        data.put("sellerId", offer.getSellerAccountId());
        data.put("resource", resource.name());
        data.put("units", units);
        data.put("price", offer.getPrice());
        eventLog.record(worldId, WorldEvent.MARKET_BOUGHT, player.id(), commandId, now, data);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.MARKET_BUY, worldId, argument, now));
        return new MarketResult(WorldCommandResult.Status.APPLIED, view(world, me, resource, now));
    }

    /** Tira o próprio anúncio; o resto volta ao armazém, se couber. */
    @Transactional
    public MarketResult cancel(Player player, UUID commandId, String worldId, String offerId) {
        if (duplicate(player, commandId, WorldCommand.MARKET_CANCEL, worldId, offerId)) {
            Resource resource = offers.findById(offerId).map(MarketOffer::getResource).orElse(Resource.COURO);
            return replay(player, worldId, resource);
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        MarketOffer peek = offers.findById(offerId).filter(o -> o.getWorldId().equals(worldId))
                .filter(o -> o.getSellerAccountId().equals(player.id()))
                .orElseThrow(() -> refused("Anúncio seu não encontrado"));
        Resource resource = peek.getResource();
        chartUntil(lockBook(worldId, resource), now);
        MarketOffer offer = offers.findByIdForUpdate(offerId).orElseThrow();
        WorldPlayer me = lock(worldId, player.id(), now);
        if (!offer.isOpen()) {
            throw refused("Este anúncio já foi vendido ou cancelado");
        }
        long room = room(me, resource, now);
        if (offer.getUnitsLeft() > room) {
            throw refused("Libere espaço no armazém: voltam " + offer.getUnitsLeft() + " unidades e cabem " + room);
        }
        me.store(resource, offer.getUnitsLeft());
        offer.cancel(now);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("offerId", offerId);
        data.put("resource", resource.name());
        data.put("returned", offer.getUnitsLeft());
        eventLog.record(worldId, WorldEvent.MARKET_CANCELED, player.id(), commandId, now, data);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.MARKET_CANCEL, worldId, offerId, now));
        return new MarketResult(WorldCommandResult.Status.APPLIED, view(world, me, resource, now));
    }

    // ------------------------------------------------------------------ gráfico

    /**
     * Grava os pontos do gráfico vencidos desde o último, com o livro como
     * está: quem chama já travou o livro e ainda não o mudou. Volta no máximo
     * {@code marketChartDays} dias. O ponto do instante b traz as vendas de
     * [b − intervalo, b): uma venda no próprio b já vem depois do ponto.
     */
    void chartUntil(MarketBook book, OffsetDateTime now) {
        GameRulesFile.Economy economy = rules.economy();
        Duration step = Duration.ofMinutes(economy.marketChartMinutes());
        OffsetDateTime last = floor(now, step);
        OffsetDateTime oldest = floor(now.minusDays(economy.marketChartDays()), step);
        OffsetDateTime from = book.getChartedAt() == null ? last : book.getChartedAt().plus(step);
        if (from.isBefore(oldest)) {
            from = oldest;
        }
        if (from.isAfter(last)) {
            return;
        }
        Long price = bookPrice(book.getWorldId(), book.getResource());
        for (OffsetDateTime at = from; !at.isAfter(last); at = at.plus(step)) {
            List<MarketSale> done = sales.findByWorldIdAndResourceAndSoldAtGreaterThanEqualAndSoldAtLessThan(
                    book.getWorldId(), book.getResource(), at.minus(step), at);
            long volume = done.stream().mapToLong(MarketSale::getUnits).sum();
            Long average = done.isEmpty() ? null
                    : Math.round(done.stream().mapToLong(MarketSale::getPrice).average().orElse(0));
            points.save(new MarketPoint(book.getWorldId(), book.getResource(), at, price, average, volume,
                    done.size()));
        }
        book.charted(last);
    }

    /** Média ponderada pela quantidade dos anúncios mais baratos abertos; nula sem anúncio. */
    private Long bookPrice(String worldId, Resource resource) {
        List<MarketOffer> cheapest = offers.book(worldId, resource,
                PageRequest.of(0, rules.economy().marketChartTop()));
        long units = cheapest.stream().mapToLong(MarketOffer::getUnitsLeft).sum();
        if (units == 0) {
            return null;
        }
        double value = cheapest.stream().mapToDouble(o -> (double) o.getPrice() * o.getUnitsLeft()).sum();
        return Math.round(value / units);
    }

    private static OffsetDateTime floor(OffsetDateTime at, Duration step) {
        long seconds = at.toEpochSecond();
        long size = step.getSeconds();
        return OffsetDateTime.ofInstant(Instant.ofEpochSecond(Math.floorDiv(seconds, size) * size), ZoneOffset.UTC);
    }

    // ------------------------------------------------------------------- apoio

    private MarketView view(World world, WorldPlayer me, Resource resource, OffsetDateTime now) {
        String worldId = world.getId();
        GameRulesFile.Economy economy = rules.economy();
        List<MarketOffer> book = offers.bookFor(worldId, resource, me.getCitizenshipCountryId(),
                PageRequest.of(0, BOOK_PAGE));
        List<MarketOffer> mine = offers.findByWorldIdAndSellerAccountIdAndStatusOrderByCreatedAt(worldId,
                me.getAccountId(), MarketOffer.Status.ABERTA);
        List<MarketOffer> history = offers.findTop20ByWorldIdAndSellerAccountIdAndStatusNotOrderByCreatedAtDesc(
                worldId, me.getAccountId(), MarketOffer.Status.ABERTA);
        Set<String> ids = new java.util.HashSet<>();
        book.forEach(o -> ids.add(o.getSellerAccountId()));
        ids.add(me.getAccountId());
        Map<String, String> names = accounts.findAllById(ids).stream()
                .collect(Collectors.toMap(Account::getId, Account::getName));
        Function<MarketOffer, Offer> toView = o -> new Offer(o.getId(), o.getSellerAccountId(),
                names.get(o.getSellerAccountId()), o.getResource(), o.getPrice(), o.getUnits(), o.getUnitsLeft(),
                o.getStatus().name(), o.getCreatedAt(), o.getSellerAccountId().equals(me.getAccountId()));
        Map<Resource, OffsetDateTime> next = new LinkedHashMap<>();
        Map<Resource, Long> stock = new LinkedHashMap<>();
        for (Resource r : Resource.values()) {
            stock.put(r, me.stock(r));
            offers.findFirstByWorldIdAndSellerAccountIdAndResourceOrderByCreatedAtDesc(worldId, me.getAccountId(), r)
                    .map(o -> o.getCreatedAt().plus(cooldown())).filter(now::isBefore)
                    .ifPresent(at -> next.put(r, at));
        }
        return new MarketView(resource, bookPrice(worldId, resource), book.stream().map(toView).toList(),
                mine.stream().map(toView).toList(), history.stream().map(toView).toList(), next, me.getMoney(),
                stock, room(me, resource, now), economy.marketMinPrice(), economy.marketMaxPrice(), economy.marketMaxUnits());
    }

    private MarketResult replay(Player player, String worldId, Resource resource) {
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow(
                PlayerService::notInWorld);
        return new MarketResult(WorldCommandResult.Status.DUPLICATE, view(world, me, resource, now));
    }

    /** Trava o livro do recurso; cria a linha na primeira vez, sob a trava do mundo. */
    private MarketBook lockBook(String worldId, Resource resource) {
        Optional<MarketBook> book = books.findForUpdate(worldId, resource);
        if (book.isPresent()) {
            return book.get();
        }
        worlds.findByIdForUpdate(worldId).orElseThrow();
        return books.findForUpdate(worldId, resource).orElseGet(() -> {
            books.saveAndFlush(new MarketBook(worldId, resource));
            return books.findForUpdate(worldId, resource).orElseThrow();
        });
    }

    private WorldPlayer lock(String worldId, String accountId, OffsetDateTime now) {
        WorldPlayer me = players.findByIdForUpdate(worldId, accountId).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        playerService.settle(me, now);
        return me;
    }

    /** O vendedor recebe mesmo fora do mundo; só não se acerta o turno de quem saiu. */
    private WorldPlayer lockAny(String worldId, String accountId, OffsetDateTime now) {
        WorldPlayer player = players.findByIdForUpdate(worldId, accountId).orElseThrow();
        if (player.isActive()) {
            playerService.settle(player, now);
        }
        return player;
    }

    private long room(WorldPlayer me, Resource resource, OffsetDateTime now) {
        return playerService.warehouseRoom(me, resource, now);
    }

    private Duration cooldown() {
        return Duration.ofMinutes(rules.economy().marketCooldownMinutes());
    }

    private boolean duplicate(Player player, UUID commandId, String type, String worldId, String argument) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent() && !previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        return previous.isPresent();
    }

    private static WorldRuleException refused(String message) {
        return new WorldRuleException(WorldRuleException.Reason.MARKET_NOT_ALLOWED, message);
    }
}
