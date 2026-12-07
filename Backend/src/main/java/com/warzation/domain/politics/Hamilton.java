package com.warzation.domain.politics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Distribuição de cadeiras pelo método Hamilton, o do maior resto
 * (Docs/01, seção 8.4). Conta só com inteiros: a cota de cada partido é
 * {@code votos × cadeiras / total}; a parte inteira vem primeiro, e as
 * cadeiras que sobram vão para os maiores restos.
 *
 * <p>Partido sem votos não recebe cadeira e não há cláusula de barreira.
 * Empate de restos (regra do original a levantar): ganha o partido mais
 * votado; persistindo, o de menor {@code order} (o mais antigo).
 */
public final class Hamilton {

    /** Um partido na disputa: votos e a ordem de desempate (menor ganha). */
    public record Entry(String id, long votes, long order) {
    }

    private Hamilton() {
    }

    /** Cadeiras por partido, na ordem de entrada; só partidos com cadeira aparecem. */
    public static Map<String, Integer> allocate(List<Entry> entries, int seats) {
        if (seats < 0) {
            throw new IllegalArgumentException("cadeiras negativas");
        }
        long total = entries.stream().mapToLong(Entry::votes).sum();
        Map<String, Integer> result = new LinkedHashMap<>();
        if (total == 0 || seats == 0) {
            return result;
        }
        List<Entry> voted = entries.stream().filter(e -> e.votes() > 0).toList();
        Map<String, Long> remainders = new LinkedHashMap<>();
        int given = 0;
        for (Entry entry : voted) {
            long product = Math.multiplyExact(entry.votes(), (long) seats);
            int whole = (int) (product / total);
            result.put(entry.id(), whole);
            remainders.put(entry.id(), product % total);
            given += whole;
        }
        List<Entry> byRemainder = new ArrayList<>(voted);
        byRemainder.sort(Comparator.comparingLong((Entry e) -> remainders.get(e.id())).reversed()
                .thenComparing(Comparator.comparingLong(Entry::votes).reversed())
                .thenComparingLong(Entry::order));
        for (int i = 0; i < seats - given; i++) {
            result.merge(byRemainder.get(i).id(), 1, Integer::sum);
        }
        result.values().removeIf(count -> count == 0);
        return result;
    }
}
