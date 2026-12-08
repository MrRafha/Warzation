package com.warzation.application.world;

import com.warzation.application.rules.GameRules;
import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.politics.Bill;
import com.warzation.domain.politics.BillRepository;
import com.warzation.domain.politics.BillKind;
import com.warzation.domain.politics.BillVote;
import com.warzation.domain.politics.BillVoteRepository;
import com.warzation.domain.politics.CabinetMember;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.Election;
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.politics.NobleTitleRepository;
import com.warzation.domain.politics.ParliamentSeat;
import com.warzation.domain.politics.ParliamentSeatRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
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
    private final NobleTitleRepository titles;
    private final com.warzation.domain.politics.ElectionRepository elections;
    private final com.warzation.domain.politics.ElectionCandidateRepository electionCandidates;
    private final com.warzation.domain.politics.ElectionVoteRepository electionVotes;
    private final ProvinceTransfers transfers;
    private final Independence independence;
    private final WarService wars;
    private final com.warzation.domain.world.WorldRepository worlds;

    public BillResolver(BillRepository bills, BillVoteRepository billVotes, ParliamentSeatRepository seats,
            WorldCountryRepository countries, WorldEventLog eventLog, CabinetMemberRepository cabinet,
            PrimeMinisters primeMinisters, GameRules rules, NobleTitleRepository titles,
            com.warzation.domain.politics.ElectionRepository elections,
            com.warzation.domain.politics.ElectionCandidateRepository electionCandidates,
            com.warzation.domain.politics.ElectionVoteRepository electionVotes,
            ProvinceTransfers transfers, @org.springframework.context.annotation.Lazy Independence independence,
            @org.springframework.context.annotation.Lazy WarService wars,
            com.warzation.domain.world.WorldRepository worlds) {
        this.wars = wars;
        this.worlds = worlds;
        this.independence = independence;
        this.transfers = transfers;
        this.elections = elections;
        this.electionCandidates = electionCandidates;
        this.electionVotes = electionVotes;
        this.titles = titles;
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
        if (country.getGovernmentForm() == GovernmentForm.DITADURA) {
            // Parlamento dissolvido: o ditador e os ministros que agem na própria área (Economia, Defesa e
            // Relações Exteriores); requireDictatorshipRole limita o que cada um propõe e vota.
            if (country.getHeadAccountId() != null) {
                result.add(country.getHeadAccountId());
            }
            cabinet.findByWorldIdAndCountryId(worldId, country.getId()).stream()
                    .filter(m -> m.getRole() == com.warzation.domain.politics.CabinetRole.ECONOMIA
                            || m.getRole() == com.warzation.domain.politics.CabinetRole.DEFESA
                            || m.getRole() == com.warzation.domain.politics.CabinetRole.RELACOES_EXTERIORES)
                    .map(CabinetMember::getAccountId)
                    .forEach(result::add);
            return result;
        }
        if (country.getRulerAccountId() != null) {
            result.add(country.getRulerAccountId());
        }
        // O monarca vota (o prestígio dinástico conta os votos dele) e propõe o herdeiro.
        if (country.getGovernmentForm() == GovernmentForm.MONARQUIA_CONSTITUCIONAL && country.getHeadAccountId() != null) {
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
            // A declaração de ditadura derruba as outras leis em votação.
            if (bill.isOpen()) {
                close(worldId, country, bill);
            }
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
        if (passesAtDeadline(worldId, country, bill, yes, no, eligible)) {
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
     * No prazo: na ditadura, passa só o que o ditador aprovou (sem decisão, a
     * lei cai); a aprovação de transferência precisa do voto do chefe do
     * governo; o resto segue a maioria do tipo.
     */
    private boolean passesAtDeadline(String worldId, WorldCountry country, Bill bill, int yes, int no,
            Set<String> eligible) {
        List<BillVote> votes = billVotes.findByBillId(bill.getId());
        if (country.getGovernmentForm() == GovernmentForm.DITADURA) {
            String dictator = country.getHeadAccountId();
            return dictator != null && votes.stream()
                    .anyMatch(v -> v.getVoterAccountId().equals(dictator) && v.isApprove());
        }
        if (bill.getKind() == BillKind.APROVACAO_DE_TRANSFERENCIA) {
            String ruler = country.getRulerAccountId();
            if (ruler == null || votes.stream().noneMatch(v -> v.getVoterAccountId().equals(ruler))) {
                return false;
            }
        }
        return approves(bill, yes, no, eligible.size());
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
        if (!bill.getKind().majorityFor(bill.getParams()).approves(yes, no, eligible)) {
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
        boolean pair = switch (current) {
            case REPUBLICA -> target == GovernmentForm.REPUBLICA_PARLAMENTARISTA
                    || target == GovernmentForm.MONARQUIA_CONSTITUCIONAL;
            case REPUBLICA_PARLAMENTARISTA -> target == GovernmentForm.REPUBLICA
                    || target == GovernmentForm.MONARQUIA_CONSTITUCIONAL;
            case MONARQUIA_CONSTITUCIONAL -> target == GovernmentForm.REPUBLICA;
            // Da ditadura só se sai pela declaração de república (parte 6c).
            case DITADURA -> false;
        };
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
                String[] parts = params.split(":", 2);
                GovernmentForm target = GovernmentForm.valueOf(parts[0]);
                String monarch = parts.length > 1 ? parts[1] : null;
                if (!formChangeAllowed(country, target, at)) {
                    return false;
                }
                if (target == GovernmentForm.MONARQUIA_CONSTITUCIONAL && (monarch == null
                        || primeMinisters.officeCandidateProblem(worldId, country, monarch, at, true).isPresent())) {
                    return false;
                }
                GovernmentForm from = country.getGovernmentForm();
                if (from == GovernmentForm.MONARQUIA_CONSTITUCIONAL) {
                    endMonarchy(worldId, country, target, at);
                } else {
                    country.changeForm(target, at);
                }
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("countryId", country.getId());
                data.put("from", from.name());
                data.put("to", target.name());
                if (monarch != null) {
                    data.put("monarch", monarch);
                }
                eventLog.record(worldId, WorldEvent.GOVERNMENT_FORM_CHANGED, null, null, at, data);
                if (monarch != null) {
                    crown(worldId, country, monarch, at, true);
                }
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
            case DECLARACAO_DE_DITADURA -> {
                if (country.getGovernmentForm() != GovernmentForm.REPUBLICA || formLocked(country, at)
                        || !bill.getProposerAccountId().equals(country.getHeadAccountId())) {
                    return false;
                }
                declareDictatorship(worldId, country, bill, at);
                return true;
            }
            case DECLARACAO_DE_REPUBLICA -> {
                if (country.getGovernmentForm() != GovernmentForm.DITADURA || formLocked(country, at)
                        || !bill.getProposerAccountId().equals(country.getHeadAccountId())) {
                    return false;
                }
                country.changeForm(GovernmentForm.REPUBLICA, at);
                formChanged(worldId, country, GovernmentForm.DITADURA, at);
                openElectionNow(worldId, country, at);
                return true;
            }
            case TRANSFERENCIA_DE_PROVINCIA -> {
                return transfers.approvedByGiver(worldId, country, bill, at);
            }
            case APROVACAO_DE_TRANSFERENCIA -> {
                return transfers.approvedByReceiver(worldId, country, bill, at);
            }
            case AUTORIZACAO_DE_GUERRA -> {
                return wars.declare(worlds.findById(worldId).orElseThrow(), country, bill, at);
            }
            case POLITICA_DE_FRONTEIRAS -> {
                country.setBordersClosed("FECHADAS".equals(params));
                return true;
            }
            case CENSURA_DE_IMPRENSA -> {
                country.setPressCensored("ATIVA".equals(params));
                return true;
            }
            case INDEPENDENCIA_DE_PROVINCIA -> {
                return independence.declare(worldId, country, bill, at);
            }
            case APROVACAO_DE_HERDEIRO -> {
                if (country.getGovernmentForm() != GovernmentForm.MONARQUIA_CONSTITUCIONAL
                        || params.equals(country.getPrimeMinisterAccountId())
                        || PrimeMinisters.isHeir(country, params)
                        || primeMinisters.officeCandidateProblem(worldId, country, params, at).isPresent()) {
                    return false;
                }
                if (country.getHeir1AccountId() == null) {
                    country.setHeirs(params, null);
                } else if (country.getHeir2AccountId() == null) {
                    country.setHeirs(country.getHeir1AccountId(), params);
                } else {
                    return false;
                }
                // O herdeiro aprovado deixa o ministério; a cadeira, na arrumação das cadeiras.
                leaveCabinet(worldId, country, params);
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

    /**
     * Põe o monarca no trono: ele deixa o ministério e, se era o
     * primeiro-ministro, o cargo fica para a escolha seguinte.
     */
    public void crown(String worldId, WorldCountry country, String accountId, OffsetDateTime at, boolean newDynasty) {
        if (accountId.equals(country.getPrimeMinisterAccountId())) {
            changePrimeMinister(worldId, country, null, at);
        }
        country.crown(accountId, at, newDynasty);
        leaveCabinet(worldId, country, accountId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", country.getId());
        data.put("accountId", accountId);
        data.put("newDynasty", newDynasty);
        eventLog.record(worldId, WorldEvent.MONARCH_CROWNED, null, null, at, data);
    }

    /**
     * Fim da monarquia (lei ou trono sem herdeiro): herdeiros, prestígio e
     * títulos caem. Na volta à república, o primeiro-ministro vira o chefe de
     * Estado até a próxima eleição (decisão do Warzation, provisória).
     */
    /** A ditadura cai (guerra de independência perdida): volta a república e a eleição começa na hora. */
    public void endDictatorship(String worldId, WorldCountry country, OffsetDateTime at) {
        country.changeForm(GovernmentForm.REPUBLICA, at);
        formChanged(worldId, country, GovernmentForm.DITADURA, at);
        cancelOpenElection(worldId, country);
        openElectionNow(worldId, country, at);
    }

    /** A eleição começa na hora: candidaturas já, votação depois do prazo de candidatura. */
    private void openElectionNow(String worldId, WorldCountry country, OffsetDateTime at) {
        var politics = rules.politics();
        OffsetDateTime start = at.plus(rules.gameMinutes(politics.electionCandidacyHours() * 60L));
        OffsetDateTime end = start.plus(rules.gameMinutes(politics.electionVotingHours() * 60L));
        Election election = elections.save(new Election(java.util.UUID.randomUUID().toString(), worldId,
                country.getId(), at, start, end, country.getParliamentSize()));
        eventLog.record(worldId, WorldEvent.ELECTION_OPENED, null, null, at, Map.of(
                "countryId", country.getId(), "electionId", election.getId(),
                "votingStartsAt", start.toString(), "votingEndsAt", end.toString()));
    }

    private void cancelOpenElection(String worldId, WorldCountry country) {
        elections.findFirstByWorldIdAndCountryIdAndClosedAtIsNullOrderByVotingStartsAt(worldId, country.getId())
                .ifPresent(open -> {
                    electionVotes.deleteAll(electionVotes.findByElectionIdOrderByVotedAt(open.getId()));
                    electionCandidates.deleteAll(electionCandidates.findByElectionId(open.getId()));
                    elections.delete(open);
                    elections.flush();
                });
    }

    /**
     * Revolta vencida (Docs/01, seção 9.5): gabinete e parlamento esvaziados,
     * leis em votação caem, ditadura volta a república. O rebelde que mais
     * bateu vira chefe de Estado; no parlamentarismo e na monarquia, vira
     * primeiro-ministro e a forma fica (a monarquia com prestígio abaixo de 50
     * cai). A eleição começa na hora e, por 48 horas, o país não declara
     * guerra de conquista.
     */
    public void revolutionWon(String worldId, WorldCountry country, String leader, OffsetDateTime at) {
        cabinet.deleteAll(cabinet.findByWorldIdAndCountryId(worldId, country.getId()));
        cabinet.flush();
        seats.deleteAll(seats.findByWorldIdAndCountryIdOrderBySeatNo(worldId, country.getId()));
        seats.flush();
        for (Bill open : bills.findByWorldIdAndCountryIdAndStatusOrderByEndsAt(worldId, country.getId(),
                Bill.Status.ABERTO)) {
            open.stop(Bill.Status.REJEITADO, at);
        }
        GovernmentForm form = country.getGovernmentForm();
        if (form == GovernmentForm.DITADURA) {
            country.changeForm(GovernmentForm.REPUBLICA, at);
            formChanged(worldId, country, GovernmentForm.DITADURA, at);
        } else if (form == GovernmentForm.MONARQUIA_CONSTITUCIONAL
                && country.getDynastyPrestige() < rules.military().revoltMonarchyPrestige()) {
            endMonarchy(worldId, country, GovernmentForm.REPUBLICA, at);
            formChanged(worldId, country, GovernmentForm.MONARQUIA_CONSTITUCIONAL, at);
        }
        if (leader != null) {
            if (country.getGovernmentForm().parliamentary()) {
                country.setPrimeMinister(leader);
            } else {
                country.setHead(leader);
            }
        }
        country.revoltWon(at);
        cancelOpenElection(worldId, country);
        openElectionNow(worldId, country, at);
    }

    public void endMonarchy(String worldId, WorldCountry country, GovernmentForm target, OffsetDateTime at) {
        String primeMinister = country.getPrimeMinisterAccountId();
        country.changeForm(target, at);
        country.setHead(primeMinister);
        titles.deleteAll(titles.findByWorldIdAndCountryIdOrderByGrantedAt(worldId, country.getId()));
        titles.flush();
    }

    private void leaveCabinet(String worldId, WorldCountry country, String accountId) {
        cabinet.findByWorldIdAndAccountId(worldId, accountId)
                .filter(member -> member.getCountryId().equals(country.getId()))
                .ifPresent(member -> {
                    cabinet.delete(member);
                    cabinet.flush();
                });
    }

    /**
     * Ditadura (Docs/01, seção 8.1): quem propôs (o chefe de Estado) vira
     * ditador, o parlamento é dissolvido, as outras leis em votação são
     * rejeitadas e a eleição em curso é cancelada.
     */
    private void declareDictatorship(String worldId, WorldCountry country, Bill declaration, OffsetDateTime at) {
        country.changeForm(GovernmentForm.DITADURA, at);
        formChanged(worldId, country, GovernmentForm.REPUBLICA, at);
        seats.deleteAll(seats.findByWorldIdAndCountryIdOrderBySeatNo(worldId, country.getId()));
        seats.flush();
        for (Bill other : bills.findByWorldIdAndCountryIdAndStatusOrderByEndsAt(worldId, country.getId(),
                Bill.Status.ABERTO)) {
            // A aprovação de transferência segue (Docs/01, seção 8.1).
            if (!other.getId().equals(declaration.getId())
                    && other.getKind() != BillKind.APROVACAO_DE_TRANSFERENCIA) {
                other.stop(Bill.Status.REJEITADO, at);
            }
        }
        cancelOpenElection(worldId, country);
    }

    private void formChanged(String worldId, WorldCountry country, GovernmentForm from, OffsetDateTime at) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", country.getId());
        data.put("from", from.name());
        data.put("to", country.getGovernmentForm().name());
        data.put("head", country.getHeadAccountId());
        eventLog.record(worldId, WorldEvent.GOVERNMENT_FORM_CHANGED, null, null, at, data);
    }
}
