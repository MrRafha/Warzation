package com.warzation.application.world;

import com.warzation.application.clock.DayStep;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.press.Article;
import com.warzation.domain.press.ArticleRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Prêmio diário da imprensa (Docs/01, seção 10): na virada, em cada idioma do prêmio, o
 * artigo do dia com a maior pontuação (acima de zero, com 100 caracteres ou
 * mais) ganha 250 diamantes; o primeiro de todos ganha 500 no lugar. No
 * empate, vence o publicado primeiro.
 */
@Component
@Order(30)
public class PressDay implements DayStep {

    private final ArticleRepository articles;
    private final WorldPlayerRepository players;
    private final WorldEventLog eventLog;
    private final GameRules rules;

    public PressDay(ArticleRepository articles, WorldPlayerRepository players, WorldEventLog eventLog,
            GameRules rules) {
        this.articles = articles;
        this.players = players;
        this.eventLog = eventLog;
        this.rules = rules;
    }

    @Override
    public void apply(World world, long day, OffsetDateTime at) {
        GameRulesFile.Press press = rules.press();
        Comparator<Article> best = Comparator.comparingLong(Article::getScore).reversed()
                .thenComparing(Article::getCreatedAt).thenComparing(Article::getId);
        Map<String, List<Article>> byLanguage = articles
                .findByWorldIdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanAndPrizeIsNull(world.getId(),
                        at.minus(rules.dayDuration()), at)
                .stream()
                .filter(a -> a.getPartyId() == null)
                .filter(a -> press.prizeLanguages().contains(a.getLanguage()))
                .filter(a -> a.getScore() > 0 && a.getBody().length() >= press.prizeMinChars())
                .collect(Collectors.groupingBy(Article::getLanguage));
        List<Article> winners = new ArrayList<>();
        byLanguage.values().forEach(list -> list.stream().min(best).ifPresent(winners::add));
        Article top = winners.stream().min(best).orElse(null);
        for (Article article : winners) {
            int diamonds = article == top ? press.prizeTopDiamonds() : press.prizeDiamonds();
            article.award(diamonds);
            players.findByIdForUpdate(world.getId(), article.getAuthorAccountId())
                    .ifPresent(author -> author.addDiamonds(diamonds));
            eventLog.record(world.getId(), WorldEvent.ARTICLE_PRIZE, article.getAuthorAccountId(), null, at,
                    Map.of("articleId", article.getId(), "language", article.getLanguage(), "diamonds", diamonds));
        }
    }
}
