package com.warzation.domain.politics;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Método Hamilton (maior resto), Docs/01, seção 8.4. */
class HamiltonTests {

    @Test
    void wholeQuotasFirstThenTheLargestRemainders() {
        // 50 cadeiras, 100 votos: cotas 23,5 / 16,5 / 10. Sobra 1 cadeira para os restos 0,5 e 0,5:
        // empate de resto, ganha o mais votado (A).
        Map<String, Integer> seats = Hamilton.allocate(List.of(
                new Hamilton.Entry("A", 47, 1),
                new Hamilton.Entry("B", 33, 2),
                new Hamilton.Entry("C", 20, 3)), 50);
        assertThat(seats).containsExactlyInAnyOrderEntriesOf(Map.of("A", 24, "B", 16, "C", 10));
    }

    @Test
    void theClassicHamiltonCase() {
        // Exemplo de livro: 10 cadeiras, votos 5.300 / 2.700 / 2.000 → cotas 5,3 / 2,7 / 2,0.
        Map<String, Integer> seats = Hamilton.allocate(List.of(
                new Hamilton.Entry("A", 5_300, 1),
                new Hamilton.Entry("B", 2_700, 2),
                new Hamilton.Entry("C", 2_000, 3)), 10);
        assertThat(seats).containsExactlyInAnyOrderEntriesOf(Map.of("A", 5, "B", 3, "C", 2));
    }

    @Test
    void tiedRemaindersAndVotesGoToTheOlderParty() {
        // 3 partidos empatados para 50 cadeiras: 16 cada e sobram 2, que vão aos dois mais antigos.
        Map<String, Integer> seats = Hamilton.allocate(List.of(
                new Hamilton.Entry("novo", 10, 3),
                new Hamilton.Entry("velho", 10, 1),
                new Hamilton.Entry("medio", 10, 2)), 50);
        assertThat(seats).containsExactlyInAnyOrderEntriesOf(Map.of("velho", 17, "medio", 17, "novo", 16));
    }

    @Test
    void partiesWithoutVotesGetNothingAndThereIsNoThreshold() {
        Map<String, Integer> seats = Hamilton.allocate(List.of(
                new Hamilton.Entry("grande", 98, 1),
                new Hamilton.Entry("pequeno", 2, 2),
                new Hamilton.Entry("vazio", 0, 3)), 50);
        assertThat(seats).containsExactlyInAnyOrderEntriesOf(Map.of("grande", 49, "pequeno", 1));
    }

    @Test
    void noVotesMeansNoSeats() {
        assertThat(Hamilton.allocate(List.of(new Hamilton.Entry("A", 0, 1)), 50)).isEmpty();
        assertThat(Hamilton.allocate(List.of(), 50)).isEmpty();
    }

    @Test
    void allSeatsAreAlwaysGiven() {
        for (int seats : new int[] {20, 50, 100, 150, 200}) {
            Map<String, Integer> result = Hamilton.allocate(List.of(
                    new Hamilton.Entry("A", 7, 1),
                    new Hamilton.Entry("B", 5, 2),
                    new Hamilton.Entry("C", 3, 3),
                    new Hamilton.Entry("D", 1, 4)), seats);
            assertThat(result.values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(seats);
        }
    }
}
