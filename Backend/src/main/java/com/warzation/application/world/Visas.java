package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.politics.CabinetRole;
import com.warzation.domain.politics.Visa;
import com.warzation.domain.politics.VisaRepository;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vistos (Docs/01, seção 8.8): o estrangeiro pede, o chefe de Estado ou o
 * Ministro das Relações Exteriores aprova, recusa ou revoga. O visto não
 * vence; o jogador tem no máximo 3 aprovados, e o 4º derruba o mais antigo.
 */
@Service
public class Visas {

    public enum Decision { APROVAR, RECUSAR, REVOGAR }

    public record Holder(String accountId, String name, String citizenship, OffsetDateTime at) {
    }

    public record VisasView(String countryId, String countryName, boolean bordersClosed,
            /** Situação do meu visto para este país; nulo se nunca pedi. */
            Visa.Status myVisa, boolean canRequest, boolean canDecide,
            /** Só para quem decide. */
            List<Holder> pending, List<Holder> approved) {
    }

    public record VisaResult(UUID commandId, WorldCommandResult.Status status, VisasView visas) {
    }

    private final VisaRepository visas;
    private final WorldCountryRepository countries;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final Offices offices;
    private final PlayerService playerService;
    private final ElectionService electionService;
    private final WorldEventLog eventLog;
    private final GameRules rules;
    private final Clock clock;

    public Visas(VisaRepository visas, WorldCountryRepository countries, WorldPlayerRepository players,
            AccountRepository accounts, WorldCommandRepository commands, Offices offices,
            PlayerService playerService, ElectionService electionService, WorldEventLog eventLog, GameRules rules,
            Clock clock) {
        this.visas = visas;
        this.countries = countries;
        this.players = players;
        this.accounts = accounts;
        this.commands = commands;
        this.offices = offices;
        this.playerService = playerService;
        this.electionService = electionService;
        this.eventLog = eventLog;
        this.rules = rules;
        this.clock = clock;
    }

    @Transactional
    public VisasView view(Player viewer, String worldId, String countryId) {
        World world = playerService.require(worldId);
        WorldCountry country = electionService.lockCountry(world, countryId, OffsetDateTime.now(clock));
        return view(worldId, country, viewer.id());
    }

