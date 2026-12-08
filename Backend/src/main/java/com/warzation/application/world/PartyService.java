package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.politics.ElectionRepository;
import com.warzation.domain.politics.ParliamentSeat;
import com.warzation.domain.politics.ParliamentSeatRepository;
import com.warzation.domain.politics.Party;
import com.warzation.domain.politics.PartyBuilding;
import com.warzation.domain.politics.PartyLedgerEntry;
import com.warzation.domain.politics.PartyLedgerRepository;
import com.warzation.domain.politics.PartyRepository;
import com.warzation.domain.politics.PartyRole;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Partidos políticos (Docs/01, seção 8.2): fundar, entrar, pedidos, cargos,
 * caixa e dissolução.
 *
 * <p>Ordem de bloqueio dos comandos de partido: o partido primeiro, depois os
 * jogadores envolvidos em ordem de id. Fundar bloqueia só o fundador.
 */
@Service
public class PartyService {

    private static final Pattern ACRONYM = Pattern.compile("^[A-Z0-9]+$");
    /** Cargos com salário: todos menos o líder. */
    static final List<PartyRole> PAID_ROLES = List.of(PartyRole.VICE, PartyRole.PORTA_VOZ, PartyRole.SECRETARIO,
            PartyRole.MEMBRO);

    private final PartyRepository parties;
    private final PartyLedgerRepository ledger;
    private final WorldPlayerRepository players;
    private final WorldProvinceRepository provinces;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final PartyElite elite;
    private final ElectionService electionService;
    private final ElectionRepository elections;
    private final ParliamentSeatRepository seats;
    private final GameRules rules;
    private final Clock clock;

    public PartyService(
            PartyRepository parties,
            PartyLedgerRepository ledger,
            WorldPlayerRepository players,
            WorldProvinceRepository provinces,
            AccountRepository accounts,
            WorldCommandRepository commands,
            WorldEventLog eventLog,
            PlayerService playerService,
            PartyElite elite,
            ElectionService electionService,
            ElectionRepository elections,
            ParliamentSeatRepository seats,
            GameRules rules,
            Clock clock) {
        this.parties = parties;
        this.ledger = ledger;
        this.players = players;
        this.provinces = provinces;
        this.accounts = accounts;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.elite = elite;
        this.electionService = electionService;
        this.elections = elections;
        this.seats = seats;
        this.rules = rules;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ leitura

    /** Partidos ativos do mundo; com {@code countryId}, só os desse país. */
    @Transactional(readOnly = true)
    public List<PartyView.Summary> list(String worldId, String countryId) {
        playerService.require(worldId);
        Map<String, String> owners = owners(worldId);
        List<PartyView.Summary> result = new ArrayList<>();
        for (Party party : parties.findActive(worldId)) {
            String country = owners.get(party.getHqProvinceId());
            if (countryId != null && !countryId.equals(country)) {
                continue;
            }
            List<WorldPlayer> members = players.findByPartyIdOrderByPartyJoinedAt(party.getId());
            String leaderName = members.stream()
                    .filter(m -> m.getPartyRole() == PartyRole.LIDER)
                    .findFirst()
                    .map(m -> names(List.of(m.getAccountId())).get(m.getAccountId()))
                    .orElse(null);
            result.add(new PartyView.Summary(party.getId(), party.getName(), party.getAcronym(), party.getIdeology(),
                    party.isOpenAccess(), party.getHqProvinceId(), country,
                    (int) members.stream().filter(WorldPlayer::isActive).count(), leaderName));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public PartyView view(Player viewer, String worldId, String partyId) {
        playerService.require(worldId);
        Party party = parties.findByWorldIdAndId(worldId, partyId).orElseThrow(() -> notFound(partyId));
        return view(party, viewer.id());
    }

    // ------------------------------------------------------------- comandos

    /** Funda um partido na província onde o jogador está, que vira a sede. */
    @Transactional
    public PartyCommandResult found(Player player, UUID commandId, String worldId, String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.FOUND_PARTY, worldId,
                name, null);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        GameRulesFile.Politics politics = rules.politics();
        if (name.length() < politics.partyNameMin() || name.length() > politics.partyNameMax()) {
            throw new InvalidCommandException("Comando inválido", Map.of("name",
                    "de " + politics.partyNameMin() + " a " + politics.partyNameMax() + " caracteres"));
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);

        if (me.getLevel() < politics.partyFoundLevel()) {
            throw new WorldRuleException(WorldRuleException.Reason.LEVEL_REQUIRED,
                    "Fundar partido exige nível " + politics.partyFoundLevel() + "; você está no " + me.getLevel());
        }
        requireNoParty(me);
        if (me.isTravelingAt(now)) {
            throw new WorldRuleException(WorldRuleException.Reason.TRAVELING,
                    "A sede é a província onde você está; espere a viagem terminar");
        }
        if (parties.existsByWorldIdAndNameKey(worldId, Party.keyOf(name))) {
            throw new WorldRuleException(WorldRuleException.Reason.PARTY_NAME_TAKEN,
                    "Já existe um partido chamado " + name);
        }
        Party party = parties.saveAndFlush(new Party(UUID.randomUUID().toString(), worldId, name,
                me.getLocationProvinceId(), now));
        me.joinParty(party.getId(), PartyRole.LIDER, now);

        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.FOUND_PARTY, worldId, name, now));
        eventLog.record(worldId, WorldEvent.PARTY_FOUNDED, player.id(), commandId, now, Map.of(
                "partyId", party.getId(), "name", name, "hqProvinceId", party.getHqProvinceId()));
        return result(commandId, party, world, player, me, now);
    }

