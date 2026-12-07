package com.warzation.application.world;

import com.warzation.domain.politics.Bill;
import com.warzation.domain.politics.BillKind;
import com.warzation.domain.politics.Majority;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Projetos de lei de um país (Docs/01, seção 8.5): os em votação e os
 * últimos decididos. Os votos do parlamento são públicos.
 */
public record BillsView(
        String countryId,
        /** O jogador pode propor e votar (deputado ou gabinete). */
        boolean legislator,
        /** O jogador é o chefe de Estado da república e pode vetar. */
        boolean canVeto,
        /** O jogador é o chefe de Estado do parlamentarismo ou da monarquia e pode devolver projetos. */
        boolean canReturn,
        List<BillView> open,
        List<BillView> recent,
        /** Para a lei de transferência: províncias que o país pode entregar e os países; nulo para quem não legisla. */
        ProvinceTransfers.Options transfer,
        /** Para a autorização de guerra: províncias do país e as vizinhas que podem ser alvo; nulo para quem não legisla. */
        List<WarService.Front> war) {

    public record BillView(
            String id,
            BillKind kind,
            Majority majority,
            boolean vetoable,
            /** O tipo pode ser devolvido ao parlamento (uma vez). */
            boolean returnable,
            /** Quando foi devolvido; nulo se não foi. Devolvido precisa de 60% de sim entre os votos dados. */
            OffsetDateTime returnedAt,
            String title,
            String description,
            String params,
            PoliticsView.Person proposer,
            OffsetDateTime proposedAt,
            OffsetDateTime endsAt,
            Bill.Status status,
            OffsetDateTime closedAt,
            int yes,
            int no,
            Integer eligible,
            /** Voto do jogador: verdadeiro = sim; nulo se não votou. */
            Boolean myVote,
            List<PoliticsView.Person> yesVoters,
            List<PoliticsView.Person> noVoters,
            /** Transferência: "Província para País" ou, na aprovação, "Província de País". */
            String subject) {
    }
}
