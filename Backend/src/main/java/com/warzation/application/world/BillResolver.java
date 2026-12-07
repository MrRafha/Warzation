package com.warzation.application.world;

import com.warzation.application.rules.GameRules;
import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.politics.Bill;
import com.warzation.domain.politics.BillRepository;
import com.warzation.domain.politics.BillVote;
import com.warzation.domain.politics.BillVoteRepository;
import com.warzation.domain.politics.CabinetMember;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.politics.ParliamentSeat;
import com.warzation.domain.politics.ParliamentSeatRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Fecha projetos de lei vencidos e aplica o efeito dos aprovados no horário
 * do fim da votação (Docs/01, seção 8.5). Chamado com o país bloqueado,
 * dentro da resolução do calendário político ({@link ElectionService}).
 */
@Component
public class BillResolver {

    private final BillRepository bills;
    private final BillVoteRepository billVotes;
    private final ParliamentSeatRepository seats;
    private final WorldCountryRepository countries;
    private final WorldEventLog eventLog;
    private final CabinetMemberRepository cabinet;
    private final PrimeMinisters primeMinisters;
    private final GameRules rules;

    public BillResolver(BillRepository bills, BillVoteRepository billVotes, ParliamentSeatRepository seats,
            WorldCountryRepository countries, WorldEventLog eventLog, CabinetMemberRepository cabinet,
            PrimeMinisters primeMinisters, GameRules rules) {
        this.cabinet = cabinet;
        this.primeMinisters = primeMinisters;
        this.rules = rules;
        this.bills = bills;
        this.billVotes = billVotes;
        this.seats = seats;
        this.countries = countries;
        this.eventLog = eventLog;
    }

    /**
     * Quem propõe e vota: deputados com cadeira e o gabinete (quem governa e
     * os ministros). Ministro deputado conta uma vez. No parlamentarismo, o
     * presidente simbólico não vota; quem governa é o primeiro-ministro.
     */
    public Set<String> legislators(String worldId, WorldCountry country) {
        Set<String> result = new LinkedHashSet<>();
        if (country.getRulerAccountId() != null) {
            result.add(country.getRulerAccountId());
        }
        seats.findByWorldIdAndCountryIdOrderBySeatNo(worldId, country.getId()).stream()
                .map(ParliamentSeat::getAccountId)
                .filter(Objects::nonNull)
                .forEach(result::add);
        cabinet.findByWorldIdAndCountryId(worldId, country.getId()).stream()
                .map(CabinetMember::getAccountId)
                .forEach(result::add);
        return result;
    }

    /** Fecha, na ordem, os projetos cuja votação terminou até {@code until}. */
    public void closeDue(String worldId, WorldCountry country, OffsetDateTime until) {
        for (Bill bill : bills.findDue(worldId, country.getId(), until)) {
            close(worldId, country, bill);
        }
    }

    private void close(String worldId, WorldCountry country, Bill bill) {
        // Voto de quem perdeu o direito (saiu do parlamento ou do gabinete) é anulado.
        Set<String> eligible = legislators(worldId, country);
        int yes = 0;
        int no = 0;
        for (BillVote vote : billVotes.findByBillId(bill.getId())) {
            if (!eligible.contains(vote.getVoterAccountId())) {
                continue;
            }
            if (vote.isApprove()) {
                yes++;
            } else {
                no++;
            }
        }
        Bill.Status status = Bill.Status.REJEITADO;
        if (approves(bill, yes, no, eligible.size())) {
            status = apply(worldId, country, bill, bill.getEndsAt()) ? Bill.Status.APROVADO
                    : Bill.Status.NAO_APLICADO;
        }
        bill.decide(status, bill.getEndsAt(), yes, no, eligible.size());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", country.getId());
        data.put("billId", bill.getId());
        data.put("kind", bill.getKind().name());
        data.put("status", status.name());
        data.put("yes", yes);
        data.put("no", no);
        data.put("eligible", eligible.size());
        eventLog.record(worldId, WorldEvent.BILL_CLOSED, null, null, bill.getEndsAt(), data);
    }

    /**
     * Resolução imediata (Docs/01, seção 8.5): o voto de quem tem o poder
     * decide o projeto na hora. Os votos dados até aqui ficam registrados.
     */
    public void resolveNow(String worldId, WorldCountry country, Bill bill, boolean approve,
            OffsetDateTime at, String accountId) {
        int yes = 0;
        int no = 0;
        for (BillVote vote : billVotes.findByBillId(bill.getId())) {
            if (vote.isApprove()) {
                yes++;
            } else {
                no++;
            }
        }
        int eligible = legislators(worldId, country).size();
        Bill.Status status = !approve ? Bill.Status.REJEITADO
                : apply(worldId, country, bill, at) ? Bill.Status.APROVADO : Bill.Status.NAO_APLICADO;
        bill.decide(status, at, yes, no, eligible);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", country.getId());
        data.put("billId", bill.getId());
        data.put("kind", bill.getKind().name());
        data.put("status", status.name());
        data.put("immediate", true);
        eventLog.record(worldId, WorldEvent.BILL_CLOSED, accountId, null, at, data);
    }

