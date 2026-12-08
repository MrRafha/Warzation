package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.clock.DayStep;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.politics.Party;
import com.warzation.domain.politics.PartyLedgerEntry;
import com.warzation.domain.politics.PartyLedgerRepository;
import com.warzation.domain.politics.PartyRepository;
import com.warzation.domain.politics.PartyRole;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerRepository;
import java.math.BigInteger;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Virada do dia dos partidos (Docs/01, seção 8.2), na ordem: inatividade de
 * 14 dias, obra de prédio que terminou, manutenção dos prédios (0,5% do total
 * investido; o que faltar vira dívida), salários e diamantes dos membros de
 * elite.
 *
 * <p>Bloqueia os partidos (em ordem de id) e depois todos os jogadores do
 * mundo (em ordem de conta), a mesma ordem dos comandos de partido.
 */
@Component
@Order(10)
public class PartyDay implements DayStep {

    private static final List<PartyRole> ELITE_ROLES = List.of(PartyRole.VICE, PartyRole.PORTA_VOZ,
            PartyRole.SECRETARIO);

    private final PartyRepository parties;
    private final PartyLedgerRepository ledger;
    private final WorldPlayerRepository players;
    private final PartyService partyService;
    private final WorldEventLog eventLog;
    private final PartyElite elite;
    private final GameRules rules;

    public PartyDay(PartyRepository parties, PartyLedgerRepository ledger, WorldPlayerRepository players,
            PartyService partyService, WorldEventLog eventLog, PartyElite elite, GameRules rules) {
        this.parties = parties;
        this.ledger = ledger;
        this.players = players;
        this.partyService = partyService;
        this.eventLog = eventLog;
        this.elite = elite;
        this.rules = rules;
    }

    @Override
    public void apply(World world, long day, OffsetDateTime at) {
        List<Party> active = parties.findActiveForUpdate(world.getId());
        if (active.isEmpty()) {
            return;
        }
        List<WorldPlayer> all = players.findAllForUpdate(world.getId());
        for (Party party : active) {
            party.settle(at);
            if (applyInactivity(world, party, all, at)) {
                long maintenance = party.getInvested() * rules.politics().partyMaintenancePermille() / 1000;
                party.chargeMaintenance(maintenance);
                pay(world, day, party, members(party, all), at, maintenance);
            }
        }
    }

    /**
     * Tira do partido quem ficou inativo. O líder inativo perde a liderança
     * para o vice ativo, senão para o membro visto por último; sem ninguém
     * ativo, o partido fecha. Devolve se o partido continua aberto.
     */
    private boolean applyInactivity(World world, Party party, List<WorldPlayer> all, OffsetDateTime at) {
        List<WorldPlayer> members = members(party, all);
        List<WorldPlayer> gone = members.stream().filter(p -> elite.isInactive(p, at)).toList();
        if (gone.isEmpty()) {
            return true;
        }
        List<WorldPlayer> staying = members.stream().filter(p -> !gone.contains(p)).toList();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("partyId", party.getId());
        data.put("left", gone.stream().map(WorldPlayer::getAccountId).toList());
        if (staying.isEmpty()) {
            data.put("closed", true);
            data.putAll(partyService.close(party, all, at));
            eventLog.record(world.getId(), WorldEvent.PARTY_INACTIVITY, null, null, at, data);
            return false;
        }
        boolean leaderGone = gone.stream().anyMatch(p -> p.getPartyRole() == PartyRole.LIDER);
        if (leaderGone) {
            WorldPlayer successor = staying.stream()
                    .filter(p -> p.getPartyRole() == PartyRole.VICE)
                    .findFirst()
                    .orElseGet(() -> staying.stream()
                            .min(Comparator.comparing(WorldPlayer::getLastSeenAt).reversed()
                                    .thenComparing(WorldPlayer::getPartyJoinedAt)
                                    .thenComparing(WorldPlayer::getAccountId))
                            .orElseThrow());
            successor.setPartyRole(PartyRole.LIDER);
            data.put("newLeader", successor.getAccountId());
        }
        gone.forEach(WorldPlayer::leaveParty);
        eventLog.record(world.getId(), WorldEvent.PARTY_INACTIVITY, null, null, at, data);
        return true;
    }

    /**
     * Salários aos membros de elite (o líder não recebe); com caixa
     * insuficiente, todos recebem a mesma proporção. Depois, cada membro de
     * elite gera diamantes: metade ao líder, metade dividida entre os cargos de
     * elite (sem eles, tudo ao líder). Os diamantes não saem do caixa.
     */
    private void pay(World world, long day, Party party, List<WorldPlayer> members, OffsetDateTime at,
            long maintenance) {
        List<WorldPlayer> elites = members.stream().filter(p -> elite.isElite(p, at)).toList();
        if (elites.isEmpty() && maintenance == 0) {
            return;
        }
        long due = elites.stream().mapToLong(p -> party.salary(p.getPartyRole())).sum();
        long treasury = party.getTreasury();
        long paid = 0;
        // Com dívida de manutenção, os salários não saem.
        if (due > 0 && treasury > 0 && !party.inDebt()) {
            for (WorldPlayer member : elites) {
                long salary = party.salary(member.getPartyRole());
                long amount = due <= treasury ? salary : proportion(salary, treasury, due);
                if (amount > 0) {
                    member.earn(amount, MoneyMove.PARTIDO);
                    ledger.save(new PartyLedgerEntry(party.getId(), member.getAccountId(), PartyLedgerEntry.SALARY,
                            amount, at));
                    paid += amount;
                }
            }
            party.withdraw(paid);
        }

        int diamonds = Math.multiplyExact(elites.size(), rules.politics().partyDiamondsPerElite());
        Optional<WorldPlayer> leader = members.stream().filter(p -> p.getPartyRole() == PartyRole.LIDER).findFirst();
        if (diamonds > 0 && leader.isPresent()) {
            List<WorldPlayer> roles = new ArrayList<>(elites.stream()
                    .filter(p -> ELITE_ROLES.contains(p.getPartyRole()))
                    .toList());
            int each = roles.isEmpty() ? 0 : (diamonds - diamonds / 2) / roles.size();
            roles.forEach(p -> p.addDiamonds(each));
            leader.get().addDiamonds(diamonds - each * roles.size());
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("partyId", party.getId());
        data.put("day", day);
        data.put("elite", elites.size());
        data.put("salariesDue", due);
        data.put("salariesPaid", paid);
        data.put("diamonds", diamonds);
        data.put("maintenance", maintenance);
        data.put("maintenanceDebt", party.getMaintenanceDebt());
        eventLog.record(world.getId(), WorldEvent.PARTY_DAY, null, null, at, data);
    }

    /** {@code salary × treasury / due}, arredondado para baixo, sem estouro. */
    static long proportion(long salary, long treasury, long due) {
        return BigInteger.valueOf(salary).multiply(BigInteger.valueOf(treasury))
                .divide(BigInteger.valueOf(due)).longValueExact();
    }

    private static List<WorldPlayer> members(Party party, List<WorldPlayer> all) {
        return all.stream().filter(p -> party.getId().equals(p.getPartyId())).toList();
    }
}
