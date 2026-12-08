package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.politics.Bill;
import com.warzation.domain.politics.BillKind;
import com.warzation.domain.politics.BillRepository;
import com.warzation.domain.politics.BillVote;
import com.warzation.domain.politics.BillVoteRepository;
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldEvent;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Projetos de lei (Docs/01, seção 8.5): propor, votar, vetar e retirar. Cada
 * comando bloqueia o país e aplica antes o calendário político vencido
 * (eleições e projetos que já fecharam).
 *
 * <p>O id do projeto é o {@code commandId} de quem propôs, então o reenvio
 * devolve o mesmo projeto.
 */
@Service
public class LawService {

    private final BillRepository bills;
    private final BillVoteRepository billVotes;
    private final BillResolver billResolver;
    private final ElectionService electionService;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final GameRules rules;
    private final Clock clock;
    private final Offices offices;
    private final PrimeMinisters primeMinisters;
    private final Monarchy monarchy;
    private final ProvinceTransfers transfers;
    private final Independence independence;
    private final WarService wars;

    public LawService(
            BillRepository bills,
            BillVoteRepository billVotes,
            BillResolver billResolver,
            ElectionService electionService,
            AccountRepository accounts,
            WorldCommandRepository commands,
            WorldEventLog eventLog,
            PlayerService playerService,
            GameRules rules,
            Clock clock,
            Offices offices,
            PrimeMinisters primeMinisters,
            Monarchy monarchy, ProvinceTransfers transfers,
            @org.springframework.context.annotation.Lazy Independence independence,
            @org.springframework.context.annotation.Lazy WarService wars) {
        this.wars = wars;
        this.independence = independence;
        this.transfers = transfers;
        this.offices = offices;
        this.primeMinisters = primeMinisters;
        this.monarchy = monarchy;
        this.bills = bills;
        this.billVotes = billVotes;
        this.billResolver = billResolver;
        this.electionService = electionService;
        this.accounts = accounts;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.rules = rules;
        this.clock = clock;
    }

    /** Parâmetros de um projeto, conforme o tipo; os que não se aplicam ficam nulos. */
    public record Proposal(BillKind kind, String title, String description, String resource, Integer percent,
            Integer size, String name, GovernmentForm form, String accountId, String provinceId,
            String countryId, Boolean closed, String targetProvinceId) {
    }

    @Transactional
    public BillsView bills(Player viewer, String worldId, String countryId) {
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        return view(world, country, viewer.id());
    }

    @Transactional
    public BillCommandResult propose(Player player, UUID commandId, String worldId, String countryId,
            Proposal proposal) {
        GameRulesFile.Politics politics = rules.politics();
        String title = proposal.title() == null ? "" : proposal.title().trim();
        String description = proposal.description() == null ? "" : proposal.description().trim();
        String params = validate(proposal, title, description, politics);
        String argument = countryId + ":" + proposal.kind() + ":" + Objects.hash(title, description, params);
        Optional<BillCommandResult> duplicate = duplicate(player, commandId, WorldCommand.PROPOSE_BILL, worldId,
                countryId, argument, commandId.toString());
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);

