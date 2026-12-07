package com.warzation.application.world;

import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.province.BuildingType;
import com.warzation.domain.province.Indices;
import com.warzation.domain.province.ProvinceIndex;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Índices das províncias e seus efeitos (Docs/01, seção 7.1). O índice é um
 * ranking do mundo pela quantidade de prédios do tipo, calculado na leitura:
 * um prédio novo muda os índices na hora, sem tarefa agendada.
 */
@Service
public class IndexService {

    private final WorldProvinceRepository provinces;
    private final GameRules rules;

    public IndexService(WorldProvinceRepository provinces, GameRules rules) {
        this.provinces = provinces;
        this.rules = rules;
    }

    /** Índices de todas as províncias do mundo, por tipo de prédio. */
    public Map<String, Map<BuildingType, ProvinceIndex>> all(String worldId) {
        List<WorldProvince> all = provinces.findByWorldId(worldId);
        Map<String, Map<BuildingType, ProvinceIndex>> result = new HashMap<>();
        for (WorldProvince province : all) {
            result.put(province.getId(), new EnumMap<>(BuildingType.class));
        }
        for (BuildingType type : BuildingType.values()) {
            Map<String, Integer> counts = new HashMap<>();
            all.forEach(province -> counts.put(province.getId(), province.buildings(type)));
            Indices.rank(counts, rules.buildings().indexBandPercent(), rules.buildings().indexMinBandSize())
                    .forEach((provinceId, index) -> result.get(provinceId).put(type, index));
        }
        return result;
    }

    /** Índice de uma província; zero se ela não existe no mundo. */
    public ProvinceIndex of(String worldId, String provinceId, BuildingType type) {
        if (provinceId == null) {
            return ProvinceIndex.ZERO;
        }
        Map<BuildingType, ProvinceIndex> indices = all(worldId).get(provinceId);
        return indices == null ? ProvinceIndex.ZERO : indices.getOrDefault(type, ProvinceIndex.ZERO);
    }

    /** HP regenerado por intervalo com este índice de Saúde. */
    public int healthRegen(ProvinceIndex health) {
        GameRulesFile.Buildings b = rules.buildings();
        return health.top() ? b.healthRegenTop() : b.healthRegenByIndex().get(Math.min(10, health.value()));
    }

    /** Redução do tempo de habilidade pela Educação, com o teto do Diplomacia (90%). */
    public long educationReductionBp(ProvinceIndex education) {
        GameRulesFile.Buildings b = rules.buildings();
        long bp = bonusBp(education, b.educationBpPerPoint(), b.educationTopBp());
        return Math.min(bp, b.educationMaxBp());
    }

    /** Bônus do Desenvolvimento sobre a renda das fábricas de diamante. */
    public long developmentDiamondBp(ProvinceIndex development) {
        GameRulesFile.Buildings b = rules.buildings();
        return bonusBp(development, b.developmentDiamondBpPerPoint(), b.developmentDiamondTopBp());
    }

    /** Bônus do Desenvolvimento sobre a produção das fábricas de recurso. */
    public long developmentResourceBp(ProvinceIndex development) {
        GameRulesFile.Buildings b = rules.buildings();
        return bonusBp(development, b.developmentResourceBpPerPoint(), b.developmentResourceTopBp());
    }

    /** Bônus de dano do índice Militar (usado na guerra, Etapa A3). */
    public long militaryBp(ProvinceIndex military) {
        GameRulesFile.Buildings b = rules.buildings();
        return bonusBp(military, b.militaryBpPerPoint(), b.militaryTopBp());
    }

    private static long bonusBp(ProvinceIndex index, int perPoint, int top) {
        return index.top() ? top : (long) index.value() * perPoint;
    }
}
