package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.military.IndependenceDeclaration;
import com.warzation.domain.military.IndependenceDeclarationRepository;
import com.warzation.domain.military.IndependenceSignature;
import com.warzation.domain.military.IndependenceSignatureRepository;
import com.warzation.domain.military.War;
import com.warzation.domain.military.WarParticipant;
import com.warzation.domain.military.WarParticipantRepository;
import com.warzation.domain.military.WarRepository;
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.province.BuildingType;
import com.warzation.domain.skill.PlayerClass;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.Badge;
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
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guerra de independência (Docs/01, seção 9.6): a declaração junta 3
 * assinaturas de quem está na província em 48 horas; aí abre a guerra entre
 * os rebeldes e o Estado, aberta a qualquer jogador, com o dano caindo pela
 * distância. Vencendo, a província vira Estado independente.
 */
@Service
public class IndependenceWar {

    public record Signer(String accountId, String name, String motto, OffsetDateTime signedAt) {
    }

    public record DeclarationView(String id, OffsetDateTime openedAt, OffsetDateTime expiresAt,
            IndependenceDeclaration.Status status, List<Signer> signers, int needed, String warId) {
    }

    public record View(String provinceId, String provinceName, String countryId, String countryName, int indexSum,
            int indexBelow,
            /** Por que a província não pode declarar agora; nulo se pode. */
            String provinceProblem,
            /** A declaração aberta ou em guerra; nula se não há. */
            DeclarationView declaration,
            /** Por que o jogador não pode assinar; nulo se pode. */
            String myProblem, int diamonds, int mottoMax) {
    }

    public record SignResult(UUID commandId, WorldCommandResult.Status status, View independence) {
    }

    private static final List<IndependenceDeclaration.Status> LIVE = List.of(IndependenceDeclaration.Status.ABERTA,
            IndependenceDeclaration.Status.GUERRA);

    private final IndependenceDeclarationRepository declarations;
    private final IndependenceSignatureRepository signatures;
    private final WarRepository wars;
    private final WarParticipantRepository participants;
    private final WorldProvinceRepository provinces;
    private final WorldCountryRepository countries;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final IndexService indices;
    private final Independence independence;
    private final BillResolver billResolver;
    private final WarService warService;
    private final ProvinceTransfers transfers;
    private final PlayerService playerService;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final GameRules rules;
    private final Clock clock;
    private final Badges badges;

    public IndependenceWar(IndependenceDeclarationRepository declarations, IndependenceSignatureRepository signatures,
            WarRepository wars, WarParticipantRepository participants, WorldProvinceRepository provinces,
            WorldCountryRepository countries, WorldPlayerRepository players, AccountRepository accounts,
            IndexService indices, Independence independence, BillResolver billResolver,
            @Lazy WarService warService, ProvinceTransfers transfers, PlayerService playerService,
            WorldCommandRepository commands, WorldEventLog eventLog, GameRules rules, Clock clock,
            Badges badges) {
        this.declarations = declarations;
        this.signatures = signatures;
        this.wars = wars;
        this.participants = participants;
        this.provinces = provinces;
        this.countries = countries;
        this.players = players;
        this.accounts = accounts;
        this.indices = indices;
        this.independence = independence;
        this.billResolver = billResolver;
        this.warService = warService;
        this.transfers = transfers;
        this.playerService = playerService;
        this.commands = commands;
        this.eventLog = eventLog;
        this.rules = rules;
        this.clock = clock;
        this.badges = badges;
    }

    @Transactional
    public View view(Player player, String worldId, String provinceId) {
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = players.findByIdForUpdate(worldId, player.id()).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        playerService.settle(me, now);
        warService.settleDue(world, now);
        WorldProvince province = province(worldId, provinceId);
        return view(world, province, live(worldId, provinceId, now).orElse(null), me, now);
    }

