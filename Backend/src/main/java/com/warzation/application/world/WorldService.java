package com.warzation.application.world;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.map.LoadedScenario;
import com.warzation.application.map.ScenarioCatalog;
import com.warzation.application.map.ScenarioFile;
import com.warzation.application.player.Player;
import com.warzation.application.player.PlayerDirectory;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldEventRepository;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import com.warzation.domain.world.WorldRepository;
import com.warzation.domain.world.WorldStatus;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mundos: criação, entrada e saída de jogadores, e as leituras do lobby, do
 * mapa e da província. Cada ação é um comando com commandId: o reenvio devolve
 * o estado atual sem repetir o efeito.
 */
@Service
public class WorldService {

    public static final int MAX_NAME_LENGTH = 60;

    private final WorldRepository worlds;
    private final WorldCountryRepository countries;
    private final WorldProvinceRepository provinces;
    private final WorldPlayerRepository players;
    private final WorldCommandRepository commands;
    private final WorldEventRepository eventRepository;
    private final AccountRepository accounts;
    private final WorldEventLog eventLog;
    private final ScenarioCatalog scenarios;
    private final PlayerDirectory directory;
    private final GameRules rules;
    private final ApplicationEventPublisher events;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public WorldService(
            WorldRepository worlds,
            WorldCountryRepository countries,
            WorldProvinceRepository provinces,
            WorldPlayerRepository players,
            WorldCommandRepository commands,
            WorldEventRepository eventRepository,
            AccountRepository accounts,
            WorldEventLog eventLog,
            ScenarioCatalog scenarios,
            PlayerDirectory directory,
            GameRules rules,
            ApplicationEventPublisher events,
            ObjectMapper objectMapper,
            Clock clock) {
        this.worlds = worlds;
        this.countries = countries;
        this.provinces = provinces;
        this.players = players;
        this.commands = commands;
        this.eventRepository = eventRepository;
        this.accounts = accounts;
        this.eventLog = eventLog;
        this.scenarios = scenarios;
        this.directory = directory;
        this.rules = rules;
        this.events = events;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    /**
     * Abre um mundo a partir de um cenário: cada estado vira um país, dono das
     * suas províncias. O cadastro fica aberto por {@code registrationDays}.
     */
    @Transactional
    public WorldCommandResult create(Player player, UUID commandId, String scenarioId, String name) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            return duplicate(previous.get(), commandId, player, WorldCommand.CREATE_WORLD, null, null);
        }

