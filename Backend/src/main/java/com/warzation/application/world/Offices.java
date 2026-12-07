package com.warzation.application.world;

import com.warzation.domain.politics.CabinetMember;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.CabinetRole;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldKey;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Quem ocupa cada cargo e o que o cargo permite (Docs/01, seções 8.6 e
 * 8.10). Só lê: quem precisa de consistência bloqueia o país antes.
 */
@Component
public class Offices {

    private final WorldCountryRepository countries;
    private final CabinetMemberRepository cabinet;
    private final ProvinceGovernorRepository governors;

    public Offices(WorldCountryRepository countries, CabinetMemberRepository cabinet,
            ProvinceGovernorRepository governors) {
        this.countries = countries;
        this.cabinet = cabinet;
        this.governors = governors;
    }

    /**
     * Exerce os poderes do chefe de Estado: o chefe de Estado na república e
     * na ditadura, o primeiro-ministro no parlamentarismo e na monarquia.
     */
    public boolean isHead(String worldId, String countryId, String accountId) {
        return countries.findById(new WorldKey(worldId, countryId))
                .map(WorldCountry::getRulerAccountId)
                .filter(accountId::equals)
                .isPresent();
    }

    /** Ministério do jogador neste país, se tiver. */
    /** Ministério do jogador em qualquer país. */
    public record Ministry(String countryId, CabinetRole role) {
    }

    public Optional<Ministry> ministryOf(String worldId, String accountId) {
        return cabinet.findByWorldIdAndAccountId(worldId, accountId)
                .map(member -> new Ministry(member.getCountryId(), member.getRole()));
    }

    public Optional<CabinetRole> ministry(String worldId, String countryId, String accountId) {
        return cabinet.findByWorldIdAndAccountId(worldId, accountId)
                .filter(member -> member.getCountryId().equals(countryId))
                .map(CabinetMember::getRole);
    }

    /** Chefe de Estado ou ministro do país: o gabinete propõe sem limite diário e vota leis. */
    public boolean inCabinet(String worldId, String countryId, String accountId) {
        return isHead(worldId, countryId, accountId) || ministry(worldId, countryId, accountId).isPresent();
    }

    /** Chefe de Estado ou o ministro do cargo dado. */
    public boolean headOr(String worldId, String countryId, String accountId, CabinetRole role) {
        return isHead(worldId, countryId, accountId)
                || ministry(worldId, countryId, accountId).filter(r -> r == role).isPresent();
    }

    public Optional<String> governor(String worldId, String provinceId) {
        return governors.findById(new ProvinceGovernor.Key(worldId, provinceId)).map(ProvinceGovernor::getAccountId);
    }

    /** Constrói na província: o governador dela, o chefe de Estado ou o Ministro de Urbanismo do país dono. */
    public boolean canBuild(String worldId, String provinceId, String ownerCountryId, String accountId) {
        return governor(worldId, provinceId).filter(accountId::equals).isPresent()
                || headOr(worldId, ownerCountryId, accountId, CabinetRole.URBANISMO);
    }
}
