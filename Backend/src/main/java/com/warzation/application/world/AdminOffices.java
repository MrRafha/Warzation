package com.warzation.application.world;

import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.map.LoadedScenario;
import com.warzation.application.map.ScenarioCatalog;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import com.warzation.domain.world.WorldRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * O admin põe um jogador como chefe de Estado de um país ou governador de uma
 * província (pedido de 09/12/2026). Troca na hora quem está no cargo, só aceita
 * cidadão ativo do país e fica no histórico do mundo. As eleições seguem no
 * calendário normal.
 */
@Service
public class AdminOffices {

    /** Província do país do jogador, com o governador de agora (nulo se vaga). */
    public record ProvinceRow(String id, String name, String governorId, String governorName) {
    }

    /** O que o painel mostra para nomear: o país do jogador e quem manda nele. */
    public record OfficeOptions(String countryId, String headId, String headName, List<ProvinceRow> provinces) {
    }

    private final WorldRepository worlds;
    private final WorldPlayerRepository players;
    private final WorldProvinceRepository provinces;
    private final ProvinceGovernorRepository governors;
    private final CabinetMemberRepository cabinet;
    private final AccountRepository accounts;
    private final ElectionService elections;
    private final WorldCountryRepository countries;
    private final ScenarioCatalog scenarios;
    private final WorldEventLog eventLog;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public AdminOffices(WorldRepository worlds, WorldPlayerRepository players, WorldProvinceRepository provinces,
            ProvinceGovernorRepository governors, CabinetMemberRepository cabinet, AccountRepository accounts,
            ElectionService elections, WorldCountryRepository countries, ScenarioCatalog scenarios, WorldEventLog eventLog,
            ApplicationEventPublisher events, Clock clock) {
        this.worlds = worlds;
        this.players = players;
        this.provinces = provinces;
        this.governors = governors;
        this.cabinet = cabinet;
        this.accounts = accounts;
        this.elections = elections;
        this.countries = countries;
        this.scenarios = scenarios;
        this.eventLog = eventLog;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public OfficeOptions options(String worldId, String accountId) {
        World world = world(worldId);
        String countryId = citizen(worldId, accountId).getCitizenshipCountryId();
        return options(world, countryId);
    }

    /** Põe o jogador como chefe de Estado do país de que é cidadão. */
    @Transactional
    public OfficeOptions setHead(String worldId, String accountId) {
        World world = world(worldId);
        WorldPlayer player = citizen(worldId, accountId);
        String countryId = player.getCitizenshipCountryId();
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldCountry country = elections.lockCountry(world, countryId, now);
        String previous = country.getHeadAccountId();
        // Um cargo de gabinete por vez, como na passagem de cargo da república.
        cabinet.findByWorldIdAndAccountId(worldId, accountId).ifPresent(cabinet::delete);
        country.setHead(accountId);
        eventLog.record(worldId, WorldEvent.ADMIN_OFFICE, accountId, null, now, Map.of(
                "office", "CHEFE_DE_ESTADO", "countryId", countryId, "previous", previous == null ? "" : previous));
        events.publishEvent(new WorldChanged(worldId));
        return options(world, countryId);
    }

    /** Põe o jogador como governador de uma província do país de que é cidadão. */
    @Transactional
    public OfficeOptions setGovernor(String worldId, String accountId, String provinceId) {
        World world = world(worldId);
        WorldPlayer player = citizen(worldId, accountId);
        String countryId = player.getCitizenshipCountryId();
        WorldProvince province = provinces.findById(new WorldKey(worldId, provinceId))
                .orElseThrow(() -> new ResourceNotFoundException("Província não encontrada: " + provinceId));
        if (!countryId.equals(province.getCountryId())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_CITIZEN,
                    "A província é de outro país: o governador precisa ser cidadão de " + province.getCountryId());
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        elections.lockCountry(world, countryId, now);
        governors.findById(new ProvinceGovernor.Key(worldId, provinceId)).ifPresentOrElse(
                current -> current.replace(accountId, now),
                () -> governors.save(new ProvinceGovernor(worldId, provinceId, accountId, now)));
        eventLog.record(worldId, WorldEvent.ADMIN_OFFICE, accountId, null, now, Map.of(
                "office", "GOVERNADOR", "countryId", countryId, "provinceId", provinceId));
        events.publishEvent(new WorldChanged(worldId));
        governors.flush();
        return options(world, countryId);
    }

    private OfficeOptions options(World world, String countryId) {
        String worldId = world.getId();
        LoadedScenario scenario = scenarios.get(world.getScenarioId());
        WorldCountry country = countries.findById(new WorldKey(worldId, countryId))
                .orElseThrow(() -> new ResourceNotFoundException("País não encontrado: " + countryId));
        String head = country.getHeadAccountId();
        List<ProvinceRow> rows = provinces.findByWorldId(worldId).stream()
                .filter(p -> countryId.equals(p.getCountryId()))
                .map(p -> {
                    String governor = governors.findById(new ProvinceGovernor.Key(worldId, p.getId()))
                            .map(ProvinceGovernor::getAccountId).orElse(null);
                    return new ProvinceRow(p.getId(), PlayerService.place(scenario, p.getId()).name(), governor,
                            governor == null ? null : nameOf(governor));
                })
                .sorted(Comparator.comparing(ProvinceRow::name))
                .toList();
        return new OfficeOptions(countryId, head, head == null ? null : nameOf(head), rows);
    }

    private World world(String worldId) {
        return worlds.findById(worldId)
                .orElseThrow(() -> new ResourceNotFoundException("Mundo não encontrado: " + worldId));
    }

    private WorldPlayer citizen(String worldId, String accountId) {
        WorldPlayer player = players.findById(new WorldPlayerKey(worldId, accountId))
                .orElseThrow(() -> new ResourceNotFoundException("Jogador não encontrado neste mundo: " + accountId));
        if (!player.isActive() || player.getCitizenshipCountryId() == null) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_CITIZEN,
                    "O jogador precisa estar no mundo e ter cidadania");
        }
        return player;
    }

    private String nameOf(String accountId) {
        return accounts.findById(accountId).map(a -> a.getName()).orElse(accountId);
    }
}