        LoadedScenario scenario = scenarios.get(scenarioId);
        String finalName = name == null || name.isBlank() ? "Mundo " + (worlds.count() + 1) : name.trim();
        if (finalName.length() > MAX_NAME_LENGTH) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("name", "no máximo " + MAX_NAME_LENGTH + " caracteres"));
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        GameRulesFile.World season = rules.world();
        World world = worlds.save(new World(
                scenario.id(),
                finalName,
                season.maxPlayers(),
                season.seasonDays(),
                now,
                now.plus(rules.seasonDuration(season.registrationDays())),
                now.plus(rules.seasonDuration(season.seasonDays())),
                player.id()));
        countries.saveAll(scenario.file().states().stream()
                .map(state -> new WorldCountry(world.getId(), state.id(), state.name()))
                .toList());
        countries.flush();
        provinces.saveAll(scenario.file().provinces().stream()
                .map(province -> new WorldProvince(world.getId(), scenario.id(), province.id(), province.state()))
                .toList());

        commands.save(new WorldCommand(commandId, player.id(), WorldCommand.CREATE_WORLD, world.getId(), null, now));
        eventLog.record(world.getId(), WorldEvent.WORLD_CREATED, player.id(), commandId, now,
                Map.of("name", world.getName(), "scenarioId", world.getScenarioId()));
        return new WorldCommandResult(commandId, WorldCommandResult.Status.APPLIED, view(world, now));
    }

    /**
     * Entra no mundo com cidadania em {@code countryId}. O jogador começa na
     * primeira província do país. Quem já saiu deste mundo volta com o mesmo
     * personagem e a mesma cidadania.
     */
    @Transactional
    public WorldCommandResult join(Player player, UUID commandId, String worldId, String countryId) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            return duplicate(previous.get(), commandId, player, WorldCommand.JOIN_WORLD, worldId, countryId);
        }

        Account account = lockAccount(player);
        World world = worlds.findByIdForUpdate(worldId)
                .orElseThrow(() -> new ResourceNotFoundException("Mundo não encontrado: " + worldId));
        if (countries.findById(new WorldKey(worldId, countryId)).isEmpty()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("countryId", "país inexistente neste mundo"));
        }
        if (worldId.equals(account.getActiveWorldId())) {
            throw new WorldRuleException(WorldRuleException.Reason.ALREADY_JOINED, "Você já está neste mundo");
        }
        if (account.getActiveWorldId() != null) {
            throw new WorldRuleException(WorldRuleException.Reason.ACTIVE_IN_OTHER_WORLD,
                    "Saia do mundo atual antes de entrar em outro");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (world.getStatus() != WorldStatus.OPEN) {
            throw new WorldRuleException(WorldRuleException.Reason.WORLD_NOT_OPEN,
                    "O mundo não está aceitando jogadores (" + world.getStatus() + ")");
        }
        if (!world.acceptsPlayersAt(now)) {
            throw new WorldRuleException(WorldRuleException.Reason.REGISTRATION_CLOSED,
                    "O cadastro deste mundo já foi encerrado");
        }
        if (players.countActive(worldId) >= world.getMaxPlayers()) {
            throw new WorldRuleException(WorldRuleException.Reason.WORLD_FULL, "O mundo está cheio");
        }

        Optional<WorldPlayer> returning = players.findById(new WorldPlayerKey(worldId, player.id()));
        if (returning.isPresent()) {
            WorldPlayer back = returning.get();
            if (!back.getCitizenshipCountryId().equals(countryId)) {
                throw new WorldRuleException(WorldRuleException.Reason.CITIZENSHIP_LOCKED,
                        "Você volta a este mundo com a cidadania que tinha: " + back.getCitizenshipCountryId());
            }
            back.rejoin();
        } else {
            GameRulesFile.World season = rules.world();
            players.save(new WorldPlayer(worldId, player.id(), countryId, firstProvinceOf(world, countryId),
                    season.startingMoney(), season.maxHp(), now));
        }
        account.enterWorld(worldId);
        world.touch(now);
        commands.save(new WorldCommand(commandId, player.id(), WorldCommand.JOIN_WORLD, worldId, countryId, now));
        eventLog.record(worldId, WorldEvent.PLAYER_JOINED, player.id(), commandId, now,
                Map.of("countryId", countryId, "returning", returning.isPresent()));
        events.publishEvent(new WorldChanged(worldId));
        return new WorldCommandResult(commandId, WorldCommandResult.Status.APPLIED, view(world, now));
    }

    /** Sai do mundo. O personagem fica guardado para uma eventual volta. */
    @Transactional
    public WorldCommandResult leave(Player player, UUID commandId, String worldId) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            return duplicate(previous.get(), commandId, player, WorldCommand.LEAVE_WORLD, worldId, null);
        }

        Account account = lockAccount(player);
        World world = worlds.findByIdForUpdate(worldId)
                .orElseThrow(() -> new ResourceNotFoundException("Mundo não encontrado: " + worldId));
        if (!worldId.equals(account.getActiveWorldId())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_IN_WORLD, "Você não está neste mundo");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow().leave(now);
        account.leaveWorld();
        world.touch(now);
        commands.save(new WorldCommand(commandId, player.id(), WorldCommand.LEAVE_WORLD, worldId, null, now));
        eventLog.record(worldId, WorldEvent.PLAYER_LEFT, player.id(), commandId, now, Map.of());
        events.publishEvent(new WorldChanged(worldId));
        return new WorldCommandResult(commandId, WorldCommandResult.Status.APPLIED, view(world, now));
    }

    @Transactional(readOnly = true)
    public List<WorldView> list(WorldStatus status) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<World> found = status == null
                ? worlds.findAllByOrderByCreatedAtDesc()
                : worlds.findByStatusOrderByCreatedAtDesc(status);
        return found.stream().map(world -> view(world, now)).toList();
    }

    @Transactional(readOnly = true)
    public WorldView get(String worldId) {
        return view(require(worldId), OffsetDateTime.now(clock));
    }

    @Transactional(readOnly = true)
    public WorldMapView map(String worldId) {
        return mapOf(require(worldId));
    }

    @Transactional(readOnly = true)
    public ProvinceView province(String worldId, String provinceId) {
        World world = require(worldId);
        WorldProvince province = provinces.findById(new WorldKey(worldId, provinceId))
                .orElseThrow(() -> new ResourceNotFoundException("Província não encontrada: " + provinceId));
        ScenarioFile.Province definition = scenarios.get(world.getScenarioId()).province(provinceId).orElseThrow();
        WorldCountry country = countries.findById(
                new WorldKey(worldId, province.getCountryId())).orElseThrow();
        long here = players.findActive(worldId).stream()
                .filter(p -> p.getLocationProvinceId().equals(provinceId))
                .count();
        List<ProvinceView.Deposit> deposits = definition.deposits() == null ? List.of()
                : definition.deposits().stream()
                        .map(d -> new ProvinceView.Deposit(d.resource().name(), d.abundance().name()))
                        .toList();
        return new ProvinceView(provinceId, definition.name(), country.getId(), country.getName(),
                definition.terrain(), Boolean.TRUE.equals(definition.coastal()), deposits, (int) here);
    }

    /** Estado do próprio jogador; só para quem está ativo no mundo. */
    @Transactional(readOnly = true)
    public PlayerView me(Player player, String worldId) {
        World world = require(worldId);
        WorldPlayer me = requireActive(player, worldId);
        Map<String, String> countryNames = countries.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldCountry::getId, WorldCountry::getName));
        String locationName = scenarios.get(world.getScenarioId()).province(me.getLocationProvinceId())
                .map(ScenarioFile.Province::name).orElse(me.getLocationProvinceId());
        return new PlayerView(
                worldId,
                me.getAccountId(),
                player.name(),
                me.getLevel(),
                me.getXp(),
                me.getHp(),
                rules.world().maxHp(),
                me.getMoney(),
                me.getDiamonds(),
                me.getPills(),
                new PlayerView.Place(me.getCitizenshipCountryId(), countryNames.get(me.getCitizenshipCountryId())),
                new PlayerView.Place(me.getLocationProvinceId(), locationName),
                me.getJoinedAt());
    }

    /** Log de eventos do mundo, em ordem. É público e nunca contém tokens. */
    @Transactional(readOnly = true)
    public List<WorldEventView> events(String worldId) {
        require(worldId);
        return eventRepository.findByWorldIdOrderBySeqAsc(worldId).stream()
                .map(event -> new WorldEventView(
                        event.getSeq(),
                        event.getEventType(),
                        event.getAccountId(),
                        event.getAccountId() == null ? null : nameOf(event.getAccountId()),
                        event.getCommandId(),
                        event.getOccurredAt(),
                        readJson(event.getData())))
                .toList();
    }

    /** Mundo + mapa para um jogador ativo (canal em tempo real). */
    @Transactional(readOnly = true)
    public WorldSnapshot snapshotFor(Player player, String worldId) {
        World world = require(worldId);
        requireActive(player, worldId);
        return new WorldSnapshot(view(world, OffsetDateTime.now(clock)), mapOf(world));
    }

    /**
     * Mundo + mapa para difusão. Roda em transação nova porque é chamada
     * depois do commit da transação que alterou o mundo.
     */
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public WorldSnapshot snapshot(String worldId) {
        World world = require(worldId);
        return new WorldSnapshot(view(world, OffsetDateTime.now(clock)), mapOf(world));
    }

    /** Conta do jogador e o mundo ativo dela. */
    @Transactional(readOnly = true)
    public AccountView account(Player player) {
        String activeWorldId = accounts.findById(player.id()).map(Account::getActiveWorldId).orElse(null);
        return new AccountView(player.id(), player.name(), activeWorldId);
    }

    /**
     * Bloqueia a conta, criando-a na primeira vez. Por enquanto as contas são
     * os jogadores de teste (Docs/03, seção 9).
     */
    private Account lockAccount(Player player) {
        Optional<Account> existing = accounts.findByIdForUpdate(player.id());
        if (existing.isPresent()) {
            existing.get().rename(player.name());
            return existing.get();
        }
        Account created = accounts.saveAndFlush(new Account(player.id(), player.name(), OffsetDateTime.now(clock)));
        return accounts.findByIdForUpdate(created.getId()).orElseThrow();
    }

    private WorldPlayer requireActive(Player player, String worldId) {
        return players.findById(new WorldPlayerKey(worldId, player.id()))
                .filter(WorldPlayer::isActive)
                .orElseThrow(() -> new WorldRuleException(WorldRuleException.Reason.NOT_IN_WORLD,
                        "Você não está neste mundo"));
    }

    private World require(String worldId) {
        return worlds.findById(worldId)
                .orElseThrow(() -> new ResourceNotFoundException("Mundo não encontrado: " + worldId));
    }

    /** Primeira província do país, na ordem do cenário. */
    private String firstProvinceOf(World world, String countryId) {
        List<String> owned = provinces.findByWorldId(world.getId()).stream()
                .filter(p -> p.getCountryId().equals(countryId))
                .map(WorldProvince::getId)
                .toList();
        return scenarios.get(world.getScenarioId()).file().provinces().stream()
                .map(ScenarioFile.Province::id)
                .filter(owned::contains)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("País sem províncias: " + countryId));
    }

    private WorldMapView mapOf(World world) {
        Map<String, WorldProvince> byId = provinces.findByWorldId(world.getId()).stream()
                .collect(Collectors.toMap(WorldProvince::getId, Function.identity()));
        LoadedScenario scenario = scenarios.get(world.getScenarioId());
        List<WorldMapView.Province> mapProvinces = scenario.file().provinces().stream()
                .map(ScenarioFile.Province::id)
                .filter(byId::containsKey)
                .map(id -> new WorldMapView.Province(id, byId.get(id).getCountryId()))
                .toList();
        List<WorldMapView.Country> mapCountries = orderedCountries(world, scenario).stream()
                .map(c -> new WorldMapView.Country(c.getId(), c.getName()))
                .toList();
        return new WorldMapView(world.getId(), world.getScenarioId(), mapCountries, mapProvinces);
    }

    private WorldView view(World world, OffsetDateTime now) {
        LoadedScenario scenario = scenarios.get(world.getScenarioId());
        List<WorldPlayer> active = players.findActive(world.getId());
        Map<String, Long> playersByCountry = active.stream()
                .collect(Collectors.groupingBy(WorldPlayer::getCitizenshipCountryId, Collectors.counting()));
        Map<String, Long> provincesByCountry = provinces.findByWorldId(world.getId()).stream()
                .collect(Collectors.groupingBy(WorldProvince::getCountryId, Collectors.counting()));
        List<WorldView.Country> countryViews = orderedCountries(world, scenario).stream()
                .map(c -> new WorldView.Country(c.getId(), c.getName(),
                        playersByCountry.getOrDefault(c.getId(), 0L).intValue(),
                        provincesByCountry.getOrDefault(c.getId(), 0L).intValue()))
                .toList();
        return new WorldView(
                world.getId(),
                world.getName(),
                world.getScenarioId(),
                world.getStatus().name(),
                world.acceptsPlayersAt(now),
                active.size(),
                world.getMaxPlayers(),
                world.dayAt(now),
                world.getSeasonDays(),
                world.getOpensAt(),
                world.getRegistrationEndsAt(),
                world.getEndsAt(),
                world.getCreatedBy(),
                countryViews);
    }

    /** Países na ordem dos estados do cenário, para respostas estáveis. */
    private List<WorldCountry> orderedCountries(World world, LoadedScenario scenario) {
        Map<String, WorldCountry> byId = countries.findByWorldId(world.getId()).stream()
                .collect(Collectors.toMap(WorldCountry::getId, Function.identity()));
        return scenario.file().states().stream()
                .map(ScenarioFile.State::id)
                .filter(byId::containsKey)
                .map(byId::get)
                .toList();
    }

    private WorldCommandResult duplicate(
            WorldCommand previous, UUID commandId, Player player, String type, String worldId, String countryId) {
        if (!previous.sameIntent(player.id(), type, worldId, countryId)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        World world = require(previous.getWorldId());
        return new WorldCommandResult(commandId, WorldCommandResult.Status.DUPLICATE,
                view(world, OffsetDateTime.now(clock)));
    }

    private String nameOf(String accountId) {
        return directory.findById(accountId).map(Player::name)
                .or(() -> accounts.findById(accountId).map(Account::getName))
                .orElse(accountId);
    }

    private JsonNode readJson(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Evento com dados inválidos", exception);
        }
    }
}
