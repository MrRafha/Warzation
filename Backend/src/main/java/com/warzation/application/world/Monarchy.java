package com.warzation.application.world;

import com.warzation.application.rules.GameRules;
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.politics.NobleTitle;
import com.warzation.domain.politics.NobleTitleRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Monarquia constitucional (Docs/01, seção 8.1): sucessão, regente e a
 * limpeza de herdeiros e títulos de quem deixou o país. Roda na resolução do
 * calendário político, com o país bloqueado.
 */
@Component
public class Monarchy {

    private final WorldPlayerRepository players;
    private final NobleTitleRepository titles;
    private final BillResolver billResolver;
    private final PrimeMinisters primeMinisters;
    private final WorldEventLog eventLog;
    private final Happiness happiness;
    private final GameRules rules;

    public Monarchy(WorldPlayerRepository players, NobleTitleRepository titles, BillResolver billResolver,
            PrimeMinisters primeMinisters, WorldEventLog eventLog, GameRules rules, Happiness happiness) {
        this.happiness = happiness;
        this.players = players;
        this.titles = titles;
        this.billResolver = billResolver;
        this.primeMinisters = primeMinisters;
        this.eventLog = eventLog;
        this.rules = rules;
    }

    /**
     * Herdeiro ou titular que não é mais cidadão ativo perde o posto. O
     * monarca que saiu do mundo, trocou de cidadania ou ficou
     * {@code monarchInactiveDays} sem entrar no jogo passa o trono ao 1º
     * herdeiro (o 2º sobe); sem herdeiro, a monarquia acaba e o país volta a
     * ser república.
     */
    public void settle(String worldId, WorldCountry country, OffsetDateTime now) {
        if (country.getGovernmentForm() != GovernmentForm.MONARQUIA_CONSTITUCIONAL) {
            return;
        }
        List<String> heirs = Stream.of(country.getHeir1AccountId(), country.getHeir2AccountId())
                .filter(id -> id != null && citizen(worldId, country, id).isPresent())
                .toList();
        country.setHeirs(heirs.isEmpty() ? null : heirs.get(0), heirs.size() > 1 ? heirs.get(1) : null);
        for (NobleTitle title : titles.findByWorldIdAndCountryIdOrderByGrantedAt(worldId, country.getId())) {
            if (citizen(worldId, country, title.getAccountId()).isEmpty()) {
                titles.delete(title);
            }
        }

        String monarch = country.getHeadAccountId();
        OffsetDateTime inactiveSince = now.minus(rules.gameMinutes(rules.politics().monarchInactiveDays() * 24L * 60));
        boolean present = monarch != null && citizen(worldId, country, monarch)
                .filter(p -> p.getLastSeenAt() == null || p.getLastSeenAt().isAfter(inactiveSince))
                .isPresent();
        if (present) {
            return;
        }
        if (country.getHeir1AccountId() != null) {
            String next = country.getHeir1AccountId();
            country.setHeirs(country.getHeir2AccountId(), null);
            billResolver.crown(worldId, country, next, now, false);
            if (country.getPrimeMinisterAccountId() == null) {
                billResolver.changePrimeMinister(worldId, country,
                        primeMinisters.choose(worldId, country).orElse(null), now);
            }
            return;
        }
        billResolver.endMonarchy(worldId, country, GovernmentForm.REPUBLICA, now);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", country.getId());
        data.put("monarch", monarch);
        eventLog.record(worldId, WorldEvent.MONARCHY_ENDED, null, null, now, data);
    }

    /** O 1º herdeiro rege quando o monarca passa {@code monarchRegentHours} sem votar. */
    public Optional<String> regent(WorldCountry country, OffsetDateTime now) {
        if (country.getGovernmentForm() != GovernmentForm.MONARQUIA_CONSTITUCIONAL
                || country.getHeir1AccountId() == null || country.getMonarchActiveAt() == null) {
            return Optional.empty();
        }
        OffsetDateTime since = country.getMonarchActiveAt()
                .plus(rules.gameMinutes(rules.politics().monarchRegentHours() * 60L));
        return now.isBefore(since) ? Optional.empty() : Optional.of(country.getHeir1AccountId());
    }

    /** Prestígio da noite: ganha se o monarca votou (ou foi coroado) nas últimas 24 horas, perde se não. */
    public void nightlyPrestige(String worldId, WorldCountry country, OffsetDateTime at) {
        if (country.getGovernmentForm() != GovernmentForm.MONARQUIA_CONSTITUCIONAL
                || country.getHeadAccountId() == null) {
            return;
        }
        var politics = rules.politics();
        boolean voted = country.getMonarchActiveAt() != null
                && country.getMonarchActiveAt().isAfter(at.minus(rules.gameMinutes(24L * 60)));
        int before = country.getDynastyPrestige();
        int delta = voted ? politics.prestigeVotedPoints() : -politics.prestigeIdlePenalty();
        // O povo também conta: feliz soma, infeliz tira (Docs/01, seção 8.3).
        var military = rules.military();
        int mood = happiness.of(country);
        if (mood >= military.prestigeHappyAt()) {
            delta += military.prestigeHappyPoints();
        } else if (mood < military.prestigeUnhappyBelow()) {
            delta -= military.prestigeUnhappyPenalty();
        }
        country.addPrestige(delta);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("countryId", country.getId());
        data.put("voted", voted);
        data.put("from", before);
        data.put("to", country.getDynastyPrestige());
        eventLog.record(worldId, WorldEvent.DYNASTY_PRESTIGE, null, null, at, data);
    }

    /** Parte do monarca no salário do Estado: de mínimo a máximo, pelo prestígio. */
    public int monarchSalaryPercent(WorldCountry country) {
        var politics = rules.politics();
        int min = politics.stateSalaryMonarchMinPercent();
        int max = politics.stateSalaryMonarchMaxPercent();
        return min + (max - min) * country.getDynastyPrestige() / 100;
    }

    private Optional<WorldPlayer> citizen(String worldId, WorldCountry country, String accountId) {
        return players.findById(new WorldPlayerKey(worldId, accountId))
                .filter(p -> p.isActive() && country.getId().equals(p.getCitizenshipCountryId()));
    }
}
