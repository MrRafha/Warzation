package com.warzation.application.world;

import com.warzation.application.map.LoadedScenario;
import com.warzation.application.map.ScenarioCatalog;
import com.warzation.application.map.ScenarioFile;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.politics.Bill;
import com.warzation.domain.politics.BillKind;
import com.warzation.domain.politics.BillRepository;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import com.warzation.domain.world.WorldRepository;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Transferência de província por lei (Docs/01, seção 8.7): a lei passa no
 * país que entrega, abre a aprovação no que recebe e, aprovada, a província
 * muda de dono com prédios, tesouro e fábricas; o governador sai. Partidos
 * com sede ali passam junto porque o país do partido vem da sede.
 */
@Component
public class ProvinceTransfers {

    private final WorldProvinceRepository provinces;
    private final WorldCountryRepository countries;
    private final WorldRepository worlds;
    private final ScenarioCatalog scenarios;
    private final ProvinceGovernorRepository governors;
    private final BillRepository bills;
    private final WorldEventLog eventLog;
    private final GameRules rules;
    private final java.time.Clock clock;

    public ProvinceTransfers(WorldProvinceRepository provinces, WorldCountryRepository countries,
            WorldRepository worlds, ScenarioCatalog scenarios, ProvinceGovernorRepository governors,
            BillRepository bills, WorldEventLog eventLog, GameRules rules, java.time.Clock clock) {
        this.clock = clock;
        this.provinces = provinces;
        this.countries = countries;
        this.worlds = worlds;
        this.scenarios = scenarios;
        this.governors = governors;
        this.bills = bills;
        this.eventLog = eventLog;
        this.rules = rules;
    }

    /** Lugar com nome, para as opções da tela. */
    public record Place(String id, String name) {
    }

    /** O que o país pode entregar e a quem. */
    public record Options(List<Place> provinces, List<Place> countries) {
    }

    /**
     * Por que a província não pode sair do país agora; vazio se pode. Vale na
     * proposta, quando a lei passa e quando a aprovação passa.
     */
    public Optional<String> problem(String worldId, WorldCountry giver, String provinceId, String receiverId,
            OffsetDateTime at, String ignoreBillId) {
        if (receiverId == null || receiverId.equals(giver.getId())
                || countries.findById(new WorldKey(worldId, receiverId)).isEmpty()) {
            return Optional.of("escolha outro país para receber a província");
        }
        WorldProvince province = provinces.findById(new WorldKey(worldId, provinceId)).orElse(null);
        if (province == null || !giver.getId().equals(province.getCountryId())) {
            return Optional.of("a província não é do país");
        }
        if (provinceId.equals(capitalOf(worldId, giver.getId()))) {
            return Optional.of("a capital não se transfere");
        }
        long owned = provinces.findByWorldId(worldId).stream()
                .filter(p -> giver.getId().equals(p.getCountryId())).count();
        if (owned < 2) {
            return Optional.of("o país precisa ficar com pelo menos uma província");
        }
        OffsetDateTime changed = giver.getFormChangedAt();
        if (changed != null && at.isBefore(changed.plus(rules.gameMinutes(
                rules.politics().provinceTransferLockHours() * 60L)))) {
            return Optional.of("a forma de governo mudou há menos de "
                    + rules.politics().provinceTransferLockHours() + " h");
        }
        boolean inProgress = bills.findByWorldIdAndStatus(worldId, Bill.Status.ABERTO).stream()
                .filter(b -> !b.getId().equals(ignoreBillId))
                .filter(b -> b.getKind() == BillKind.TRANSFERENCIA_DE_PROVINCIA
                        || b.getKind() == BillKind.APROVACAO_DE_TRANSFERENCIA)
                .anyMatch(b -> b.getParams() != null && b.getParams().startsWith(provinceId + ":"));
        if (inProgress) {
            return Optional.of("já há uma transferência desta província em andamento");
        }
        return Optional.empty();
    }