    /**
     * Assina a declaração (a primeira assinatura a abre): estar na província,
     * fora de viagem, nível 20+, conta com 14 dias, 250 diamantes sem
     * devolução e um lema. Na 3ª assinatura, a guerra começa.
     */
    @Transactional
    public SignResult sign(Player player, UUID commandId, String worldId, String provinceId, String motto) {
        String text = motto == null ? "" : motto.trim();
        GameRulesFile.Military military = rules.military();
        if (text.isEmpty() || text.length() > military.independenceMottoMax()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("motto", "o lema tem de 1 a " + military.independenceMottoMax() + " caracteres"));
        }
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.INDEPENDENCE_SIGN, worldId, provinceId)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            return new SignResult(commandId, WorldCommandResult.Status.DUPLICATE, view(player, worldId, provinceId));
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = players.findByIdForUpdate(worldId, player.id()).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        playerService.settle(me, now);
        warService.settleDue(world, now);
        WorldProvince province = provinces.findByIdForUpdate(worldId, provinceId)
                .orElseThrow(() -> new com.warzation.application.ResourceNotFoundException(
                        "Província não encontrada: " + provinceId));
        IndependenceDeclaration declaration = live(worldId, provinceId, now).orElse(null);
        if (declaration != null && declaration.getStatus() == IndependenceDeclaration.Status.GUERRA) {
            throw new WorldRuleException(WorldRuleException.Reason.INDEPENDENCE_NOT_ALLOWED,
                    "A declaração já virou guerra");
        }
        if (declaration == null) {
            provinceProblem(worldId, province, now).ifPresent(problem -> {
                throw new WorldRuleException(WorldRuleException.Reason.INDEPENDENCE_NOT_ALLOWED, problem);
            });
        }
        signerProblem(me, declaration, provinceId, now).ifPresent(problem -> {
            throw new WorldRuleException(WorldRuleException.Reason.INDEPENDENCE_NOT_ALLOWED, problem);
        });
        if (declaration == null) {
            declaration = declarations.save(new IndependenceDeclaration(UUID.randomUUID().toString(), worldId,
                    provinceId, province.getCountryId(), now,
                    now.plus(rules.gameMinutes(military.independenceOpenHours() * 60L))));
            eventLog.record(worldId, WorldEvent.INDEPENDENCE_DECLARED, player.id(), commandId, now,
                    Map.of("provinceId", provinceId, "countryId", province.getCountryId()));
        }
        int cost = signCost(me);
        me.spendDiamonds(cost);
        signatures.save(new IndependenceSignature(declaration.getId(), player.id(), text, cost, now));
        signatures.flush();
        if (signatures.findByDeclarationIdOrderBySignedAt(declaration.getId()).size()
                >= military.independenceSignatures()) {
            startWar(worldId, declaration, now);
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.INDEPENDENCE_SIGN, worldId,
                provinceId, now));
        return new SignResult(commandId, WorldCommandResult.Status.APPLIED,
                view(world, province, declaration, me, now));
    }

    private void startWar(String worldId, IndependenceDeclaration declaration, OffsetDateTime now) {
        GameRulesFile.Military military = rules.military();
        String owner = declaration.getCountryId();
        OffsetDateTime starts = now.plus(rules.gameMinutes(military.independencePreparationMinutes()));
        War war = wars.save(new War(UUID.randomUUID().toString(), worldId, War.Kind.INDEPENDENCIA, owner, owner,
                declaration.getProvinceId(), declaration.getProvinceId(), now, starts,
                starts.plus(rules.gameMinutes(military.warHours() * 60L))));
        declaration.startWar(war.getId());
        eventLog.record(worldId, WorldEvent.INDEPENDENCE_WAR, null, null, now, Map.of(
                "provinceId", declaration.getProvinceId(), "countryId", owner, "warId", war.getId()));
    }

    /**
     * Os rebeldes venceram (Docs/01, seção 9.6): a província vira Estado
     * independente, em paz por 5 dias, sem perder prédios; a eleição de
     * fundação abre em 72 horas. Quem lutou pelos rebeldes vira cidadão dela.
     * O Estado que fica em ditadura volta a república; sem província, acaba.
     */
    void won(World world, War war, OffsetDateTime at) {
        String worldId = world.getId();
        WorldProvince province = province(worldId, war.getTargetProvinceId());
        WorldCountry owner = countries.findById(new WorldKey(worldId, province.getCountryId())).orElseThrow();
        String newId = independence.secede(worldId, owner, province.getId(), at);
        int citizens = 0;
        for (WarParticipant rebel : participants.findByWarIdOrderByDamageDesc(war.getId())) {
            if (rebel.getSide() != War.Side.ATAQUE) {
                continue;
            }
            WorldPlayer player = players.findById(new WorldPlayerKey(worldId, rebel.getAccountId()))
                    .filter(WorldPlayer::isActive).orElse(null);
            if (player != null) {
                independence.leaveOffices(worldId, player.getAccountId());
                player.changeCitizenship(newId);
                citizens++;
            }
        }
        declarations.findByWarId(war.getId()).ifPresent(d -> d.won(newId, at));
        boolean left = provinces.findByWorldId(worldId).stream()
                .anyMatch(p -> owner.getId().equals(p.getCountryId()));
        if (!left) {
            warService.extinguish(worldId, owner, newId, war, at);
        } else if (owner.getGovernmentForm() == GovernmentForm.DITADURA) {
            billResolver.endDictatorship(worldId, owner, at);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("provinceId", province.getId());
        data.put("from", owner.getId());
        data.put("countryId", newId);
        data.put("citizens", citizens);
        eventLog.record(worldId, WorldEvent.INDEPENDENCE_WON, null, null, at, data);
    }

    /** O país nascido da guerra foi fundado: os 3 primeiros assinantes ganham 1.000 diamantes. */
    public void awardFounders(String worldId, String countryId) {
        declarations.findFirstByWorldIdAndNewCountryIdAndStatus(worldId, countryId,
                IndependenceDeclaration.Status.VENCIDA).ifPresent(declaration -> {
                    boolean stillOurs = provinces.findById(new WorldKey(worldId, declaration.getProvinceId()))
                            .map(p -> countryId.equals(p.getCountryId())).orElse(false);
                    if (stillOurs) {
                        GameRulesFile.Military military = rules.military();
                        OffsetDateTime now = OffsetDateTime.now(clock);
                        signatures.findByDeclarationIdOrderBySignedAt(declaration.getId()).stream()
                                .limit(military.independenceSignatures())
                                .forEach(s -> players.findById(new WorldPlayerKey(worldId, s.getAccountId()))
                                        .ifPresent(p -> {
                                            p.addDiamonds(military.independencePrize());
                                            // Junto com o prêmio de fundador, a insígnia İsyancı (Rozetler & Başarımlar).
                                            badges.award(worldId, s.getAccountId(), Badge.ISYANCI, now);
                                        }));
                    }
                    declaration.awarded();
                });
    }

    /** Declaração viva da província, depois de fechar a que venceu o prazo ou perdeu a razão. */
    private Optional<IndependenceDeclaration> live(String worldId, String provinceId, OffsetDateTime now) {
        for (IndependenceDeclaration declaration : declarations.findByWorldIdAndProvinceIdAndStatusIn(worldId,
                provinceId, LIVE)) {
            if (declaration.getStatus() == IndependenceDeclaration.Status.GUERRA) {
                War war = wars.findById(declaration.getWarId()).orElse(null);
                if (war != null && war.getClosedAt() == null) {
                    return Optional.of(declaration);
                }
                if (war != null && war.getResult() != War.Result.ATAQUE) {
                    declaration.close(IndependenceDeclaration.Status.CANCELADA, war.getClosedAt());
                }
                continue;
            }
            WorldProvince province = province(worldId, provinceId);
            if (!declaration.getCountryId().equals(province.getCountryId())) {
                // A província mudou de dono: cai sem devolução.
                declaration.close(IndependenceDeclaration.Status.CANCELADA, now);
            } else if (indexSum(worldId, provinceId) >= rules.military().independenceIndexBelow()) {
                // O governo desenvolveu a província: cai e devolve os diamantes.
                for (IndependenceSignature s : signatures.findByDeclarationIdOrderBySignedAt(declaration.getId())) {
                    players.findById(new WorldPlayerKey(worldId, s.getAccountId()))
                            .ifPresent(p -> p.addDiamonds(s.getDiamonds()));
                }
                declaration.close(IndependenceDeclaration.Status.CANCELADA, now);
            } else if (!now.isBefore(declaration.getExpiresAt())) {
                declaration.close(IndependenceDeclaration.Status.EXPIRADA, declaration.getExpiresAt());
            } else {
                return Optional.of(declaration);
            }
        }
        return Optional.empty();
    }

    /** Por que a província não pode abrir declaração agora; vazio se pode. */
    private Optional<String> provinceProblem(String worldId, WorldProvince province, OffsetDateTime now) {
        GameRulesFile.Military military = rules.military();
        WorldCountry owner = countries.findById(new WorldKey(worldId, province.getCountryId())).orElseThrow();
        if (owner.isAwaitingFounding()) {
            return Optional.of("a província já é independente e espera a fundação");
        }
        int sum = indexSum(worldId, province.getId());
        if (sum >= military.independenceIndexBelow()) {
            return Optional.of("os quatro índices da província somam " + sum + "; precisa ser menos de "
                    + military.independenceIndexBelow());
        }
        if (owner.getIndependentSince() != null && now.isBefore(owner.getIndependentSince()
                .plus(rules.gameMinutes(military.peaceDaysAfterIndependence() * 24L * 60)))) {
            return Optional.of("a província está em paz depois da independência");
        }
        boolean target = wars.findByWorldIdAndClosedAtIsNullOrderByEndsAt(worldId).stream()
                .anyMatch(w -> w.getKind() == War.Kind.CONQUISTA && w.getTargetProvinceId().equals(province.getId()));
        if (target) {
            return Optional.of("a província é alvo de guerra de conquista");
        }
        Optional<War> last = wars.findFirstByWorldIdAndKindAndTargetProvinceIdOrderByDeclaredAtDesc(worldId,
                War.Kind.INDEPENDENCIA, province.getId());
        if (last.isPresent() && last.get().getClosedAt() != null && now.isBefore(last.get().getClosedAt()
                .plus(rules.gameMinutes(military.independenceCooldownDays() * 24L * 60)))) {
            return Optional.of("a última guerra de independência daqui acabou há menos de "
                    + military.independenceCooldownDays() + " dias");
        }
        return Optional.empty();
    }

    /** Por que o jogador não pode assinar; vazio se pode. */
    private Optional<String> signerProblem(WorldPlayer me, IndependenceDeclaration declaration, String provinceId,
            OffsetDateTime now) {
        GameRulesFile.Military military = rules.military();
        if (declaration != null && signatures.existsById(
                new IndependenceSignature.Key(declaration.getId(), me.getAccountId()))) {
            return Optional.of("você já assinou");
        }
        if (me.isTravelingAt(now) || !provinceId.equals(me.getLocationProvinceId())) {
            return Optional.of("assina quem está na província, fora de viagem");
        }
        if (me.getLevel() < military.independenceMinLevel()) {
            return Optional.of("assinar pede nível " + military.independenceMinLevel());
        }
        OffsetDateTime created = accounts.findById(me.getAccountId()).map(Account::getCreatedAt).orElse(now);
        if (now.isBefore(created.plus(rules.gameMinutes(military.independenceAccountDays() * 24L * 60)))) {
            return Optional.of("assinar pede conta com " + military.independenceAccountDays() + " dias");
        }
        if (me.getDiamonds() < signCost(me)) {
            return Optional.of("assinar custa " + signCost(me) + " diamantes");
        }
        return Optional.empty();
    }

    /** Diamantes da assinatura: a classe Rebelde paga a metade (Sınıf Sistemi). */
    int signCost(WorldPlayer me) {
        return me != null && me.hasClass(PlayerClass.REBELDE) ? rules.classes().rebelIndependenceDiamonds()
                : rules.military().independenceDiamonds();
    }

    private View view(World world, WorldProvince province, IndependenceDeclaration declaration, WorldPlayer me,
            OffsetDateTime now) {
        String worldId = world.getId();
        GameRulesFile.Military military = rules.military();
        WorldCountry owner = countries.findById(new WorldKey(worldId, province.getCountryId())).orElseThrow();
        DeclarationView declarationView = null;
        if (declaration != null) {
            List<IndependenceSignature> list = signatures.findByDeclarationIdOrderBySignedAt(declaration.getId());
            Map<String, String> names = accounts.findAllById(list.stream().map(IndependenceSignature::getAccountId)
                    .toList()).stream().collect(Collectors.toMap(Account::getId, Account::getName));
            declarationView = new DeclarationView(declaration.getId(), declaration.getOpenedAt(),
                    declaration.getExpiresAt(), declaration.getStatus(),
                    list.stream().map(s -> new Signer(s.getAccountId(), names.get(s.getAccountId()), s.getMotto(),
                            s.getSignedAt())).toList(),
                    military.independenceSignatures(), declaration.getWarId());
        }
        String provinceProblem = declaration != null ? null : provinceProblem(worldId, province, now).orElse(null);
        String myProblem = declaration != null && declaration.getStatus() == IndependenceDeclaration.Status.GUERRA
                ? "a declaração já virou guerra"
                : provinceProblem != null ? provinceProblem
                        : signerProblem(me, declaration, province.getId(), now).orElse(null);
        return new View(province.getId(), transfers.provinceNameOf(worldId, province.getId()), owner.getId(),
                owner.getName(), indexSum(worldId, province.getId()), military.independenceIndexBelow(),
                provinceProblem, declarationView, myProblem, signCost(me),
                military.independenceMottoMax());
    }

    private int indexSum(String worldId, String provinceId) {
        int sum = 0;
        for (BuildingType type : BuildingType.values()) {
            sum += indices.of(worldId, provinceId, type).value();
        }
        return sum;
    }

    private WorldProvince province(String worldId, String provinceId) {
        return provinces.findById(new WorldKey(worldId, provinceId)).orElseThrow(
                () -> new com.warzation.application.ResourceNotFoundException("Província não encontrada: "
                        + provinceId));
    }
}
