package com.warzation.application.world;

import com.warzation.domain.politics.Visa;
import com.warzation.domain.politics.VisaRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Fronteiras na viagem (Docs/01, seção 8.8): entrar num país de fronteiras
 * fechadas exige ser cidadão dele ou ter visto aprovado. Dentro do país em que
 * já está, o jogador circula livre.
 */
@Component
public class Borders {

    private final WorldProvinceRepository provinces;
    private final WorldCountryRepository countries;
    private final VisaRepository visas;

    public Borders(WorldProvinceRepository provinces, WorldCountryRepository countries, VisaRepository visas) {
        this.provinces = provinces;
        this.countries = countries;
        this.visas = visas;
    }

    /** Países fechados da rota em que o jogador precisa de visto e não tem, na ordem da rota. */
    public List<WorldCountry> visasNeeded(String worldId, WorldPlayer me, List<String> route) {
        Map<String, String> owner = provinces.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldProvince::getId, WorldProvince::getCountryId));
        Map<String, WorldCountry> byId = countries.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldCountry::getId, Function.identity()));
        Set<String> allowed = visas.findByWorldIdAndAccountIdAndStatusOrderByDecidedAt(worldId, me.getAccountId(),
                Visa.Status.APROVADO).stream().map(Visa::getCountryId).collect(Collectors.toSet());
        allowed.add(me.getCitizenshipCountryId());
        if (!route.isEmpty()) {
            allowed.add(owner.get(route.get(0)));
        }
        Set<String> needed = new LinkedHashSet<>();
        for (String provinceId : route) {
            WorldCountry country = byId.get(owner.get(provinceId));
            if (country != null && country.isBordersClosed() && !allowed.contains(country.getId())) {
                needed.add(country.getId());
            }
        }
        return needed.stream().map(byId::get).toList();
    }
}