    /** A lei passou no país que entrega: abre a aprovação de 1 hora no que recebe. */
    public boolean approvedByGiver(String worldId, WorldCountry giver, Bill bill, OffsetDateTime at) {
        String[] parts = bill.getParams().split(":", 2);
        if (problem(worldId, giver, parts[0], parts[1], at, bill.getId()).isPresent()) {
            return false;
        }
        String provinceName = provinceName(worldId, parts[0]);
        // A janela começa quando a aprovação abre de fato (o país que entrega pode fechar a lei com atraso).
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime opens = now.isAfter(at) ? now : at;
        OffsetDateTime ends = opens.plus(rules.gameMinutes(rules.politics().provinceTransferApprovalHours() * 60L));
        bills.save(new Bill(UUID.randomUUID().toString(), worldId, parts[1], BillKind.APROVACAO_DE_TRANSFERENCIA,
                "Receber " + provinceName,
                giver.getName() + " aprovou entregar " + provinceName + " a este país. Falta a aprovação daqui.",
                parts[0] + ":" + giver.getId(), bill.getProposerAccountId(), opens, ends));
        return true;
    }

    /** A aprovação passou no país que recebe: a província muda de dono. */
    public boolean approvedByReceiver(String worldId, WorldCountry receiver, Bill bill, OffsetDateTime at) {
        String[] parts = bill.getParams().split(":", 2);
        WorldCountry giver = countries.findById(new WorldKey(worldId, parts[1])).orElse(null);
        if (giver == null
                || problem(worldId, giver, parts[0], receiver.getId(), at, bill.getId()).isPresent()) {
            return false;
        }
        WorldProvince province = provinces.findById(new WorldKey(worldId, parts[0])).orElseThrow();
        province.transferTo(receiver.getId());
        governors.findById(new ProvinceGovernor.Key(worldId, parts[0])).ifPresent(governor -> {
            governors.delete(governor);
            governors.flush();
        });
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("provinceId", parts[0]);
        data.put("from", giver.getId());
        data.put("to", receiver.getId());
        eventLog.record(worldId, WorldEvent.PROVINCE_TRANSFERRED, null, null, at, data);
        return true;
    }

    /** Províncias que o país pode entregar (sem a capital) e os outros países. */
    public Options options(String worldId, WorldCountry country) {
        String capital = capitalOf(worldId, country.getId());
        LoadedScenario scenario = scenario(worldId);
        List<WorldProvince> owned = provinces.findByWorldId(worldId).stream()
                .filter(p -> country.getId().equals(p.getCountryId())).toList();
        List<Place> mine = owned.size() < 2 ? List.of()
                : owned.stream().filter(p -> !p.getId().equals(capital))
                        .map(p -> new Place(p.getId(), scenario.province(p.getId())
                                .map(ScenarioFile.Province::name).orElse(p.getId())))
                        .sorted(Comparator.comparing(Place::name)).toList();
        List<Place> others = countries.findByWorldId(worldId).stream()
                .filter(c -> !c.getId().equals(country.getId()))
                .map(c -> new Place(c.getId(), c.getName()))
                .sorted(Comparator.comparing(Place::name)).toList();
        return new Options(mine, others);
    }

    /** "Província para País" (ou "de País", na aprovação), para a lista de leis. */
    public String subject(String worldId, Bill bill) {
        String[] parts = bill.getParams() == null ? new String[0] : bill.getParams().split(":", 2);
        if (parts.length < 2) {
            return null;
        }
        String country = countries.findById(new WorldKey(worldId, parts[1])).map(WorldCountry::getName)
                .orElse(parts[1]);
        return provinceName(worldId, parts[0]) + (bill.getKind() == BillKind.TRANSFERENCIA_DE_PROVINCIA
                ? " para " : " de ") + country;
    }

    private String provinceName(String worldId, String provinceId) {
        return scenario(worldId).province(provinceId).map(ScenarioFile.Province::name).orElse(provinceId);
    }

    private String capitalOf(String worldId, String countryId) {
        return scenario(worldId).capitalOf(countryId);
    }

    private LoadedScenario scenario(String worldId) {
        return scenarios.get(worlds.findById(worldId).orElseThrow().getScenarioId());
    }
}