    /**
     * A maioria do tipo; o projeto devolvido ao parlamento precisa ainda de um
     * mínimo de sim entre os votos dados (Docs/01, seção 8.5).
     */
    private boolean approves(Bill bill, int yes, int no, int eligible) {
        if (!bill.getKind().majority().approves(yes, no, eligible)) {
            return false;
        }
        return bill.getReturnedAt() == null
                || (long) yes * 100 >= (long) rules.politics().returnedBillMinPercent() * (yes + no);
    }

    /**
     * Troca de forma permitida agora (Docs/01, seção 8.1): por enquanto entre
     * república e parlamentarismo, e não antes de acabar a trava da última troca.
     */
    public boolean formChangeAllowed(WorldCountry country, GovernmentForm target, OffsetDateTime at) {
        GovernmentForm current = country.getGovernmentForm();
        boolean pair = (current == GovernmentForm.REPUBLICA && target == GovernmentForm.REPUBLICA_PARLAMENTARISTA)
                || (current == GovernmentForm.REPUBLICA_PARLAMENTARISTA && target == GovernmentForm.REPUBLICA);
        return pair && !formLocked(country, at);
    }

    public boolean formLocked(WorldCountry country, OffsetDateTime at) {
        OffsetDateTime until = formLockedUntil(country);
        return until != null && at.isBefore(until);
    }

    public OffsetDateTime formLockedUntil(WorldCountry country) {
        return country.getFormChangedAt() == null ? null
                : country.getFormChangedAt().plus(rules.gameMinutes(rules.politics().formLockDays() * 24L * 60));
    }

    /** Aplica o efeito; falso se a lei passou mas não dá para aplicar. */
    private boolean apply(String worldId, WorldCountry country, Bill bill, OffsetDateTime at) {
        String params = bill.getParams();
        switch (bill.getKind()) {
            case IMPOSTO -> {
                String[] parts = params.split(":");
                int percent = Integer.parseInt(parts[1]);
                if ("TODOS".equals(parts[0])) {
                    for (FactoryType type : FactoryType.values()) {
                        country.setTax(type, percent);
                    }
                } else {
                    country.setTax(FactoryType.valueOf(parts[0]), percent);
                }
                return true;
            }
            case TAMANHO_PARLAMENTO -> {
                country.setParliamentSize(Integer.parseInt(params));
                return true;
            }
            case NOME_DO_ESTADO -> {
                boolean taken = countries.findByWorldId(worldId).stream()
                        .anyMatch(c -> !c.getId().equals(country.getId()) && c.getName().equalsIgnoreCase(params));
                if (taken) {
                    return false;
                }
                country.rename(params);
                return true;
            }
            case FORMA_DE_GOVERNO -> {
                GovernmentForm target = GovernmentForm.valueOf(params);
                if (!formChangeAllowed(country, target, at)) {
                    return false;
                }
                GovernmentForm from = country.getGovernmentForm();
                country.changeForm(target, at);
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("countryId", country.getId());
                data.put("from", from.name());
                data.put("to", target.name());
                eventLog.record(worldId, WorldEvent.GOVERNMENT_FORM_CHANGED, null, null, at, data);
                if (target.parliamentary()) {
                    // Sem eleição nova: vale o último resultado do parlamento.
                    changePrimeMinister(worldId, country, primeMinisters.choose(worldId, country).orElse(null), at);
                }
                return true;
            }
            case MOCAO_DE_CENSURA -> {
                if (!country.getGovernmentForm().parliamentary()
                        || primeMinisters.officeCandidateProblem(worldId, country, params, at).isPresent()) {
                    return false;
                }
                changePrimeMinister(worldId, country, params, at);
                return true;
            }
            default -> {
                // Lei genérica e orçamento não têm efeito automático.
                return true;
            }
        }
    }

    /** Troca o primeiro-ministro e registra o evento (também depois da eleição). */
    public void changePrimeMinister(String worldId, WorldCountry country, String accountId, OffsetDateTime at) {
        if (java.util.Objects.equals(accountId, country.getPrimeMinisterAccountId())) {
            return;
        }
        primeMinisters.appoint(worldId, country, accountId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", country.getId());
        data.put("accountId", accountId);
        eventLog.record(worldId, WorldEvent.PRIME_MINISTER_CHANGED, null, null, at, data);
    }
}
