package com.warzation.application.world;

import com.warzation.application.clock.DayStep;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.politics.CabinetMember;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.province.BuildingType;
import com.warzation.domain.province.ProvinceIndex;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Salário do Estado em diamantes, toda noite (Docs/01, seção 8.9). Cada
 * província vale uma base mais um valor por ponto dos quatro índices; o país
 * vale a soma das suas. Governador: 40% da própria província. Chefe de Estado
 * (república): 35% do país. Gabinete: 25% do país, dividido entre os cargos
 * ocupados. Cargo vago não recebe. As outras formas de governo entram na
 * parte 6 da A2.
 *
 * <p>Roda depois dos partidos e na mesma ordem de bloqueio: jogadores (já
 * bloqueados pela etapa anterior), depois os países, aplicando o calendário
 * político até o momento da virada.
 */
@Component
@Order(20)
public class StateSalaryDay implements DayStep {

    private final WorldCountryRepository countries;
    private final WorldProvinceRepository provinces;
    private final WorldPlayerRepository players;
    private final CabinetMemberRepository cabinet;
    private final ProvinceGovernorRepository governors;
    private final ElectionService electionService;
    private final IndexService indexService;
    private final WorldEventLog eventLog;
    private final GameRules rules;
    private final Monarchy monarchy;

    public StateSalaryDay(WorldCountryRepository countries, WorldProvinceRepository provinces,
            WorldPlayerRepository players, CabinetMemberRepository cabinet, ProvinceGovernorRepository governors,
            ElectionService electionService, IndexService indexService, WorldEventLog eventLog, GameRules rules,
            Monarchy monarchy) {
        this.monarchy = monarchy;
        this.countries = countries;
        this.provinces = provinces;
        this.players = players;
        this.cabinet = cabinet;
        this.governors = governors;
        this.electionService = electionService;
        this.indexService = indexService;
        this.eventLog = eventLog;
        this.rules = rules;
    }

    @Override
    public void apply(World world, long day, OffsetDateTime at) {
        String worldId = world.getId();
        List<String> countryIds = countries.findByWorldId(worldId).stream()
                .map(WorldCountry::getId)
                .sorted()
                .toList();
        if (countryIds.isEmpty()) {
            return;
        }
        Map<String, WorldPlayer> everyone = players.findAllForUpdate(worldId).stream()
                .collect(Collectors.toMap(WorldPlayer::getAccountId, Function.identity()));
        Map<String, Map<BuildingType, ProvinceIndex>> indices = indexService.all(worldId);
        Map<String, String> governorOf = governors.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(ProvinceGovernor::getProvinceId, ProvinceGovernor::getAccountId));
        List<WorldProvince> all = provinces.findByWorldId(worldId).stream()
                .sorted(Comparator.comparing(WorldProvince::getId))
                .toList();
        GameRulesFile.Politics politics = rules.politics();

        for (String countryId : countryIds) {
            WorldCountry country = electionService.lockCountry(world, countryId, at);
            boolean parliamentary = country.getGovernmentForm().parliamentary();
            boolean kingdom = country.getGovernmentForm() == GovernmentForm.MONARQUIA_CONSTITUCIONAL;
            // Na ditadura, e por alguns dias depois dela, todos os salários do Estado caem pela metade.
            boolean reduced = country.getGovernmentForm() == GovernmentForm.DITADURA
                    || (country.getDictatorshipEndedAt() != null && at.isBefore(country.getDictatorshipEndedAt()
                            .plus(rules.gameMinutes(politics.dictatorshipSalaryAfterDays() * 24L * 60))));
            int scale = reduced ? politics.dictatorshipSalaryPercent() : 100;
            long countryValue = 0;
            int governorsPaid = 0;
            for (WorldProvince province : all) {
                if (!countryId.equals(province.getCountryId())) {
                    continue;
                }
                long value = provinceValue(indices.get(province.getId())) * scale / 100;
                countryValue += value;
                if (pay(everyone, governorOf.get(province.getId()),
                        percent(value, politics.stateSalaryGovernorPercent()))) {
                    governorsPaid++;
                }
            }
            // No parlamentarismo, os 35% do chefe de Estado viram 25% do primeiro-ministro e 10% do presidente.
            // Na monarquia, o monarca leva de 10% a 20% pelo prestígio e o resto vai ao primeiro-ministro.
            int headPercent = kingdom ? monarchy.monarchSalaryPercent(country)
                    : parliamentary ? politics.stateSalaryPresidentPercent() : politics.stateSalaryHeadPercent();
            int primeMinisterPercent = kingdom ? politics.stateSalaryHeadPercent() - headPercent
                    : parliamentary ? politics.stateSalaryPrimeMinisterPercent() : 0;
            long head = percent(countryValue, headPercent);
            boolean headPaid = pay(everyone, country.getHeadAccountId(), head);
            long primeMinister = percent(countryValue, primeMinisterPercent);
            boolean primeMinisterPaid = pay(everyone, country.getPrimeMinisterAccountId(), primeMinister);
            List<CabinetMember> ministers = cabinet.findByWorldIdAndCountryId(worldId, countryId);
            long perMinister = ministers.isEmpty() ? 0
                    : percent(countryValue, politics.stateSalaryCabinetPercent()) / ministers.size();
            int ministersPaid = 0;
            for (CabinetMember minister : ministers) {
                if (pay(everyone, minister.getAccountId(), perMinister)) {
                    ministersPaid++;
                }
            }
            if (!headPaid && !primeMinisterPaid && ministersPaid == 0 && governorsPaid == 0) {
                // Sem ninguém no cargo, nada a registrar.
                continue;
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("countryId", countryId);
            data.put("day", day);
            data.put("countryValue", countryValue);
            data.put("head", headPaid ? head : 0);
            if (parliamentary) {
                data.put("primeMinister", primeMinisterPaid ? primeMinister : 0);
            }
            data.put("perMinister", perMinister);
            data.put("ministers", ministersPaid);
            data.put("governors", governorsPaid);
            eventLog.record(worldId, WorldEvent.STATE_SALARY, null, null, at, data);
        }
    }

    /** Base mais o valor por ponto da soma dos quatro índices (o 10+ conta como 10). */
    public long provinceValue(Map<BuildingType, ProvinceIndex> indices) {
        GameRulesFile.Politics politics = rules.politics();
        int points = 0;
        if (indices != null) {
            for (ProvinceIndex index : indices.values()) {
                points += index.value();
            }
        }
        return politics.stateSalaryProvinceBase() + (long) politics.stateSalaryPerIndexPoint() * points;
    }

    private static long percent(long value, int percent) {
        return value * percent / 100;
    }

    /** Paga só a quem está no mundo; devolve se pagou. */
    private static boolean pay(Map<String, WorldPlayer> everyone, String accountId, long diamonds) {
        if (accountId == null || diamonds <= 0) {
            return false;
        }
        WorldPlayer player = everyone.get(accountId);
        if (player == null || !player.isActive()) {
            return false;
        }
        player.addDiamonds(Math.toIntExact(diamonds));
        return true;
    }
}