        requireLegislator(world, country, player);
        requireDictatorshipRole(country, player, proposal.kind(), false);
        checkGovernment(worldId, country, player.id(), proposal.kind(), params, now);
        if ((proposal.kind() == BillKind.DECLARACAO_DE_DITADURA)
                && now.isBefore(world.getOpensAt().plus(rules.gameMinutes(
                        politics.dictatorshipCountryAgeDays() * 24L * 60)))) {
            throw new WorldRuleException(WorldRuleException.Reason.COUNTRY_TOO_YOUNG,
                    "O Estado precisa de " + politics.dictatorshipCountryAgeDays()
                            + " dias de existência para declarar ditadura");
        }
        List<Bill> open = bills.findByWorldIdAndCountryIdAndStatusOrderByEndsAt(worldId, countryId,
                Bill.Status.ABERTO);
        if (open.stream().anyMatch(b -> b.getProposerAccountId().equals(player.id()))) {
            throw new WorldRuleException(WorldRuleException.Reason.BILL_LIMIT,
                    "Você já tem um projeto em votação; espere ele fechar");
        }
        boolean cabinet = offices.inCabinet(worldId, countryId, player.id());
        if (!cabinet && bills.countByWorldIdAndCountryIdAndProposerAccountIdAndProposedAtAfter(worldId, countryId,
                player.id(), now.minusHours(24)) > 0) {
            throw new WorldRuleException(WorldRuleException.Reason.BILL_LIMIT,
                    "Deputado propõe no máximo 1 projeto a cada 24 horas");
        }
        if (singleTopic(proposal.kind()) && open.stream().anyMatch(b -> b.getKind() == proposal.kind())) {
            throw new WorldRuleException(WorldRuleException.Reason.BILL_TOPIC_OPEN,
                    "Já há um projeto de " + proposal.kind() + " em votação");
        }
        Bill bill = bills.save(new Bill(commandId.toString(), worldId, countryId, proposal.kind(), title,
                description, params, player.id(), now,
                now.plus(rules.gameMinutes(politics.billVotingHours() * 60L))));
        // Na ditadura, a lei do ditador passa na hora (Docs/01, seção 8.1).
        // Menos a transferência, que espera o prazo.
        if (country.getGovernmentForm() == GovernmentForm.DITADURA
                && player.id().equals(country.getHeadAccountId())
                && bill.getKind() != BillKind.TRANSFERENCIA_DE_PROVINCIA
                && bill.getKind() != BillKind.AUTORIZACAO_DE_GUERRA) {
            billResolver.resolveNow(worldId, country, bill, true, now, player.id());
        }

        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.PROPOSE_BILL, worldId, argument,
                now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", countryId);
        data.put("billId", bill.getId());
        data.put("kind", proposal.kind().name());
        data.put("params", params);
        eventLog.record(worldId, WorldEvent.BILL_PROPOSED, player.id(), commandId, now, data);
        return new BillCommandResult(commandId, WorldCommandResult.Status.APPLIED, bill.getId(),
                view(world, country, player.id()));
    }

    @Transactional
    public BillCommandResult vote(Player player, UUID commandId, String worldId, String countryId, String billId,
            boolean approve) {
        String argument = billId + ":" + approve;
        Optional<BillCommandResult> duplicate = duplicate(player, commandId, WorldCommand.VOTE_BILL, worldId,
                countryId, argument, billId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        Bill bill = openBill(worldId, countryId, billId);
        requireLegislator(world, country, player);
        requireDictatorshipRole(country, player, bill.getKind(), true);
        if (billVotes.existsById(new BillVote.Key(billId, player.id()))) {
            throw new WorldRuleException(WorldRuleException.Reason.ALREADY_VOTED,
                    "Você já votou neste projeto; o voto não muda");
        }
        if (bill.getKind() == BillKind.APROVACAO_DE_HERDEIRO && player.id().equals(bill.getParams())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_A_LEGISLATOR,
                    "O indicado não vota na própria aprovação");
        }
        billVotes.saveAndFlush(new BillVote(billId, player.id(), approve, now));
        if (country.getGovernmentForm() == GovernmentForm.MONARQUIA_CONSTITUCIONAL
                && player.id().equals(country.getHeadAccountId())) {
            country.monarchVoted(now);
        }
        boolean dictator = country.getGovernmentForm() == GovernmentForm.DITADURA
                && player.id().equals(country.getHeadAccountId())
                && bill.getKind() != BillKind.TRANSFERENCIA_DE_PROVINCIA;
        if (dictator || resolvesAlone(worldId, countryId, bill, player, now)) {
            billResolver.resolveNow(worldId, country, bill, approve, now, player.id());
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.VOTE_BILL, worldId, argument, now));
        eventLog.record(worldId, WorldEvent.BILL_VOTED, player.id(), commandId, now, Map.of(
                "countryId", countryId, "billId", bill.getId(), "approve", approve));
        return new BillCommandResult(commandId, WorldCommandResult.Status.APPLIED, billId,
                view(world, country, player.id()));
    }

    /** Veto do chefe de Estado da república a um projeto em votação. */
    @Transactional
    public BillCommandResult veto(Player player, UUID commandId, String worldId, String countryId, String billId) {
        Optional<BillCommandResult> duplicate = duplicate(player, commandId, WorldCommand.VETO_BILL, worldId,
                countryId, billId, billId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        Bill bill = openBill(worldId, countryId, billId);
        if (!player.id().equals(country.getHeadAccountId())
                || country.getGovernmentForm() != GovernmentForm.REPUBLICA) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_HEAD_OF_STATE,
                    "Só o chefe de Estado da república veta");
        }
        if (!bill.getKind().vetoable()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_VETOABLE,
                    bill.getKind() + " não pode ser vetado");
        }
        bill.stop(Bill.Status.VETADO, now);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.VETO_BILL, worldId, billId, now));
        eventLog.record(worldId, WorldEvent.BILL_CLOSED, player.id(), commandId, now, Map.of(
                "countryId", countryId, "billId", billId, "status", Bill.Status.VETADO.name()));
        return new BillCommandResult(commandId, WorldCommandResult.Status.APPLIED, billId,
                view(world, country, player.id()));
    }

    /**
     * Devolução ao parlamento (Docs/01, seção 8.5): no parlamentarismo e na
     * monarquia, o chefe de Estado devolve um projeto em votação uma vez. Os
     * votos são apagados e a votação recomeça com o prazo inteiro.
     */
    @Transactional
    public BillCommandResult returnBill(Player player, UUID commandId, String worldId, String countryId,
            String billId) {
        Optional<BillCommandResult> duplicate = duplicate(player, commandId, WorldCommand.RETURN_BILL, worldId,
                countryId, billId, billId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        Bill bill = openBill(worldId, countryId, billId);
        if (!country.getGovernmentForm().parliamentary()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_PARLIAMENTARY,
                    "Só no parlamentarismo e na monarquia o projeto é devolvido; na república há veto");
        }
        if (!canReturn(country, player.id(), now)) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_HEAD_OF_STATE,
                    "Só o chefe de Estado (ou o regente) devolve projetos ao parlamento");
        }
        if (!bill.getKind().returnable() || bill.getReturnedAt() != null) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_RETURNABLE,
                    bill.getReturnedAt() != null ? "Este projeto já foi devolvido uma vez"
                            : bill.getKind() + " não pode ser devolvido");
        }
        billVotes.deleteAll(billVotes.findByBillId(billId));
        billVotes.flush();
        bill.returnToParliament(now, now.plus(rules.gameMinutes(rules.politics().billVotingHours() * 60L)));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.RETURN_BILL, worldId, billId, now));
        eventLog.record(worldId, WorldEvent.BILL_RETURNED, player.id(), commandId, now, Map.of(
                "countryId", countryId, "billId", billId, "endsAt", bill.getEndsAt().toString()));
        return new BillCommandResult(commandId, WorldCommandResult.Status.APPLIED, billId,
                view(world, country, player.id()));
    }

    /** Quem propôs retira o próprio projeto. */
    @Transactional
    public BillCommandResult withdraw(Player player, UUID commandId, String worldId, String countryId,
            String billId) {
        Optional<BillCommandResult> duplicate = duplicate(player, commandId, WorldCommand.WITHDRAW_BILL, worldId,
                countryId, billId, billId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        Bill bill = openBill(worldId, countryId, billId);
        if (!player.id().equals(bill.getProposerAccountId())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_PROPOSER, "Só quem propôs retira o projeto");
        }
        bill.stop(Bill.Status.RETIRADO, now);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.WITHDRAW_BILL, worldId, billId,
                now));
        eventLog.record(worldId, WorldEvent.BILL_CLOSED, player.id(), commandId, now, Map.of(
                "countryId", countryId, "billId", billId, "status", Bill.Status.RETIRADO.name()));
        return new BillCommandResult(commandId, WorldCommandResult.Status.APPLIED, billId,
                view(world, country, player.id()));
    }

    // ------------------------------------------------------------- auxiliares

    /**
     * Imposto: o voto do Ministro da Economia decide na hora (Docs/01, seção
     * 8.5), menos no projeto devolvido e, por 24 horas depois de uma
     * devolução, nos do mesmo tipo.
     */
    private boolean resolvesAlone(String worldId, String countryId, Bill bill, Player player, OffsetDateTime now) {
        // Autorização de guerra: o sim ou não do chefe do governo ou do Ministro das Relações Exteriores decide.
        if (bill.getKind() == BillKind.AUTORIZACAO_DE_GUERRA) {
            return offices.headOr(worldId, countryId, player.id(),
                    com.warzation.domain.politics.CabinetRole.RELACOES_EXTERIORES);
        }
        return bill.getKind() == BillKind.IMPOSTO && bill.getReturnedAt() == null
                && offices.ministry(worldId, countryId, player.id())
                        .filter(role -> role == com.warzation.domain.politics.CabinetRole.ECONOMIA).isPresent()
                && !bills.existsByWorldIdAndCountryIdAndKindAndReturnedAtAfter(worldId, countryId, bill.getKind(),
                        now.minus(rules.gameMinutes(rules.politics().billVotingHours() * 60L)));
    }

    /**
     * Regras de governo na proposta (Docs/01, seção 8.1): a troca de forma não
     * pode com eleição em votação nem durante a trava; a moção de censura só
     * existe no parlamentarismo e na monarquia, fora da votação da eleição, e o
     * nome proposto precisa poder assumir.
     */
    private void checkGovernment(String worldId, WorldCountry country, String proposer, BillKind kind,
            String params, OffsetDateTime now) {
        if (kind == BillKind.TRANSFERENCIA_DE_PROVINCIA) {
            String[] parts = params.split(":", 2);
            transfers.problem(worldId, country, parts[0], parts[1], now, null).ifPresent(problem -> {
                throw new InvalidCommandException("Comando inválido", Map.of("provinceId", problem));
            });
        } else if (kind == BillKind.AUTORIZACAO_DE_GUERRA) {
            String[] parts = params.split(":", 2);
            World world = playerService.require(worldId);
            wars.problem(world, country, parts[0], parts[1], null, now).ifPresent(problem -> {
                throw new InvalidCommandException("Comando inválido", Map.of("targetProvinceId", problem));
            });
        } else if (kind == BillKind.CENSURA_DE_IMPRENSA) {
            if ("ATIVA".equals(params) == country.isPressCensored()) {
                throw new InvalidCommandException("Comando inválido", Map.of("closed",
                        country.isPressCensored() ? "a censura já está ativa" : "a imprensa já está livre"));
            }
        } else if (kind == BillKind.POLITICA_DE_FRONTEIRAS) {
            if ("FECHADAS".equals(params) == country.isBordersClosed()) {
                throw new InvalidCommandException("Comando inválido", Map.of("closed",
                        country.isBordersClosed() ? "as fronteiras já estão fechadas" : "as fronteiras já estão abertas"));
            }
        } else if (kind == BillKind.INDEPENDENCIA_DE_PROVINCIA) {
            independence.problem(worldId, country, params, null).ifPresent(problem -> {
                throw new InvalidCommandException("Comando inválido", Map.of("provinceId", problem));
            });
        } else if (kind == BillKind.DECLARACAO_DE_DITADURA) {
            if (country.getGovernmentForm() != GovernmentForm.REPUBLICA
                    || !proposer.equals(country.getHeadAccountId())) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_HEAD_OF_STATE,
                        "Só o chefe de Estado da república declara ditadura");
            }
            requireUnlocked(country, now);
            requireNoElection(worldId, country, now);
        } else if (kind == BillKind.DECLARACAO_DE_REPUBLICA) {
            if (country.getGovernmentForm() != GovernmentForm.DITADURA
                    || !proposer.equals(country.getHeadAccountId())) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_HEAD_OF_STATE,
                        "Só o ditador declara a república");
            }
            requireUnlocked(country, now);
        } else if (kind == BillKind.FORMA_DE_GOVERNO) {
            String[] parts = params.split(":", 2);
            GovernmentForm target = GovernmentForm.valueOf(parts[0]);
            if (target == country.getGovernmentForm()) {
                throw new InvalidCommandException("Comando inválido", Map.of("form", "já é a forma atual"));
            }
            if (billResolver.formLocked(country, now)) {
                throw new WorldRuleException(WorldRuleException.Reason.FORM_LOCKED,
                        "A forma de governo mudou há pouco; a próxima troca só depois de "
                                + billResolver.formLockedUntil(country));
            }
            if (!billResolver.formChangeAllowed(country, target, now)) {
                throw new InvalidCommandException("Comando inválido",
                        Map.of("form", "a troca de " + country.getGovernmentForm() + " para " + target
                                + " ainda não existe"));
            }
            requireNoElection(worldId, country, now);
            if (parts.length > 1) {
                primeMinisters.officeCandidateProblem(worldId, country, parts[1], now, true).ifPresent(problem -> {
                    throw new InvalidCommandException("Comando inválido", Map.of("accountId", problem));
                });
            }
        } else if (kind == BillKind.APROVACAO_DE_HERDEIRO) {
            if (country.getGovernmentForm() != GovernmentForm.MONARQUIA_CONSTITUCIONAL) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_MONARCHY,
                        "Herdeiro só existe na monarquia");
            }
            if (!proposer.equals(country.getHeadAccountId())) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_HEAD_OF_STATE,
                        "Só o monarca indica herdeiro");
            }
            if (country.getHeir2AccountId() != null) {
                throw new InvalidCommandException("Comando inválido", Map.of("accountId", "os dois postos de herdeiro estão ocupados"));
            }
            if (params.equals(country.getPrimeMinisterAccountId())) {
                throw new InvalidCommandException("Comando inválido", Map.of("accountId", "o primeiro-ministro não pode ser herdeiro"));
            }
            if (PrimeMinisters.isHeir(country, params)) {
                throw new InvalidCommandException("Comando inválido", Map.of("accountId", "já é herdeiro"));
            }
            primeMinisters.officeCandidateProblem(worldId, country, params, now).ifPresent(problem -> {
                throw new InvalidCommandException("Comando inválido", Map.of("accountId", problem));
            });
        } else if (kind == BillKind.MOCAO_DE_CENSURA) {
            if (!country.getGovernmentForm().parliamentary()) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_PARLIAMENTARY,
                        "Moção de censura só existe no parlamentarismo e na monarquia");
            }
            requireNoElection(worldId, country, now);
            if (params.equals(country.getPrimeMinisterAccountId())) {
                throw new InvalidCommandException("Comando inválido", Map.of("accountId", "já é o primeiro-ministro"));
            }
            primeMinisters.officeCandidateProblem(worldId, country, params, now).ifPresent(problem -> {
                throw new InvalidCommandException("Comando inválido", Map.of("accountId", problem));
            });
        }
    }

    /** Presidente do parlamentarismo, monarca ou regente. */
    private boolean canReturn(WorldCountry country, String accountId, OffsetDateTime now) {
        return country.getGovernmentForm().parliamentary() && (accountId.equals(country.getHeadAccountId())
                || monarchy.regent(country, now).filter(accountId::equals).isPresent());
    }

    private void requireUnlocked(WorldCountry country, OffsetDateTime now) {
        if (billResolver.formLocked(country, now)) {
            throw new WorldRuleException(WorldRuleException.Reason.FORM_LOCKED,
                    "A forma de governo mudou há pouco; a próxima troca só depois de "
                            + billResolver.formLockedUntil(country));
        }
    }

    /**
     * Na ditadura, só o ditador propõe e vota; o Ministro da Economia, só nas
     * leis de imposto (Docs/01, seção 8.1).
     */
    /**
     * Na ditadura só o ditador propõe e vota; o Ministro da Economia, imposto;
     * os da Defesa e das Relações Exteriores, a autorização de guerra (a
     * Defesa só propõe).
     */
    private void requireDictatorshipRole(WorldCountry country, Player player, BillKind kind, boolean voting) {
        if (country.getGovernmentForm() != GovernmentForm.DITADURA
                || player.id().equals(country.getHeadAccountId())) {
            return;
        }
        var role = offices.ministry(country.getWorldId(), country.getId(), player.id()).orElse(null);
        boolean allowed = switch (kind) {
            case IMPOSTO -> role == com.warzation.domain.politics.CabinetRole.ECONOMIA;
            case AUTORIZACAO_DE_GUERRA -> role == com.warzation.domain.politics.CabinetRole.RELACOES_EXTERIORES
                    || (!voting && role == com.warzation.domain.politics.CabinetRole.DEFESA);
            default -> false;
        };
        if (!allowed) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_A_LEGISLATOR,
                    "Na ditadura, só o ditador propõe e vota; o Ministro da Economia, só imposto; Defesa e Relações"
                            + " Exteriores, a autorização de guerra");
        }
    }

    private void requireNoElection(String worldId, WorldCountry country, OffsetDateTime now) {
        if (electionService.inVoting(worldId, country.getId(), now)) {
            throw new WorldRuleException(WorldRuleException.Reason.ELECTION_IN_PROGRESS,
                    "Há eleição em votação; espere o resultado");
        }
    }

    /**
     * Um projeto por tema ao mesmo tempo. A lei genérica e o orçamento
     * (simbólicos) não bloqueiam outros do mesmo tipo: decisão do Warzation,
     * a conferir no original.
     */
    private static boolean singleTopic(BillKind kind) {
        return kind != BillKind.LEI_GENERICA && kind != BillKind.ORCAMENTO && kind != BillKind.MOCAO_DE_CENSURA;
    }

    private String validate(Proposal proposal, String title, String description, GameRulesFile.Politics politics) {
        Map<String, String> problems = new LinkedHashMap<>();
        if (proposal.kind() == null) {
            throw new InvalidCommandException("Comando inválido", Map.of("kind", "obrigatório"));
        }
        if (title.isEmpty() || title.length() > politics.billTitleMax()) {
            problems.put("title", "de 1 a " + politics.billTitleMax() + " caracteres");
        }
        if (description.isEmpty() || description.length() > politics.billDescriptionMax()) {
            problems.put("description", "de 1 a " + politics.billDescriptionMax() + " caracteres");
        }
        String params = null;
        switch (proposal.kind()) {
            case IMPOSTO -> {
                String resource = proposal.resource();
                boolean known = "TODOS".equals(resource) || (resource != null
                        && java.util.Arrays.stream(FactoryType.values()).anyMatch(t -> t.name().equals(resource)));
                if (!known) {
                    problems.put("resource", "um tipo de fábrica ou TODOS");
                }
                Integer percent = proposal.percent();
                if (percent == null || percent < 0 || percent > 100) {
                    problems.put("percent", "de 0 a 100");
                }
                params = resource + ":" + percent;
            }
            case TAMANHO_PARLAMENTO -> {
                if (proposal.size() == null || !politics.parliamentSizes().contains(proposal.size())) {
                    problems.put("size", "um de " + politics.parliamentSizes());
                }
                params = String.valueOf(proposal.size());
            }
            case AUTORIZACAO_DE_GUERRA -> {
                String from = proposal.provinceId() == null ? "" : proposal.provinceId().trim();
                String target = proposal.targetProvinceId() == null ? "" : proposal.targetProvinceId().trim();
                if (from.isEmpty()) {
                    problems.put("provinceId", "a província atacante é obrigatória");
                }
                if (target.isEmpty()) {
                    problems.put("targetProvinceId", "a província alvo é obrigatória");
                }
                params = from + ":" + target;
            }
            case CENSURA_DE_IMPRENSA -> {
                if (proposal.closed() == null) {
                    problems.put("closed", "diga se a censura começa ou acaba");
                }
                params = Boolean.TRUE.equals(proposal.closed()) ? "ATIVA" : "INATIVA";
            }
            case POLITICA_DE_FRONTEIRAS -> {
                if (proposal.closed() == null) {
                    problems.put("closed", "diga se as fronteiras fecham ou abrem");
                }
                params = Boolean.TRUE.equals(proposal.closed()) ? "FECHADAS" : "ABERTAS";
            }
            case NOME_DO_ESTADO -> {
                String name = proposal.name() == null ? "" : proposal.name().trim();
                if (name.length() < politics.stateNameMin() || name.length() > politics.stateNameMax()) {
                    problems.put("name", "de " + politics.stateNameMin() + " a " + politics.stateNameMax()
                            + " caracteres");
                }
                params = name;
            }
            case FORMA_DE_GOVERNO -> {
                String monarch = proposal.accountId() == null ? "" : proposal.accountId().trim();
                if (proposal.form() == null) {
                    problems.put("form", "obrigatório");
                } else if (proposal.form() == GovernmentForm.DITADURA) {
                    problems.put("form", "a ditadura vem da lei Declaração de ditadura");
                } else if (proposal.form() == GovernmentForm.MONARQUIA_CONSTITUCIONAL && monarch.isEmpty()) {
                    problems.put("accountId", "a monarquia precisa do candidato a monarca");
                }
                params = proposal.form() == null ? null
                        : proposal.form() == GovernmentForm.MONARQUIA_CONSTITUCIONAL
                                ? proposal.form().name() + ":" + monarch : proposal.form().name();
            }
            case APROVACAO_DE_HERDEIRO -> {
                String heir = proposal.accountId() == null ? "" : proposal.accountId().trim();
                if (heir.isEmpty()) {
                    problems.put("accountId", "o herdeiro indicado é obrigatório");
                }
                params = heir;
            }
            case TRANSFERENCIA_DE_PROVINCIA -> {
                String province = proposal.provinceId() == null ? "" : proposal.provinceId().trim();
                String receiver = proposal.countryId() == null ? "" : proposal.countryId().trim();
                if (province.isEmpty()) {
                    problems.put("provinceId", "a província é obrigatória");
                }
                if (receiver.isEmpty()) {
                    problems.put("countryId", "o país que recebe é obrigatório");
                }
                params = province + ":" + receiver;
            }
            case INDEPENDENCIA_DE_PROVINCIA -> {
                String province = proposal.provinceId() == null ? "" : proposal.provinceId().trim();
                if (province.isEmpty()) {
                    problems.put("provinceId", "a província é obrigatória");
                }
                params = province;
            }
            case APROVACAO_DE_TRANSFERENCIA ->
                problems.put("kind", "a aprovação abre sozinha quando o outro país aprova a transferência");
            case MOCAO_DE_CENSURA -> {
                String accountId = proposal.accountId() == null ? "" : proposal.accountId().trim();
                if (accountId.isEmpty()) {
                    problems.put("accountId", "o novo primeiro-ministro é obrigatório");
                }
                params = accountId;
            }
            default -> {
            }
        }
        if (!problems.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", problems);
        }
        return params;
    }

    private void requireLegislator(World world, WorldCountry country, Player player) {
        if (!billResolver.legislators(world.getId(), country).contains(player.id())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_A_LEGISLATOR,
                    "Só deputados e membros do gabinete propõem e votam projetos");
        }
    }

    private Bill openBill(String worldId, String countryId, String billId) {
        Bill bill = bills.findById(billId)
                .filter(b -> b.getWorldId().equals(worldId) && b.getCountryId().equals(countryId))
                .orElseThrow(() -> new ResourceNotFoundException("Projeto " + billId + " não encontrado"));
        if (!bill.isOpen()) {
            throw new WorldRuleException(WorldRuleException.Reason.BILL_CLOSED, "A votação deste projeto terminou");
        }
        return bill;
    }

    private Optional<BillCommandResult> duplicate(Player player, UUID commandId, String type, String worldId,
            String countryId, String argument, String billId) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        return Optional.of(new BillCommandResult(commandId, WorldCommandResult.Status.DUPLICATE, billId,
                bills(player, worldId, countryId)));
    }

    private BillsView view(World world, WorldCountry country, String viewerId) {
        List<Bill> open = bills.findByWorldIdAndCountryIdAndStatusOrderByEndsAt(world.getId(), country.getId(),
                Bill.Status.ABERTO);
        List<Bill> recent = bills.findTop20ByWorldIdAndCountryIdAndStatusNotOrderByClosedAtDesc(world.getId(),
                country.getId(), Bill.Status.ABERTO);
        List<Bill> all = new ArrayList<>(open);
        all.addAll(recent);
        Map<String, List<BillVote>> votesByBill = all.isEmpty() ? Map.of()
                : billVotes.findByBillIdIn(all.stream().map(Bill::getId).toList()).stream()
                        .collect(Collectors.groupingBy(BillVote::getBillId));
        Set<String> ids = new TreeSet<>();
        all.forEach(b -> ids.add(b.getProposerAccountId()));
        votesByBill.values().forEach(list -> list.forEach(v -> ids.add(v.getVoterAccountId())));
        Map<String, String> names = names(ids);

        boolean legislator = billResolver.legislators(world.getId(), country).contains(viewerId);
        boolean canVeto = viewerId.equals(country.getHeadAccountId())
                && country.getGovernmentForm() == GovernmentForm.REPUBLICA;
        boolean canReturn = canReturn(country, viewerId, OffsetDateTime.now(clock));
        return new BillsView(country.getId(), legislator, canVeto, canReturn,
                open.stream().map(b -> billView(world.getId(), b, votesByBill.getOrDefault(b.getId(), List.of()),
                        names, viewerId)).toList(),
                recent.stream().map(b -> billView(world.getId(), b, votesByBill.getOrDefault(b.getId(), List.of()),
                        names, viewerId)).toList(),
                legislator ? transfers.options(world.getId(), country) : null,
                legislator ? wars.options(world, country) : null);
    }

    private BillsView.BillView billView(String worldId, Bill bill, List<BillVote> votes, Map<String, String> names,
            String viewerId) {
        List<PoliticsView.Person> yes = votes.stream().filter(BillVote::isApprove)
                .map(v -> new PoliticsView.Person(v.getVoterAccountId(), names.get(v.getVoterAccountId())))
                .toList();
        List<PoliticsView.Person> no = votes.stream().filter(v -> !v.isApprove())
                .map(v -> new PoliticsView.Person(v.getVoterAccountId(), names.get(v.getVoterAccountId())))
                .toList();
        Boolean mine = votes.stream().filter(v -> v.getVoterAccountId().equals(viewerId))
                .map(BillVote::isApprove).findFirst().orElse(null);
        boolean counted = bill.getYesVotes() != null;
        return new BillsView.BillView(bill.getId(), bill.getKind(), bill.getKind().majorityFor(bill.getParams()),
                bill.getKind().vetoable(), bill.getKind().returnable(), bill.getReturnedAt(), bill.getTitle(), bill.getDescription(), bill.getParams(),
                new PoliticsView.Person(bill.getProposerAccountId(), names.get(bill.getProposerAccountId())),
                bill.getProposedAt(), bill.getEndsAt(), bill.getStatus(), bill.getClosedAt(),
                counted ? bill.getYesVotes() : yes.size(), counted ? bill.getNoVotes() : no.size(),
                bill.getEligibleVoters(), mine, yes, no,
                bill.getKind() == BillKind.TRANSFERENCIA_DE_PROVINCIA
                        || bill.getKind() == BillKind.APROVACAO_DE_TRANSFERENCIA
                        || bill.getKind() == BillKind.INDEPENDENCIA_DE_PROVINCIA
                        ? transfers.subject(worldId, bill)
                        : bill.getKind() == BillKind.AUTORIZACAO_DE_GUERRA ? wars.subject(worldId, bill) : null);
    }

    private Map<String, String> names(Collection<String> accountIds) {
        return accounts.findAllById(accountIds).stream().collect(Collectors.toMap(Account::getId, Account::getName));
    }
}
