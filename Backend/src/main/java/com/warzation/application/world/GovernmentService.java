package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.domain.politics.AcademicRequest;
import com.warzation.domain.politics.AcademicRequestRepository;
import com.warzation.domain.politics.CabinetMember;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.CabinetRole;
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gabinete, chefe de Estado e governadores (Docs/01, seções 8.6 e 8.10), e a
 * aprovação da carreira acadêmica (seção 6).
 *
 * <p>Nomear e demitir bloqueia só o país (depois de aplicar o calendário
 * político); os cargos ficam em tabelas próprias, então nenhuma linha de
 * jogador ou de província é bloqueada aqui. A aprovação da carreira bloqueia
 * só o jogador que pediu.
 */
@Service
public class GovernmentService {

    private final CabinetMemberRepository cabinet;
    private final ProvinceGovernorRepository governors;
    private final AcademicRequestRepository academicRequests;
    private final WorldPlayerRepository players;
    private final WorldProvinceRepository provinces;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final ElectionService electionService;
    private final Offices offices;
    private final PlayerService playerService;
    private final Clock clock;
    private final Badges badges;
    private final BillResolver billResolver;
    private final PrimeMinisters primeMinisters;
    private final Monarchy monarchy;
    private final com.warzation.domain.politics.NobleTitleRepository titles;
    private final com.warzation.application.rules.GameRules rules;

    public GovernmentService(
            CabinetMemberRepository cabinet,
            ProvinceGovernorRepository governors,
            AcademicRequestRepository academicRequests,
            WorldPlayerRepository players,
            WorldProvinceRepository provinces,
            WorldCommandRepository commands,
            WorldEventLog eventLog,
            ElectionService electionService,
            Offices offices,
            PlayerService playerService,
            Clock clock,
            Badges badges,
            BillResolver billResolver,
            PrimeMinisters primeMinisters,
            Monarchy monarchy,
            com.warzation.domain.politics.NobleTitleRepository titles,
            com.warzation.application.rules.GameRules rules) {
        this.billResolver = billResolver;
        this.primeMinisters = primeMinisters;
        this.monarchy = monarchy;
        this.titles = titles;
        this.rules = rules;
        this.cabinet = cabinet;
        this.governors = governors;
        this.academicRequests = academicRequests;
        this.players = players;
        this.provinces = provinces;
        this.commands = commands;
        this.eventLog = eventLog;
        this.electionService = electionService;
        this.offices = offices;
        this.playerService = playerService;
        this.clock = clock;
        this.badges = badges;
    }

    /** Nomeia (ou, com {@code accountId} nulo, demite) o ministro de um cargo. Só o chefe de Estado. */
    @Transactional
    public VoteResult appoint(Player player, UUID commandId, String worldId, String countryId, CabinetRole role,
            String accountId) {
        String argument = countryId + ":" + role + ":" + (accountId == null ? "-" : accountId);
        Optional<VoteResult> duplicate = duplicate(player, commandId, WorldCommand.APPOINT_MINISTER, worldId,
                countryId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        // No parlamentarismo, o presidente nomeia e demite o Ministro do Interior (Docs/01, seção 8.1).
        if (role == CabinetRole.INTERIOR && country.getGovernmentForm() == GovernmentForm.REPUBLICA_PARLAMENTARISTA) {
            if (!player.id().equals(country.getHeadAccountId())) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_HEAD_OF_STATE,
                        "No parlamentarismo, quem nomeia o Ministro do Interior é o presidente");
            }
        } else {
            requireHead(country, player);
        }

