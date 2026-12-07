package com.warzation.application.world;

import com.warzation.domain.politics.PartyRole;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Partido visto por um jogador (Docs/01, seção 8.2). O livro-caixa só aparece
 * para membros; os demais veem a lista vazia.
 */
public record PartyView(
        String id,
        String name,
        String acronym,
        String manifesto,
        String ideology,
        boolean openAccess,
        String hqProvinceId,
        /** Nome da província sede, do cenário. */
        String hqProvinceName,
        /** País do partido: o dono da província sede. */
        String countryId,
        long treasury,
        /** Salário diário por pessoa de cada cargo pago (o líder não recebe). */
        java.util.Map<PartyRole, Long> salaries,
        /** Nível de cada prédio, contando a obra que já terminou. */
        java.util.Map<com.warzation.domain.politics.PartyBuilding, Integer> buildings,
        /** Obra em curso, ou nulo. */
        Construction construction,
        /** Total investido em prédios e a manutenção cobrada por noite a partir dele. */
        long invested,
        long maintenancePerDay,
        long maintenanceDebt,
        /** Quando a sede pode mudar de novo; nulo se nunca mudou. */
        OffsetDateTime hqMoveAllowedAt,
        /** Só para o líder: para onde a sede iria agora e o custo; nulo para os outros. */
        HqMove hqMove,
        OffsetDateTime foundedAt,
        OffsetDateTime dissolvedAt,
        List<Member> members,
        List<Request> requests,
        List<LedgerLine> ledger) {

    /** {@code elite}: receberia salário e geraria diamantes se a virada do dia fosse agora. */
    public record Member(String accountId, String name, PartyRole role, int level, OffsetDateTime joinedAt,
            boolean active, boolean elite) {
    }

    /** {@code startedAt} é nulo nas obras começadas antes de o início ser gravado. */
    public record Construction(com.warzation.domain.politics.PartyBuilding building, OffsetDateTime startedAt,
            OffsetDateTime endsAt) {
    }

    /**
     * Mudança de sede possível agora: a província onde o líder está, o país
     * dela e o custo (mais caro para outro país, que perde as cadeiras do antigo).
     */
    public record HqMove(String provinceId, String provinceName, String countryId, boolean otherCountry, long cost,
            boolean traveling) {
    }

    public record Request(String accountId, String name, int level, OffsetDateTime requestedAt) {
    }

    public record LedgerLine(String accountId, String name, String kind, long amount, OffsetDateTime at) {
    }

    /** Linha da lista de partidos de um mundo. */
    public record Summary(String id, String name, String acronym, String ideology, boolean openAccess,
            String hqProvinceId, String countryId, int members, String leaderName) {
    }
}
