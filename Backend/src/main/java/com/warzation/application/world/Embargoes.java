package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.player.Player;
import com.warzation.domain.politics.CabinetRole;
import com.warzation.domain.politics.Embargo;
import com.warzation.domain.politics.EmbargoRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Embargo (Docs/01, seção 5.4, regra passada pelo usuário): o chefe de
 * Estado ou o Ministro das Relações Exteriores impõe a outro país, na aba de
 * diplomacia; os cidadãos do embargado não compram os anúncios do mercado
 * feitos por cidadãos de quem impôs. Só quem impôs tira.
 */
@Service
public class Embargoes {

    public enum Action { IMPOR, TIRAR }

    public record Item(String countryId, String countryName, OffsetDateTime since) {
    }

    public record Option(String countryId, String countryName) {
    }

    public record EmbargoesView(String countryId, String countryName,
            /** Países que este embarga. */
            List<Item> imposed,
            /** Países que embargam este. */
            List<Item> received,
            /** Quem pode impor e tirar: chefe de Estado e Relações Exteriores. */
            boolean canManage,
            /** Países que ainda podem ser embargados; vazio para quem não decide. */
            List<Option> targets) {
    }

    public record EmbargoResult(WorldCommandResult.Status status, EmbargoesView embargoes) {
    }

    private final EmbargoRepository embargoes;
    private final WorldCountryRepository countries;
    private final WorldPlayerRepository players;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final ElectionService electionService;
    private final PlayerService playerService;
    private final Offices offices;
    private final Clock clock;

    public Embargoes(EmbargoRepository embargoes, WorldCountryRepository countries, WorldPlayerRepository players,
            WorldCommandRepository commands, WorldEventLog eventLog, ElectionService electionService,
            PlayerService playerService, Offices offices, Clock clock) {
        this.embargoes = embargoes;
        this.countries = countries;
        this.players = players;
        this.commands = commands;
        this.eventLog = eventLog;
        this.electionService = electionService;
        this.playerService = playerService;
        this.offices = offices;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public EmbargoesView view(Player player, String worldId, String countryId) {
        playerService.require(worldId);
        active(worldId, player.id());
        WorldCountry country = countries.findById(new WorldKey(worldId, countryId))
                .orElseThrow(() -> refused("País não encontrado"));
        return view(worldId, country, player.id());
    }

    @Transactional
    public EmbargoResult act(Player player, UUID commandId, String worldId, String countryId, String targetId,
            Action action) {
        String argument = countryId + ":" + targetId + ":" + action;
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.EMBARGO, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            WorldCountry country = countries.findById(new WorldKey(worldId, countryId)).orElseThrow();
            return new EmbargoResult(WorldCommandResult.Status.DUPLICATE, view(worldId, country, player.id()));
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        active(worldId, player.id());
        if (!offices.headOr(worldId, countryId, player.id(), CabinetRole.RELACOES_EXTERIORES)) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_FOREIGN_MINISTER,
                    "Só o chefe de Estado e o Ministro das Relações Exteriores impõem e tiram embargo");
        }
        Embargo.Key key = new Embargo.Key(worldId, countryId, targetId);
        if (action == Action.IMPOR) {
            WorldCountry target = countries.findById(new WorldKey(worldId, targetId))
                    .filter(c -> !c.isExtinct())
                    .orElseThrow(() -> refused("País não encontrado"));
            if (target.getId().equals(countryId)) {
                throw refused("Um país não embarga a si mesmo");
            }
            if (embargoes.existsById(key)) {
                throw refused("Este país já está embargado");
            }
            embargoes.save(new Embargo(worldId, countryId, targetId, player.id(), now));
        } else {
            Embargo embargo = embargoes.findById(key).orElseThrow(() -> refused("Este país não está embargado"));
            embargoes.delete(embargo);
        }
        eventLog.record(worldId, action == Action.IMPOR ? WorldEvent.EMBARGO_IMPOSED : WorldEvent.EMBARGO_LIFTED,
                player.id(), commandId, now, Map.of("countryId", countryId, "targetCountryId", targetId));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.EMBARGO, worldId, argument, now));
        embargoes.flush();
        return new EmbargoResult(WorldCommandResult.Status.APPLIED, view(worldId, country, player.id()));
    }

    private EmbargoesView view(String worldId, WorldCountry country, String viewerId) {
        Map<String, WorldCountry> all = countries.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldCountry::getId, Function.identity()));
        Function<String, String> name = id -> Optional.ofNullable(all.get(id)).map(WorldCountry::getName).orElse(id);
        List<Embargo> imposed = embargoes.findByWorldIdAndCountryIdOrderByImposedAt(worldId, country.getId());
        List<Item> out = imposed.stream()
                .map(e -> new Item(e.getTargetCountryId(), name.apply(e.getTargetCountryId()), e.getImposedAt()))
                .toList();
        List<Item> in = embargoes.findByWorldIdAndTargetCountryIdOrderByImposedAt(worldId, country.getId()).stream()
                .map(e -> new Item(e.getCountryId(), name.apply(e.getCountryId()), e.getImposedAt())).toList();
        boolean canManage = offices.headOr(worldId, country.getId(), viewerId, CabinetRole.RELACOES_EXTERIORES);
        List<Option> targets = !canManage ? List.of() : all.values().stream()
                .filter(c -> !c.isExtinct() && !c.getId().equals(country.getId()))
                .filter(c -> imposed.stream().noneMatch(e -> e.getTargetCountryId().equals(c.getId())))
                .sorted(Comparator.comparing(WorldCountry::getName))
                .map(c -> new Option(c.getId(), c.getName())).toList();
        return new EmbargoesView(country.getId(), country.getName(), out, in, canManage, targets);
    }

    private WorldPlayer active(String worldId, String accountId) {
        return players.findById(new WorldPlayerKey(worldId, accountId)).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    private static WorldRuleException refused(String message) {
        return new WorldRuleException(WorldRuleException.Reason.EMBARGO_NOT_ALLOWED, message);
    }
}
