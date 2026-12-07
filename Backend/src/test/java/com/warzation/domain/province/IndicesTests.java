package com.warzation.domain.province;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IndicesTests {

    @Test
    void followsTheWikiExampleWithTwoHundredProvinces() {
        // 200 regiões com hospital: 1º 10+, do 2º ao 21º 10, do 22º ao 41º 9, o último 1.
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 1; i <= 200; i++) {
            counts.put("p" + i, 1_000 - i);
        }
        counts.put("sem", 0);
        Map<String, ProvinceIndex> index = Indices.rank(counts, 10);
        assertThat(index.get("p1")).isEqualTo(new ProvinceIndex(10, true));
        assertThat(index.get("p1").label()).isEqualTo("10+");
        assertThat(index.get("p2").value()).isEqualTo(10);
        assertThat(index.get("p21").value()).isEqualTo(10);
        assertThat(index.get("p22").value()).isEqualTo(9);
        assertThat(index.get("p41").value()).isEqualTo(9);
        assertThat(index.get("p42").value()).isEqualTo(8);
        assertThat(index.get("p200").value()).isEqualTo(1);
        assertThat(index.get("sem")).isEqualTo(ProvinceIndex.ZERO);
    }

    @Test
    void tiesTakeTheWorseRank() {
        // Duas empatadas no topo ficam com o rank 2: nenhuma leva o 10+.
        Map<String, ProvinceIndex> index = Indices.rank(Map.of("a", 5, "b", 5, "c", 1), 10);
        assertThat(index.get("a")).isEqualTo(index.get("b"));
        assertThat(index.get("a").top()).isFalse();
    }

    @Test
    void minimumBandSizeSmoothsSmallWorlds() {
        // 24 províncias: faixas de 2,4 no original; com mínimo de 3, o 5º ainda tem 10.
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 1; i <= 24; i++) {
            counts.put("p" + i, 100 - i);
        }
        assertThat(Indices.rank(counts, 10).get("p5").value()).isEqualTo(9);
        assertThat(Indices.rank(counts, 10, 3).get("p4").value()).isEqualTo(10);
        assertThat(Indices.rank(counts, 10, 3).get("p5").value()).isEqualTo(9);
        assertThat(Indices.rank(counts, 10, 3).get("p24").value()).isEqualTo(3);
    }
}
