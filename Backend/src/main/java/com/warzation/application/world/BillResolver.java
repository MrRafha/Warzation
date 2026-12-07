package com.warzation.application.world;

import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.politics.Bill;
import com.warzation.domain.politics.BillRepository;
import com.warzation.domain.politics.BillVote;
import com.warzation.domain.politics.BillVoteRepository;
import com.warzation.domain.politics.CabinetMember;
import com.warzation.domain.politics.CabinetMemberRepository;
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

    public BillResolver(BillRepository bills, BillVoteRepository billVotes, ParliamentSeatRepository seats,
            WorldCountryRepository countries, WorldEventLog eventLog, CabinetMemberRepository cabinet) {
        this.cabinet = cabinet;
        this.bills = bills;
        this.billVotes = billVotes;
        this.seats = seats;
        this.countries = countries;
        this.eventLog = eventLog;
    }

    /**
     * Quem propõe e vota: deputados com cadeira e o gabinete (chefe de Estado
     * e ministros). Ministro deputado conta uma vez.
     */
    public Set<String> legislators(String worldId, WorldCountry country) {
        Set<String> result = new LinkedHashSet<>();
        if (country.getHeadAccountId() != null) {
            result.add(country.getHeadAccountId());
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
        if (bill.getKind().majority().approves(yes, no, eligible.size())) {
            status = apply(worldId, country, bill) ? Bill.Status.APROVADO : Bill.Status.NAO_APLICADO;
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
                : apply(worldId, country, bill) ? Bill.Status.APROVADO : Bill.Status.NAO_APLICADO;
        bill.decide(status, at, yes, no, eligible);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", country.getId());
        data.put("billId", bill.getId());
        data.put("kind", bill.getKind().name());
        data.put("status", status.name());
        data.put("immediate", true);
        eventLog.record(worldId, WorldEvent.BILL_CLOSED, accountId, null, at, data);
    }

    /** Aplica o efeito; falso se a lei passou mas não dá para aplicar. */
    private boolean apply(String worldId, WorldCountry country, Bill bill) {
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
            default -> {
                // Lei genérica e orçamento não têm efeito automático.
                return true;
            }
        }
    }
}
