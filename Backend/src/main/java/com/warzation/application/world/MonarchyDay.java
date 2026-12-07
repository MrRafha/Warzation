package com.warzation.application.world;

import com.warzation.application.clock.DayStep;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import java.time.OffsetDateTime;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Prestígio dinástico na virada do dia (Docs/01, seção 8.1), antes do
 * salário do Estado, que depende dele na monarquia.
 */
@Component
@Order(15)
public class MonarchyDay implements DayStep {

    private final WorldCountryRepository countries;
    private final ElectionService electionService;
    private final Monarchy monarchy;

    public MonarchyDay(WorldCountryRepository countries, ElectionService electionService, Monarchy monarchy) {
        this.countries = countries;
        this.electionService = electionService;
        this.monarchy = monarchy;
    }

    @Override
    public void apply(World world, long day, OffsetDateTime at) {
        countries.findByWorldId(world.getId()).stream()
                .map(WorldCountry::getId)
                .sorted()
                .forEach(countryId -> monarchy.nightlyPrestige(world.getId(),
                        electionService.lockCountry(world, countryId, at), at));
    }
}
