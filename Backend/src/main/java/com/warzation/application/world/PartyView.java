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
        /** País do partido: o dono da província sede. */
        String countryId,
        long treasury,
        OffsetDateTime foundedAt,
        OffsetDateTime dissolvedAt,
        List<Member> members,
        List<Request> requests,
        List<LedgerLine> ledger) {

    public record Member(String accountId, String name, PartyRole role, int level, OffsetDateTime joinedAt,
            boolean active) {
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