    /** Entra num partido aberto, ou pede entrada num fechado. */
    @Transactional
    public PartyCommandResult join(Player player, UUID commandId, String worldId, String partyId) {
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.JOIN_PARTY, worldId,
                partyId, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        requireNoParty(me);
        if (me.getPartyRequestId() != null) {
            throw new WorldRuleException(WorldRuleException.Reason.PARTY_REQUEST_PENDING,
                    "Você já tem um pedido de entrada pendente; cancele antes de pedir outro");
        }
        if (party.isOpenAccess()) {
            me.joinParty(party.getId(), PartyRole.MEMBRO, now);
            eventLog.record(worldId, WorldEvent.PARTY_JOINED, player.id(), commandId, now,
                    Map.of("partyId", partyId));
        } else {
            me.requestParty(party.getId(), now);
            eventLog.record(worldId, WorldEvent.PARTY_REQUESTED, player.id(), commandId, now,
                    Map.of("partyId", partyId));
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.JOIN_PARTY, worldId, partyId, now));
        return result(commandId, party, world, player, me, now);
    }

    /** Aprova ou recusa um pedido de entrada (líder, vice ou secretário). */
    @Transactional
    public PartyCommandResult answer(Player player, UUID commandId, String worldId, String partyId,
            String accountId, boolean approve) {
        String argument = partyId + ":" + accountId + ":" + approve;
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.ANSWER_PARTY_REQUEST,
                worldId, argument, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        Map<String, WorldPlayer> locked = lockPlayers(worldId, player.id(), accountId);
        WorldPlayer me = active(locked.get(player.id()));
        WorldPlayer target = locked.get(accountId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (!roleIn(me, party).handlesRequests()) {
            throw roleRequired("Só o líder, o vice ou um secretário de organização respondem pedidos");
        }
        if (target == null || !partyId.equals(target.getPartyRequestId())) {
            throw new WorldRuleException(WorldRuleException.Reason.NO_PARTY_REQUEST,
                    "Não há pedido pendente desse jogador");
        }
        if (approve) {
            target.joinParty(partyId, PartyRole.MEMBRO, now);
        } else {
            target.clearPartyRequest();
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.ANSWER_PARTY_REQUEST, worldId,
                argument, now));
        eventLog.record(worldId, WorldEvent.PARTY_REQUEST_ANSWERED, player.id(), commandId, now, Map.of(
                "partyId", partyId, "accountId", accountId, "approved", approve));
        return result(commandId, party, world, player, me, now);
    }

    /** Sai do partido, ou cancela o pedido pendente para ele. O líder não sai. */
    @Transactional
    public PartyCommandResult leave(Player player, UUID commandId, String worldId, String partyId) {
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.LEAVE_PARTY, worldId,
                partyId, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (partyId.equals(me.getPartyRequestId())) {
            me.clearPartyRequest();
        } else {
            if (roleIn(me, party) == PartyRole.LIDER) {
                throw new WorldRuleException(WorldRuleException.Reason.LEADER_CANNOT_LEAVE,
                        "O líder não sai: passe a liderança ou dissolva o partido");
            }
            me.leaveParty();
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.LEAVE_PARTY, worldId, partyId, now));
        eventLog.record(worldId, WorldEvent.PARTY_LEFT, player.id(), commandId, now, Map.of("partyId", partyId));
        return result(commandId, party, world, player, me, now);
    }

    /** Expulsa um membro: o líder expulsa qualquer um; o vice, só quem não tem cargo. */
    @Transactional
    public PartyCommandResult kick(Player player, UUID commandId, String worldId, String partyId,
            String accountId) {
        String argument = partyId + ":" + accountId;
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.KICK_FROM_PARTY, worldId,
                argument, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        Map<String, WorldPlayer> locked = lockPlayers(worldId, player.id(), accountId);
        WorldPlayer me = active(locked.get(player.id()));
        WorldPlayer target = locked.get(accountId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        PartyRole role = roleIn(me, party);
        PartyRole targetRole = target == null ? null : memberRole(target, party);
        if (targetRole == null) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_IN_PARTY, "Esse jogador não é do partido");
        }
        boolean allowed = (role == PartyRole.LIDER && targetRole != PartyRole.LIDER)
                || (role == PartyRole.VICE && targetRole == PartyRole.MEMBRO);
        if (!allowed) {
            throw roleRequired("O líder expulsa qualquer membro; o vice, só membros sem cargo");
        }
        target.leaveParty();
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.KICK_FROM_PARTY, worldId, argument,
                now));
        eventLog.record(worldId, WorldEvent.PARTY_KICKED, player.id(), commandId, now, Map.of(
                "partyId", partyId, "accountId", accountId));
        return result(commandId, party, world, player, me, now);
    }

    /**
     * Dá ou retira um cargo (só o líder). {@code MEMBRO} retira o cargo; quem
     * tem cargo pode renunciar pedindo {@code MEMBRO} para si mesmo.
     */
    @Transactional
    public PartyCommandResult setRole(Player player, UUID commandId, String worldId, String partyId,
            String accountId, PartyRole newRole) {
        String argument = partyId + ":" + accountId + ":" + newRole;
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.SET_PARTY_ROLE, worldId,
                argument, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        if (newRole == PartyRole.LIDER) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("role", "a liderança passa pela transferência"));
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        Map<String, WorldPlayer> locked = lockPlayers(worldId, player.id(), accountId);
        WorldPlayer me = active(locked.get(player.id()));
        WorldPlayer target = locked.get(accountId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        PartyRole role = roleIn(me, party);
        boolean resigning = me == target && newRole == PartyRole.MEMBRO && role != PartyRole.LIDER;
        if (!resigning && role != PartyRole.LIDER) {
            throw roleRequired("Só o líder nomeia e destitui");
        }
        PartyRole targetRole = target == null ? null : memberRole(target, party);
        if (targetRole == null) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_IN_PARTY, "Esse jogador não é do partido");
        }
        if (targetRole == PartyRole.LIDER) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("accountId", "o líder não muda de cargo; passe a liderança"));
        }
        if (newRole != PartyRole.MEMBRO && targetRole != newRole) {
            if (targetRole != PartyRole.MEMBRO) {
                throw new WorldRuleException(WorldRuleException.Reason.PARTY_ROLE_TAKEN,
                        "Esse jogador já é " + targetRole + "; retire o cargo antes");
            }
            long occupied = players.findByPartyIdOrderByPartyJoinedAt(partyId).stream()
                    .filter(m -> m.getPartyRole() == newRole)
                    .count();
            if (occupied >= newRole.seats()) {
                throw new WorldRuleException(WorldRuleException.Reason.PARTY_ROLE_FULL,
                        newRole + " já tem " + occupied + " ocupante(s)");
            }
        }
        target.setPartyRole(newRole);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.SET_PARTY_ROLE, worldId, argument,
                now));
        eventLog.record(worldId, WorldEvent.PARTY_ROLE_SET, player.id(), commandId, now, Map.of(
                "partyId", partyId, "accountId", accountId, "role", newRole.name()));
        return result(commandId, party, world, player, me, now);
    }

    /** Passa a liderança a outro membro (irreversível); o antigo líder vira membro. */
    @Transactional
    public PartyCommandResult transferLeadership(Player player, UUID commandId, String worldId, String partyId,
            String accountId) {
        String argument = partyId + ":" + accountId;
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.TRANSFER_PARTY, worldId,
                argument, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        Map<String, WorldPlayer> locked = lockPlayers(worldId, player.id(), accountId);
        WorldPlayer me = active(locked.get(player.id()));
        WorldPlayer target = locked.get(accountId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (roleIn(me, party) != PartyRole.LIDER) {
            throw roleRequired("Só o líder passa a liderança");
        }
        if (target == null || target == me || memberRole(target, party) == null || !target.isActive()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_IN_PARTY,
                    "A liderança só passa a outro membro ativo do partido");
        }
        target.setPartyRole(PartyRole.LIDER);
        me.setPartyRole(PartyRole.MEMBRO);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.TRANSFER_PARTY, worldId, argument,
                now));
        eventLog.record(worldId, WorldEvent.PARTY_TRANSFERRED, player.id(), commandId, now, Map.of(
                "partyId", partyId, "accountId", accountId));
        return result(commandId, party, world, player, me, now);
    }

    /**
     * Configura acesso, sigla, manifesto e ideologia (líder). O porta-voz só
     * muda o manifesto.
     */
    @Transactional
    public PartyCommandResult configure(Player player, UUID commandId, String worldId, String partyId,
            boolean openAccess, String rawAcronym, String rawManifesto, String rawIdeology) {
        String acronym = blankToNull(rawAcronym);
        String manifesto = blankToNull(rawManifesto);
        String ideology = blankToNull(rawIdeology);
        String argument = partyId + ":" + Objects.hash(openAccess, acronym, manifesto, ideology);
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.CONFIGURE_PARTY, worldId,
                argument, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        GameRulesFile.Politics politics = rules.politics();
        Map<String, String> problems = new LinkedHashMap<>();
        if (acronym != null
                && (acronym.length() > politics.partyAcronymMax() || !ACRONYM.matcher(acronym).matches())) {
            problems.put("acronym", "até " + politics.partyAcronymMax() + " caracteres, só A-Z e 0-9");
        }
        if (manifesto != null && manifesto.length() > politics.partyManifestoMax()) {
            problems.put("manifesto", "até " + politics.partyManifestoMax() + " caracteres");
        }
        if (ideology != null && !politics.ideologies().contains(ideology)) {
            problems.put("ideology", "uma de " + politics.ideologies());
        }
        if (!problems.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", problems);
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        PartyRole role = roleIn(me, party);
        if (role == PartyRole.LIDER) {
            party.configure(openAccess, acronym, manifesto, ideology);
        } else if (role == PartyRole.PORTA_VOZ && openAccess == party.isOpenAccess()
                && Objects.equals(acronym, party.getAcronym()) && Objects.equals(ideology, party.getIdeology())) {
            party.setManifesto(manifesto);
        } else {
            throw roleRequired("Só o líder configura o partido; o porta-voz muda só o manifesto");
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.CONFIGURE_PARTY, worldId, argument,
                now));
        eventLog.record(worldId, WorldEvent.PARTY_CONFIGURED, player.id(), commandId, now,
                Map.of("partyId", partyId));
        return result(commandId, party, world, player, me, now);
    }

    /**
     * Define o salário diário por pessoa de cada cargo (só o líder; o líder
     * não recebe). Vale a partir da próxima virada do dia.
     */
    @Transactional
    public PartyCommandResult setSalaries(Player player, UUID commandId, String worldId, String partyId,
            Map<PartyRole, Long> salaries) {
        Map<PartyRole, Long> wanted = new EnumMap<>(PartyRole.class);
        for (PartyRole role : PAID_ROLES) {
            wanted.put(role, salaries == null ? 0L : salaries.getOrDefault(role, 0L));
        }
        String argument = partyId + ":" + wanted.values().stream().map(String::valueOf)
                .collect(Collectors.joining(":"));
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.SET_PARTY_SALARIES,
                worldId, argument, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        long max = rules.politics().partySalaryMax();
        Map<String, String> problems = new LinkedHashMap<>();
        if (salaries != null && salaries.get(PartyRole.LIDER) != null && salaries.get(PartyRole.LIDER) != 0) {
            problems.put("salaries.LIDER", "o líder não define salário para si mesmo");
        }
        wanted.forEach((role, amount) -> {
            if (amount == null || amount < 0 || amount > max) {
                problems.put("salaries." + role, "de R$ 0 a R$ " + max);
            }
        });
        if (!problems.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", problems);
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (roleIn(me, party) != PartyRole.LIDER) {
            throw roleRequired("Só o líder define os salários");
        }
        party.setSalaries(wanted.get(PartyRole.VICE), wanted.get(PartyRole.PORTA_VOZ),
                wanted.get(PartyRole.SECRETARIO), wanted.get(PartyRole.MEMBRO));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.SET_PARTY_SALARIES, worldId, argument,
                now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("partyId", partyId);
        wanted.forEach((role, amount) -> data.put(role.name(), amount));
        eventLog.record(worldId, WorldEvent.PARTY_SALARIES_SET, player.id(), commandId, now, data);
        return result(commandId, party, world, player, me, now);
    }

    /**
     * Começa a obra do próximo nível de um prédio (só o líder; uma obra por
     * vez; sem dívida de manutenção), pagando do caixa.
     */
    @Transactional
    public PartyCommandResult build(Player player, UUID commandId, String worldId, String partyId,
            PartyBuilding building) {
        String argument = partyId + ":" + building;
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.BUILD_PARTY, worldId,
                argument, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        party.settle(now);

        if (roleIn(me, party) != PartyRole.LIDER) {
            throw roleRequired("Só o líder constrói");
        }
        requireNoDebt(party);
        if (party.isBuildingAt(now)) {
            throw new WorldRuleException(WorldRuleException.Reason.PARTY_BUILD_IN_PROGRESS,
                    "Já há uma obra em curso: " + party.getBuildType() + " até " + party.getBuildEndsAt());
        }
        GameRulesFile.Politics politics = rules.politics();
        int level = party.level(building);
        if (level >= politics.partyBuildingMaxLevel()) {
            throw new WorldRuleException(WorldRuleException.Reason.MAX_LEVEL,
                    building + " já está no nível máximo (" + level + ")");
        }
        long cost = politics.partyBuildingCosts().get(level);
        if (party.getTreasury() < cost) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_PARTY_TREASURY,
                    "O nível " + (level + 1) + " custa R$ " + cost + "; o caixa tem R$ " + party.getTreasury());
        }
        OffsetDateTime endsAt = now.plus(rules.gameMinutes(politics.partyBuildingHours().get(level) * 60L));
        party.startBuild(building, now, endsAt, cost);
        ledger.save(new PartyLedgerEntry(partyId, player.id(), PartyLedgerEntry.BUILDING, cost, now));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.BUILD_PARTY, worldId, argument, now));
        eventLog.record(worldId, WorldEvent.PARTY_BUILDING, player.id(), commandId, now, Map.of(
                "partyId", partyId, "building", building.name(), "level", level + 1, "cost", cost,
                "endsAt", endsAt.toString()));
        return result(commandId, party, world, player, me, now);
    }

    /**
     * Muda a sede para a província onde o líder está (fora de viagem), no
     * máximo a cada {@code partyHqMoveDays} dias, sem dívida e fora de
     * votação nos dois países. Para outro país, o partido perde as cadeiras
     * no antigo.
     */
    @Transactional
    public PartyCommandResult moveHq(Player player, UUID commandId, String worldId, String partyId) {
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.MOVE_PARTY_HQ, worldId,
                partyId, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);
        party.settle(now);

        if (roleIn(me, party) != PartyRole.LIDER) {
            throw roleRequired("Só o líder muda a sede");
        }
        if (me.isTravelingAt(now)) {
            throw new WorldRuleException(WorldRuleException.Reason.TRAVELING,
                    "A sede vai para a província onde você está; espere a viagem terminar");
        }
        requireNoDebt(party);
        String from = party.getHqProvinceId();
        String to = me.getLocationProvinceId();
        if (to.equals(from)) {
            throw new WorldRuleException(WorldRuleException.Reason.PARTY_HQ_LOCKED, "A sede já é esta província");
        }
        GameRulesFile.Politics politics = rules.politics();
        OffsetDateTime allowedAt = hqMoveAllowedAt(party);
        if (allowedAt != null && now.isBefore(allowedAt)) {
            throw new WorldRuleException(WorldRuleException.Reason.PARTY_HQ_LOCKED,
                    "A sede só pode mudar de novo a partir de " + allowedAt);
        }
        Map<String, String> owners = owners(worldId);
        String oldCountry = owners.get(from);
        String newCountry = owners.get(to);
        boolean otherCountry = !Objects.equals(oldCountry, newCountry);
        for (String countryId : new TreeSet<>(List.of(oldCountry, newCountry))) {
            electionService.lockCountry(world, countryId, now);
            boolean voting = elections
                    .findFirstByWorldIdAndCountryIdAndClosedAtIsNullOrderByVotingStartsAt(worldId, countryId)
                    .filter(election -> election.isVotingAt(now))
                    .isPresent();
            if (voting) {
                throw new WorldRuleException(WorldRuleException.Reason.ELECTION_IN_PROGRESS,
                        "Há votação em curso em " + countryId + "; a sede não muda até ela terminar");
            }
        }
        long cost = otherCountry ? politics.partyHqMoveCostOtherCountry() : politics.partyHqMoveCostSameCountry();
        if (party.getTreasury() < cost) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_PARTY_TREASURY,
                    "A mudança custa R$ " + cost + "; o caixa tem R$ " + party.getTreasury());
        }
        party.moveHq(to, now, cost);
        int lostSeats = 0;
        if (otherCountry) {
            List<ParliamentSeat> lost = seats.findByWorldIdAndCountryIdOrderBySeatNo(worldId, oldCountry).stream()
                    .filter(seat -> partyId.equals(seat.getPartyId()))
                    .toList();
            seats.deleteAll(lost);
            seats.flush();
            lostSeats = lost.size();
        }
        ledger.save(new PartyLedgerEntry(partyId, player.id(), PartyLedgerEntry.HQ_MOVE, cost, now));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.MOVE_PARTY_HQ, worldId, partyId, now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("partyId", partyId);
        data.put("from", from);
        data.put("to", to);
        data.put("cost", cost);
        data.put("lostSeats", lostSeats);
        eventLog.record(worldId, WorldEvent.PARTY_HQ_MOVED, player.id(), commandId, now, data);
        return result(commandId, party, world, player, me, now);
    }

    /** Doa ao caixa do partido (qualquer membro; mínimo da regra; irreversível). */
    @Transactional
    public PartyCommandResult donate(Player player, UUID commandId, String worldId, String partyId, long amount) {
        String argument = partyId + ":" + amount;
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.PARTY_DONATE, worldId,
                argument, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        long min = rules.politics().partyMinDonation();
        if (amount < min) {
            throw new InvalidCommandException("Comando inválido", Map.of("amount", "pelo menos R$ " + min));
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        roleIn(me, party);
        if (me.getMoney() < amount) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_MONEY,
                    "Você tem R$ " + me.getMoney() + " e quer doar R$ " + amount);
        }
        me.pay(amount, MoneyMove.PARTIDO);
        party.deposit(amount);
        ledger.save(new PartyLedgerEntry(partyId, player.id(), PartyLedgerEntry.DONATION, amount, now));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.PARTY_DONATE, worldId, argument, now));
        eventLog.record(worldId, WorldEvent.PARTY_TREASURY, player.id(), commandId, now, Map.of(
                "partyId", partyId, "kind", PartyLedgerEntry.DONATION, "amount", amount));
        return result(commandId, party, world, player, me, now);
    }

    /** Saca do caixa do partido (só o líder); o movimento fica no livro-caixa. */
    @Transactional
    public PartyCommandResult withdraw(Player player, UUID commandId, String worldId, String partyId, long amount) {
        String argument = partyId + ":" + amount;
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.PARTY_WITHDRAW, worldId,
                argument, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        if (amount < 1) {
            throw new InvalidCommandException("Comando inválido", Map.of("amount", "pelo menos R$ 1"));
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (roleIn(me, party) != PartyRole.LIDER) {
            throw roleRequired("Só o líder saca do caixa");
        }
        if (party.getTreasury() < amount) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_PARTY_TREASURY,
                    "O caixa tem R$ " + party.getTreasury());
        }
        party.withdraw(amount);
        me.earn(amount, MoneyMove.PARTIDO);
        ledger.save(new PartyLedgerEntry(partyId, player.id(), PartyLedgerEntry.WITHDRAWAL, amount, now));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.PARTY_WITHDRAW, worldId, argument,
                now));
        eventLog.record(worldId, WorldEvent.PARTY_TREASURY, player.id(), commandId, now, Map.of(
                "partyId", partyId, "kind", PartyLedgerEntry.WITHDRAWAL, "amount", amount));
        return result(commandId, party, world, player, me, now);
    }

    /**
     * Dissolve o partido (só o líder, irreversível). O caixa se divide em
     * partes iguais entre quem tem pelo menos {@code partyDissolveShareDays}
     * dias de partido; o resto da divisão se perde.
     */
    @Transactional
    public PartyCommandResult dissolve(Player player, UUID commandId, String worldId, String partyId) {
        Optional<PartyCommandResult> duplicate = duplicate(player, commandId, WorldCommand.DISSOLVE_PARTY, worldId,
                partyId, partyId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        Party party = lockParty(worldId, partyId);
        List<String> involved = new ArrayList<>(players.findPartyAccountIds(partyId));
        involved.add(player.id());
        Map<String, WorldPlayer> locked = lockPlayers(worldId, involved.toArray(String[]::new));
        WorldPlayer me = active(locked.get(player.id()));
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (roleIn(me, party) != PartyRole.LIDER) {
            throw roleRequired("Só o líder dissolve o partido");
        }
        Map<String, Object> data = close(party, locked.values(), now);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.DISSOLVE_PARTY, worldId, partyId,
                now));
        eventLog.record(worldId, WorldEvent.PARTY_DISSOLVED, player.id(), commandId, now, data);
        return result(commandId, party, world, player, me, now);
    }

    /**
     * Fecha o partido: o caixa se divide em partes iguais entre quem tem pelo
     * menos {@code partyDissolveShareDays} dias de partido (o resto da divisão
     * se perde), todos saem e os pedidos pendentes caem. {@code locked} traz
     * os membros e quem pediu entrada, já bloqueados. Devolve os dados do evento.
     */
    Map<String, Object> close(Party party, Collection<WorldPlayer> locked, OffsetDateTime now) {
        String partyId = party.getId();
        Duration minimum = Duration.ofDays(rules.politics().partyDissolveShareDays());
        List<WorldPlayer> members = locked.stream()
                .filter(p -> partyId.equals(p.getPartyId()))
                .toList();
        List<WorldPlayer> heirs = members.stream()
                .filter(p -> !p.getPartyJoinedAt().plus(minimum).isAfter(now))
                .toList();
        long treasury = party.getTreasury();
        long share = heirs.isEmpty() ? 0 : treasury / heirs.size();
        if (share > 0) {
            for (WorldPlayer heir : heirs) {
                heir.earn(share, MoneyMove.PARTIDO);
                ledger.save(new PartyLedgerEntry(partyId, heir.getAccountId(), PartyLedgerEntry.DISSOLUTION, share,
                        now));
            }
        }
        members.forEach(WorldPlayer::leaveParty);
        locked.stream()
                .filter(p -> partyId.equals(p.getPartyRequestId()))
                .forEach(WorldPlayer::clearPartyRequest);
        party.dissolve(now);
        return Map.of("partyId", partyId, "treasury", treasury, "heirs", heirs.size(), "share", share);
    }

    // ------------------------------------------------------------- auxiliares

    private Optional<PartyCommandResult> duplicate(Player player, UUID commandId, String type, String worldId,
            String argument, String partyId) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        World world = playerService.require(worldId);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
        String id = partyId != null ? partyId : me.getPartyId();
        PartyView party = id == null ? null
                : parties.findByWorldIdAndId(worldId, id).map(p -> view(p, player.id())).orElse(null);
        return Optional.of(new PartyCommandResult(commandId, WorldCommandResult.Status.DUPLICATE, party,
                playerService.view(world, player, me, OffsetDateTime.now(clock))));
    }

    private PartyCommandResult result(UUID commandId, Party party, World world, Player player, WorldPlayer me,
            OffsetDateTime now) {
        players.flush();
        return new PartyCommandResult(commandId, WorldCommandResult.Status.APPLIED, view(party, player.id()),
                playerService.view(world, player, me, now));
    }

    private Party lockParty(String worldId, String partyId) {
        Party party = parties.findByIdForUpdate(worldId, partyId).orElseThrow(() -> notFound(partyId));
        if (party.isDissolved()) {
            throw new WorldRuleException(WorldRuleException.Reason.PARTY_DISSOLVED, "O partido foi dissolvido");
        }
        return party;
    }

    /** Bloqueia os jogadores em ordem de id (depois do partido), sem repetir. */
    private Map<String, WorldPlayer> lockPlayers(String worldId, String... accountIds) {
        Map<String, WorldPlayer> locked = new HashMap<>();
        for (String id : new TreeSet<>(List.of(accountIds))) {
            players.findByIdForUpdate(worldId, id).ifPresent(p -> locked.put(id, p));
        }
        return locked;
    }

    private WorldPlayer lockActive(Player player, String worldId) {
        return active(players.findByIdForUpdate(worldId, player.id()).orElse(null));
    }

    private static WorldPlayer active(WorldPlayer player) {
        if (player == null || !player.isActive()) {
            throw PlayerService.notInWorld();
        }
        return player;
    }

    private static void requireNoDebt(Party party) {
        if (party.inDebt()) {
            throw new WorldRuleException(WorldRuleException.Reason.PARTY_IN_DEBT,
                    "O partido deve R$ " + party.getMaintenanceDebt() + " de manutenção; uma doação cobre a dívida");
        }
    }

    /** Quando a sede pode mudar de novo; nulo se nunca mudou. */
    private OffsetDateTime hqMoveAllowedAt(Party party) {
        return party.getHqMovedAt() == null ? null
                : party.getHqMovedAt().plus(rules.seasonDuration(rules.politics().partyHqMoveDays()));
    }

    private static void requireNoParty(WorldPlayer me) {
        if (me.getPartyId() != null) {
            throw new WorldRuleException(WorldRuleException.Reason.ALREADY_IN_PARTY,
                    "Você já é membro de um partido; saia antes");
        }
    }

    /** Cargo do jogador no partido, ou erro se ele não for membro. */
    private static PartyRole roleIn(WorldPlayer me, Party party) {
        PartyRole role = memberRole(me, party);
        if (role == null) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_IN_PARTY, "Você não é membro deste partido");
        }
        return role;
    }

    private static PartyRole memberRole(WorldPlayer player, Party party) {
        return party.getId().equals(player.getPartyId()) ? player.getPartyRole() : null;
    }

    private static WorldRuleException roleRequired(String message) {
        return new WorldRuleException(WorldRuleException.Reason.PARTY_ROLE_REQUIRED, message);
    }

    private static ResourceNotFoundException notFound(String partyId) {
        return new ResourceNotFoundException("Partido " + partyId + " não encontrado");
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Map<String, String> owners(String worldId) {
        return provinces.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldProvince::getId, WorldProvince::getCountryId));
    }

    private Map<String, String> names(Collection<String> accountIds) {
        return accounts.findAllById(new TreeSet<>(accountIds)).stream()
                .collect(Collectors.toMap(Account::getId, Account::getName));
    }

    private PartyView view(Party party, String viewerId) {
        List<WorldPlayer> members = players.findByPartyIdOrderByPartyJoinedAt(party.getId());
        List<WorldPlayer> requests = players.findByPartyRequestIdOrderByPartyRequestedAt(party.getId());
        boolean member = members.stream().anyMatch(m -> m.getAccountId().equals(viewerId));
        List<PartyLedgerEntry> lines = member ? ledger.findTop50ByPartyIdOrderByAtDesc(party.getId()) : List.of();

        List<String> ids = new ArrayList<>();
        members.forEach(m -> ids.add(m.getAccountId()));
        requests.forEach(m -> ids.add(m.getAccountId()));
        lines.forEach(l -> ids.add(l.getAccountId()));
        Map<String, String> names = names(ids);
        String country = provinces.findById(new WorldKey(party.getWorldId(), party.getHqProvinceId()))
                .map(WorldProvince::getCountryId)
                .orElse(null);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Map<PartyRole, Long> salaries = new EnumMap<>(PartyRole.class);
        PAID_ROLES.forEach(role -> salaries.put(role, party.salary(role)));
        Map<PartyBuilding, Integer> buildings = new EnumMap<>(PartyBuilding.class);
        for (PartyBuilding building : PartyBuilding.values()) {
            buildings.put(building, party.levelAt(building, now));
        }
        PartyView.Construction construction = party.isBuildingAt(now)
                ? new PartyView.Construction(party.getBuildType(), party.getBuildStartedAt(), party.getBuildEndsAt())
                : null;
        long maintenance = party.getInvested() * rules.politics().partyMaintenancePermille() / 1000;

        World world = playerService.require(party.getWorldId());
        PartyView.HqMove hqMove = members.stream()
                .filter(m -> m.getAccountId().equals(viewerId) && m.getPartyRole() == PartyRole.LIDER)
                .findFirst()
                .map(leader -> hqMove(world, leader, country, now))
                .orElse(null);
        return new PartyView(party.getId(), party.getName(), party.getAcronym(), party.getManifesto(),
                party.getIdeology(), party.isOpenAccess(), party.getHqProvinceId(),
                playerService.provinceName(world, party.getHqProvinceId()),
                country, party.getTreasury(),
                salaries, buildings, construction, party.getInvested(), maintenance, party.getMaintenanceDebt(),
                hqMoveAllowedAt(party), hqMove, party.getFoundedAt(), party.getDissolvedAt(),
                members.stream()
                        .sorted(Comparator.comparing(WorldPlayer::getPartyRole))
                        .map(m -> new PartyView.Member(m.getAccountId(), names.get(m.getAccountId()),
                                m.getPartyRole(), m.getLevel(), m.getPartyJoinedAt(), m.isActive(),
                                elite.isElite(m, now)))
                        .toList(),
                requests.stream()
                        .map(m -> new PartyView.Request(m.getAccountId(), names.get(m.getAccountId()), m.getLevel(),
                                m.getPartyRequestedAt()))
                        .toList(),
                lines.stream()
                        .map(l -> new PartyView.LedgerLine(l.getAccountId(), names.get(l.getAccountId()), l.getKind(),
                                l.getAmount(), l.getAt()))
                        .toList());
    }

    /**
     * Para onde a sede iria agora (a província onde o líder está) e quanto
     * custaria. Os bloqueios (prazo, dívida, votação) o comando confere.
     */
    private PartyView.HqMove hqMove(World world, WorldPlayer leader, String partyCountry, OffsetDateTime now) {
        String target = leader.locationAt(now);
        String targetCountry = provinces.findById(new WorldKey(world.getId(), target))
                .map(WorldProvince::getCountryId)
                .orElse(null);
        boolean otherCountry = !Objects.equals(partyCountry, targetCountry);
        GameRulesFile.Politics politics = rules.politics();
        return new PartyView.HqMove(target, playerService.provinceName(world, target), targetCountry, otherCountry,
                otherCountry ? politics.partyHqMoveCostOtherCountry() : politics.partyHqMoveCostSameCountry(),
                leader.isTravelingAt(now));
    }
}