        cabinet.findById(new CabinetMember.Key(worldId, countryId, role)).ifPresent(current -> {
            cabinet.delete(current);
            cabinet.flush();
        });
        if (accountId != null) {
            requireCitizen(worldId, countryId, accountId);
            if (accountId.equals(country.getHeadAccountId()) || accountId.equals(country.getPrimeMinisterAccountId())
                    || PrimeMinisters.isHeir(country, accountId)
                    || cabinet.findByWorldIdAndAccountId(worldId, accountId).isPresent()) {
                throw new WorldRuleException(WorldRuleException.Reason.CABINET_TAKEN,
                        "Esse jogador já tem um cargo de gabinete; um por vez");
            }
            cabinet.saveAndFlush(new CabinetMember(worldId, countryId, role, accountId, now));
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.APPOINT_MINISTER, worldId, argument,
                now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", countryId);
        data.put("role", role.name());
        data.put("accountId", accountId);
        eventLog.record(worldId, WorldEvent.MINISTER_APPOINTED, player.id(), commandId, now, data);
        if (accountId != null) {
            badges.check(worldId, accountId, now);
        }
        return result(commandId, worldId, countryId, player);
    }

    /** O ministro deixa o cargo. */
    @Transactional
    public VoteResult resign(Player player, UUID commandId, String worldId, String countryId) {
        Optional<VoteResult> duplicate = duplicate(player, commandId, WorldCommand.RESIGN_MINISTER, worldId,
                countryId, countryId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        electionService.lockCountry(world, countryId, now);
        CabinetMember member = cabinet.findByWorldIdAndAccountId(worldId, player.id())
                .filter(m -> m.getCountryId().equals(countryId))
                .orElseThrow(() -> new WorldRuleException(WorldRuleException.Reason.NOT_IN_CABINET,
                        "Você não é ministro deste país"));
        cabinet.delete(member);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.RESIGN_MINISTER, worldId, countryId,
                now));
        eventLog.record(worldId, WorldEvent.MINISTER_APPOINTED, player.id(), commandId, now, Map.of(
                "countryId", countryId, "role", member.getRole().name(), "resigned", true));
        return result(commandId, worldId, countryId, player);
    }

    /** Na república, o chefe de Estado passa o cargo a outro cidadão; não pode deixá-lo vago. */
    @Transactional
    public VoteResult transferHead(Player player, UUID commandId, String worldId, String countryId,
            String accountId) {
        String argument = countryId + ":" + accountId;
        Optional<VoteResult> duplicate = duplicate(player, commandId, WorldCommand.TRANSFER_HEAD, worldId,
                countryId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        requireHead(country, player);
        if (country.getGovernmentForm() != GovernmentForm.REPUBLICA) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_HEAD_OF_STATE,
                    "Só na república o chefe de Estado passa o cargo");
        }
        requireCitizen(worldId, countryId, accountId);
        if (accountId.equals(player.id())) {
            throw new WorldRuleException(WorldRuleException.Reason.CABINET_TAKEN, "Você já é o chefe de Estado");
        }
        // Um cargo de gabinete por vez: quem vira chefe de Estado deixa o ministério.
        cabinet.findByWorldIdAndAccountId(worldId, accountId).ifPresent(cabinet::delete);
        country.setHead(accountId);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.TRANSFER_HEAD, worldId, argument,
                now));
        eventLog.record(worldId, WorldEvent.HEAD_TRANSFERRED, player.id(), commandId, now, Map.of(
                "countryId", countryId, "accountId", accountId));
        return result(commandId, worldId, countryId, player);
    }

    /** Nomeia (ou demite, com {@code accountId} nulo) o governador. Chefe de Estado ou Interior. */
    @Transactional
    public VoteResult appointGovernor(Player player, UUID commandId, String worldId, String countryId,
            String provinceId, String accountId) {
        String argument = provinceId + ":" + (accountId == null ? "-" : accountId);
        Optional<VoteResult> duplicate = duplicate(player, commandId, WorldCommand.APPOINT_GOVERNOR, worldId,
                countryId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        electionService.lockCountry(world, countryId, now);
        WorldProvince province = provinces.findById(new WorldKey(worldId, provinceId))
                .orElseThrow(() -> new ResourceNotFoundException("Província " + provinceId + " não encontrada"));
        if (!province.getCountryId().equals(countryId)) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_CITIZEN,
                    "A província " + provinceId + " não é deste país");
        }
        if (!offices.headOr(worldId, countryId, player.id(), CabinetRole.INTERIOR)) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_IN_CABINET,
                    "Só o chefe de Estado ou o Ministro do Interior nomeiam governadores");
        }
        Optional<ProvinceGovernor> current = governors.findById(new ProvinceGovernor.Key(worldId, provinceId));
        if (accountId == null) {
            current.ifPresent(governors::delete);
        } else {
            requireCitizen(worldId, countryId, accountId);
            if (current.isPresent()) {
                current.get().replace(accountId, now);
            } else {
                governors.save(new ProvinceGovernor(worldId, provinceId, accountId, now));
            }
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.APPOINT_GOVERNOR, worldId, argument,
                now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", countryId);
        data.put("provinceId", provinceId);
        data.put("accountId", accountId);
        eventLog.record(worldId, WorldEvent.GOVERNOR_APPOINTED, player.id(), commandId, now, data);
        return result(commandId, worldId, countryId, player);
    }

    /**
     * Aprova ou recusa um pedido de carreira acadêmica numa província do país:
     * chefe de Estado ou Ministro da Educação. Bloqueia só quem pediu.
     */
    @Transactional
    public VoteResult answerAcademic(Player player, UUID commandId, String worldId, String countryId,
            String accountId, boolean approve) {
        String argument = countryId + ":" + accountId + ":" + approve;
        Optional<VoteResult> duplicate = duplicate(player, commandId, WorldCommand.ANSWER_ACADEMIC, worldId,
                countryId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (!offices.headOr(worldId, countryId, player.id(), CabinetRole.EDUCACAO)) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_IN_CABINET,
                    "Só o chefe de Estado ou o Ministro da Educação aprovam a carreira acadêmica");
        }
        WorldPlayer target = players.findByIdForUpdate(worldId, accountId).orElse(null);
        AcademicRequest request = academicRequests.findById(new AcademicRequest.Key(worldId, accountId))
                .filter(r -> provinces.findById(new WorldKey(worldId, r.getProvinceId()))
                        .map(p -> p.getCountryId().equals(countryId)).orElse(false))
                .orElseThrow(() -> new WorldRuleException(WorldRuleException.Reason.NO_ACADEMIC_REQUEST,
                        "Não há pedido de carreira desse jogador numa província deste país"));
        if (approve && target != null && target.isActive()) {
            target.setAcademicProvince(request.getProvinceId());
        }
        academicRequests.delete(request);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.ANSWER_ACADEMIC, worldId, argument,
                now));
        eventLog.record(worldId, WorldEvent.ACADEMIC_CAREER_SET, player.id(), commandId, now, Map.of(
                "accountId", accountId, "provinceId", request.getProvinceId(), "approved", approve));
        return result(commandId, worldId, countryId, player);
    }

    /**
     * Na monarquia, com o cargo vago, o monarca ou o regente nomeia um
     * primeiro-ministro interino (Docs/01, seção 8.1), até a próxima eleição
     * ou moção de censura.
     */
    @Transactional
    public VoteResult appointPrimeMinister(Player player, UUID commandId, String worldId, String countryId,
            String accountId) {
        String argument = countryId + ":" + accountId;
        Optional<VoteResult> duplicate = duplicate(player, commandId, WorldCommand.APPOINT_PRIME_MINISTER, worldId,
                countryId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        requireMonarchy(country);
        boolean crown = player.id().equals(country.getHeadAccountId())
                || monarchy.regent(country, now).filter(player.id()::equals).isPresent();
        if (!crown) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_HEAD_OF_STATE,
                    "Só o monarca ou o regente nomeia o primeiro-ministro interino");
        }
        if (country.getPrimeMinisterAccountId() != null) {
            throw new WorldRuleException(WorldRuleException.Reason.OFFICE_TAKEN,
                    "Há primeiro-ministro; só a moção de censura o troca");
        }
        if (PrimeMinisters.isHeir(country, accountId)) {
            throw new com.warzation.application.InvalidCommandException("Comando inválido",
                    Map.of("accountId", "o herdeiro não pode ser primeiro-ministro"));
        }
        primeMinisters.officeCandidateProblem(worldId, country, accountId, now).ifPresent(problem -> {
            throw new com.warzation.application.InvalidCommandException("Comando inválido",
                    Map.of("accountId", problem));
        });
        billResolver.changePrimeMinister(worldId, country, accountId, now);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.APPOINT_PRIME_MINISTER, worldId,
                argument, now));
        return result(commandId, worldId, countryId, player);
    }

    /**
     * O monarca dá (ou, com {@code rank} nulo, tira) um título de nobreza a um
     * cidadão: até 3 duques, 5 condes e 10 barões, um título por pessoa.
     */
    @Transactional
    public VoteResult grantTitle(Player player, UUID commandId, String worldId, String countryId, String accountId,
            com.warzation.domain.politics.NobleTitle.Rank rank) {
        String argument = countryId + ":" + accountId + ":" + rank;
        Optional<VoteResult> duplicate = duplicate(player, commandId, WorldCommand.GRANT_TITLE, worldId, countryId,
                argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = electionService.lockCountry(world, countryId, now);
        requireMonarchy(country);
        if (!player.id().equals(country.getHeadAccountId())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_HEAD_OF_STATE, "Só o monarca dá títulos");
        }
        var key = new com.warzation.domain.politics.NobleTitle.Key(worldId, accountId);
        titles.findById(key).ifPresent(current -> {
            titles.delete(current);
            titles.flush();
        });
        if (rank != null) {
            requireCitizen(worldId, countryId, accountId);
            if (accountId.equals(country.getHeadAccountId())) {
                throw new com.warzation.application.InvalidCommandException("Comando inválido",
                        Map.of("accountId", "o monarca não recebe título"));
            }
            var politics = rules.politics();
            int limit = switch (rank) {
                case DUQUE -> politics.titleDukes();
                case CONDE -> politics.titleCounts();
                case BARAO -> politics.titleBarons();
            };
            long given = titles.findByWorldIdAndCountryIdOrderByGrantedAt(worldId, countryId).stream()
                    .filter(t -> t.getRank() == rank).count();
            if (given >= limit) {
                throw new WorldRuleException(WorldRuleException.Reason.TITLE_LIMIT,
                        "Os " + limit + " títulos de " + rank + " já foram dados");
            }
            titles.saveAndFlush(new com.warzation.domain.politics.NobleTitle(worldId, countryId, accountId, rank,
                    now));
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.GRANT_TITLE, worldId, argument, now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", countryId);
        data.put("accountId", accountId);
        data.put("rank", rank == null ? null : rank.name());
        eventLog.record(worldId, WorldEvent.TITLE_GRANTED, player.id(), commandId, now, data);
        return result(commandId, worldId, countryId, player);
    }

    // ------------------------------------------------------------- auxiliares

    private static void requireMonarchy(WorldCountry country) {
        if (country.getGovernmentForm() != GovernmentForm.MONARQUIA_CONSTITUCIONAL) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_MONARCHY, "Só na monarquia");
        }
    }

    private void requireHead(WorldCountry country, Player player) {
        if (!player.id().equals(country.getRulerAccountId())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_HEAD_OF_STATE,
                    "Só o chefe de Estado faz isso");
        }
    }

    private void requireCitizen(String worldId, String countryId, String accountId) {
        boolean citizen = players.findById(new WorldPlayerKey(worldId, accountId))
                .filter(p -> p.isActive() && countryId.equals(p.getCitizenshipCountryId()))
                .isPresent();
        if (!citizen) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_CITIZEN,
                    "O cargo exige um cidadão ativo de " + countryId);
        }
    }

    private VoteResult result(UUID commandId, String worldId, String countryId, Player player) {
        cabinet.flush();
        return new VoteResult(commandId, WorldCommandResult.Status.APPLIED,
                electionService.politics(player, worldId, countryId));
    }

    private Optional<VoteResult> duplicate(Player player, UUID commandId, String type, String worldId,
            String countryId, String argument) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        return Optional.of(new VoteResult(commandId, WorldCommandResult.Status.DUPLICATE,
                electionService.politics(player, worldId, countryId)));
    }
}