    @Transactional
    public VisaResult request(Player player, UUID commandId, String worldId, String countryId) {
        String argument = countryId + ":PEDIR";
        Optional<VisaResult> duplicate = duplicate(player, commandId, worldId, countryId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        WorldPlayer me = active(worldId, player.id());
        if (me.getCitizenshipCountryId().equals(countryId)) {
            throw new WorldRuleException(WorldRuleException.Reason.VISA_STATE, "Cidadão não precisa de visto");
        }
        Optional<Visa> existing = visas.findById(new Visa.Key(worldId, countryId, player.id()));
        if (existing.isPresent() && (existing.get().getStatus() == Visa.Status.PENDENTE
                || existing.get().getStatus() == Visa.Status.APROVADO)) {
            throw new WorldRuleException(WorldRuleException.Reason.VISA_STATE,
                    existing.get().getStatus() == Visa.Status.PENDENTE ? "Seu pedido já está em análise"
                            : "Você já tem visto para este país");
        }
        existing.ifPresentOrElse(visa -> visa.request(now),
                () -> visas.save(new Visa(worldId, countryId, player.id(), now)));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.VISA, worldId, argument, now));
        return new VisaResult(commandId, WorldCommandResult.Status.APPLIED, view(worldId, country, player.id()));
    }

    @Transactional
    public VisaResult decide(Player player, UUID commandId, String worldId, String countryId, String accountId,
            Decision decision) {
        String argument = countryId + ":" + accountId + ":" + decision;
        Optional<VisaResult> duplicate = duplicate(player, commandId, worldId, countryId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        active(worldId, player.id());
        if (!offices.headOr(worldId, countryId, player.id(), CabinetRole.RELACOES_EXTERIORES)) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_FOREIGN_MINISTER,
                    "Só o chefe de Estado e o Ministro das Relações Exteriores decidem vistos");
        }
        Visa visa = visas.findById(new Visa.Key(worldId, countryId, accountId))
                .orElseThrow(() -> new WorldRuleException(WorldRuleException.Reason.VISA_STATE,
                        "Este jogador não pediu visto"));
        Visa.Status expected = decision == Decision.REVOGAR ? Visa.Status.APROVADO : Visa.Status.PENDENTE;
        if (visa.getStatus() != expected) {
            throw new WorldRuleException(WorldRuleException.Reason.VISA_STATE,
                    decision == Decision.REVOGAR ? "Só se revoga visto aprovado" : "O pedido não está em análise");
        }
        switch (decision) {
            case APROVAR -> {
                List<Visa> held = visas.findByWorldIdAndAccountIdAndStatusOrderByDecidedAt(worldId, accountId,
                        Visa.Status.APROVADO);
                int max = rules.politics().visaMaxApproved();
                for (int i = 0; i <= held.size() - max; i++) {
                    held.get(i).decide(Visa.Status.SUBSTITUIDO, null, now);
                }
                visa.decide(Visa.Status.APROVADO, player.id(), now);
            }
            case RECUSAR -> visa.decide(Visa.Status.RECUSADO, player.id(), now);
            case REVOGAR -> visa.decide(Visa.Status.REVOGADO, player.id(), now);
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.VISA, worldId, argument, now));
        eventLog.record(worldId, WorldEvent.VISA_DECIDED, player.id(), commandId, now, Map.of(
                "countryId", countryId, "accountId", accountId, "decision", decision.name()));
        return new VisaResult(commandId, WorldCommandResult.Status.APPLIED, view(worldId, country, player.id()));
    }

    private VisasView view(String worldId, WorldCountry country, String viewerId) {
        Visa mine = visas.findById(new Visa.Key(worldId, country.getId(), viewerId)).orElse(null);
        boolean citizen = players.findById(new WorldPlayerKey(worldId, viewerId))
                .map(p -> country.getId().equals(p.getCitizenshipCountryId())).orElse(false);
        boolean canDecide = offices.headOr(worldId, country.getId(), viewerId, CabinetRole.RELACOES_EXTERIORES);
        List<Holder> pending = List.of();
        List<Holder> approved = List.of();
        if (canDecide) {
            List<Visa> all = visas.findByWorldIdAndCountryIdAndStatusInOrderByRequestedAt(worldId, country.getId(),
                    List.of(Visa.Status.PENDENTE, Visa.Status.APROVADO));
            List<String> ids = all.stream().map(Visa::getAccountId).toList();
            Map<String, String> names = accounts.findAllById(ids).stream()
                    .collect(Collectors.toMap(Account::getId, Account::getName));
            Map<String, String> countryNames = countries.findByWorldId(worldId).stream()
                    .collect(Collectors.toMap(WorldCountry::getId, WorldCountry::getName));
            Map<String, WorldPlayer> holders = players.findAllById(ids.stream()
                    .map(id -> new WorldPlayerKey(worldId, id)).toList()).stream()
                    .collect(Collectors.toMap(WorldPlayer::getAccountId, Function.identity()));
            Function<Visa, Holder> holder = v -> new Holder(v.getAccountId(), names.get(v.getAccountId()),
                    Optional.ofNullable(holders.get(v.getAccountId()))
                            .map(p -> countryNames.get(p.getCitizenshipCountryId())).orElse(null),
                    v.getStatus() == Visa.Status.APROVADO ? v.getDecidedAt() : v.getRequestedAt());
            pending = new ArrayList<>(all.stream().filter(v -> v.getStatus() == Visa.Status.PENDENTE)
                    .map(holder).toList());
            approved = new ArrayList<>(all.stream().filter(v -> v.getStatus() == Visa.Status.APROVADO)
                    .map(holder).toList());
        }
        Visa.Status status = mine == null ? null : mine.getStatus();
        boolean canRequest = !citizen && status != Visa.Status.PENDENTE && status != Visa.Status.APROVADO;
        return new VisasView(country.getId(), country.getName(), country.isBordersClosed(), status, canRequest,
                canDecide, pending, approved);
    }

    private WorldPlayer active(String worldId, String accountId) {
        return players.findById(new WorldPlayerKey(worldId, accountId)).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    private Optional<VisaResult> duplicate(Player player, UUID commandId, String worldId, String countryId,
            String argument) {
        return commands.findById(commandId).map(previous -> {
            if (!previous.sameAction(player.id(), WorldCommand.VISA, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            World world = playerService.require(worldId);
            WorldCountry country = countries.findById(new WorldKey(worldId, countryId)).orElseThrow();
            return new VisaResult(commandId, WorldCommandResult.Status.DUPLICATE,
                    view(world.getId(), country, player.id()));
        });
    }
}
