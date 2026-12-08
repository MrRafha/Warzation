package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.press.Article;
import com.warzation.domain.press.ArticleComment;
import com.warzation.domain.press.ArticleCommentRepository;
import com.warzation.domain.press.ArticleRepository;
import com.warzation.domain.press.ArticleVote;
import com.warzation.domain.press.ArticleVoteRepository;
import com.warzation.domain.press.CommentLike;
import com.warzation.domain.press.CommentLikeRepository;
import com.warzation.domain.skill.Passive;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Imprensa (Docs/01, seção 10, página Basın ve Gazeteler): artigo pessoal a
 * cada 60 minutos (até 30 com Propaganda), voto de gostei ou não gostei com
 * peso pelo nível por 48 horas, que soma ou tira da reputação do autor;
 * comentários com respostas e curtidas; o autor edita o próprio artigo.
 */
@Service
public class PressService {

    public enum Sort { RECENTES, EM_ALTA }

    public record Summary(String id, String authorId, String authorName, String language, String title,
            String preview, long score, int likes, int dislikes, int comments, OffsetDateTime createdAt,
            OffsetDateTime editedAt, Integer prize,
            /** Meu voto: true gostei, false não gostei, nulo se não votei. */
            Boolean myVote,
            /** Jornal em nome do qual saiu; nulos no artigo pessoal. */
            String newspaperId, String newspaperName,
            /** Partido em nome do qual o porta-voz publicou; nulos nos outros. */
            String partyId, String partyName) {
    }

    public record Comment(String id, String authorId, String authorName, String parentId, String body, int likes,
            OffsetDateTime createdAt, boolean liked) {
    }

    public record ArticleView(Summary article, String body,
            /** Até quando recebe votos. */
            OffsetDateTime votesUntil, boolean mine,
            /** Por que eu não posso votar; nulo se posso. */
            String voteProblem, int myWeight, List<Comment> comments) {
    }

    public record FeedView(List<Summary> articles, List<String> languages, List<String> prizeLanguages,
            String language, Sort sort, int page,
            /** Quando posso publicar de novo; nulo se já posso. */
            OffsetDateTime nextArticleAt, int titleMin, int titleMax, int bodyMin, int bodyMax, int commentMax,
            int myWeight, long reputation) {
    }

    public record PressResult(WorldCommandResult.Status status, ArticleView article) {
    }

    private static final int PREVIEW = 280;

    private final ArticleRepository articles;
    private final ArticleVoteRepository votes;
    private final ArticleCommentRepository comments;
    private final CommentLikeRepository likes;
    private final com.warzation.domain.press.NewspaperRepository newspapers;
    private final com.warzation.domain.politics.PartyRepository parties;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final GameRules rules;
    private final Clock clock;

    public PressService(ArticleRepository articles, ArticleVoteRepository votes, ArticleCommentRepository comments,
            CommentLikeRepository likes, WorldPlayerRepository players, AccountRepository accounts,
            WorldCommandRepository commands, WorldEventLog eventLog, PlayerService playerService, GameRules rules,
            Clock clock, com.warzation.domain.press.NewspaperRepository newspapers,
            com.warzation.domain.politics.PartyRepository parties) {
        this.parties = parties;
        this.newspapers = newspapers;
        this.articles = articles;
        this.votes = votes;
        this.comments = comments;
        this.likes = likes;
        this.players = players;
        this.accounts = accounts;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.rules = rules;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ leitura

    @Transactional(readOnly = true)
    public FeedView feed(Player player, String worldId, String language, Sort sort, int page) {
        playerService.require(worldId);
        WorldPlayer me = active(worldId, player.id());
        OffsetDateTime now = OffsetDateTime.now(clock);
        GameRulesFile.Press press = rules.press();
        String lang = language == null || language.isBlank() ? null : language.toUpperCase(Locale.ROOT);
        int index = Math.max(0, page);
        PageRequest request = PageRequest.of(index, press.pageSize());
        List<Article> list = sort == Sort.EM_ALTA
                ? articles.top(worldId, lang, now.minus(voteWindow()), request)
                : articles.recent(worldId, lang, request);
        return new FeedView(summaries(list, me.getAccountId()), press.languages(), press.prizeLanguages(), lang,
                sort, index,
                nextArticleAt(me, now), press.titleMin(), press.titleMax(), press.bodyMin(), press.bodyMax(),
                press.commentMax(), weight(me.getLevel()), me.getReputation());
    }

    @Transactional(readOnly = true)
    public ArticleView article(Player player, String worldId, String articleId) {
        playerService.require(worldId);
        WorldPlayer me = active(worldId, player.id());
        return view(require(worldId, articleId), me, OffsetDateTime.now(clock));
    }

    // ----------------------------------------------------------------- comandos

    @Transactional
    public PressResult publish(Player player, UUID commandId, String worldId, String language, String title,
            String body) {
        GameRulesFile.Press press = rules.press();
        String lang = language == null ? "" : language.trim().toUpperCase(Locale.ROOT);
        String head = clean(title);
        String text = body == null ? "" : body.strip();
        Map<String, String> fields = new LinkedHashMap<>();
        if (!press.languages().contains(lang)) {
            fields.put("language", "escolha um idioma: " + String.join(", ", press.languages()));
        }
        checkText(head, text, fields);
        if (!fields.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", fields);
        }
        Optional<PressResult> replay = replay(player, commandId, WorldCommand.ARTICLE, worldId, lang + ":" + head,
                () -> articles.findFirstByWorldIdAndAuthorAccountIdAndNewspaperIdIsNullAndPartyIdIsNullOrderByCreatedAtDesc(worldId,
                        player.id())
                        .map(Article::getId).orElse(null));
        if (replay.isPresent()) {
            return replay.get();
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = lock(worldId, player.id(), now);
        OffsetDateTime next = nextArticleAt(me, now);
        if (next != null) {
            throw refused("Espere a recarga para escrever outro artigo");
        }
        Article article = articles.save(new Article(UUID.randomUUID().toString(), worldId, player.id(), lang, head,
                text, now));
        eventLog.record(worldId, WorldEvent.ARTICLE_PUBLISHED, player.id(), commandId, now,
                Map.of("articleId", article.getId(), "language", lang));
        save(commandId, player.id(), WorldCommand.ARTICLE, worldId, lang + ":" + head, article.getId(), now);
        return new PressResult(WorldCommandResult.Status.APPLIED, view(article, me, now));
    }

    @Transactional
    public PressResult edit(Player player, UUID commandId, String worldId, String articleId, String title,
            String body) {
        String head = clean(title);
        String text = body == null ? "" : body.strip();
        Map<String, String> fields = new LinkedHashMap<>();
        checkText(head, text, fields);
        if (!fields.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", fields);
        }
        Optional<PressResult> replay = replay(player, commandId, WorldCommand.ARTICLE_EDIT, worldId, articleId,
                () -> articleId);
        if (replay.isPresent()) {
            return replay.get();
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = active(worldId, player.id());
        require(worldId, articleId);
        Article article = articles.findByIdForUpdate(articleId).orElseThrow();
        if (!article.getAuthorAccountId().equals(player.id())) {
            throw refused("Só o autor edita o artigo");
        }
        article.edit(head, text, now);
        save(commandId, player.id(), WorldCommand.ARTICLE_EDIT, worldId, articleId, articleId, now);
        return new PressResult(WorldCommandResult.Status.APPLIED, view(article, me, now));
    }

    /** Gostei ou não gostei, com o peso do nível; a pontuação vai para a reputação do autor. */
    @Transactional
    public PressResult vote(Player player, UUID commandId, String worldId, String articleId, boolean up) {
        String argument = articleId + ":" + up;
        Optional<PressResult> replay = replay(player, commandId, WorldCommand.ARTICLE_VOTE, worldId, argument,
                () -> articleId);
        if (replay.isPresent()) {
            return replay.get();
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = active(worldId, player.id());
        require(worldId, articleId);
        Article article = articles.findByIdForUpdate(articleId).orElseThrow();
        String problem = voteProblem(article, me, now);
        if (problem != null) {
            throw refused(problem);
        }
        int weight = weight(me.getLevel());
        votes.save(new ArticleVote(articleId, player.id(), up, weight, now));
        article.vote(up, weight);
        // Só o artigo pessoal mexe na reputação do autor.
        if (article.isPersonal()) {
            players.findByIdForUpdate(worldId, article.getAuthorAccountId())
                    .ifPresent(author -> author.addReputation(up ? weight : -weight));
        }
        save(commandId, player.id(), WorldCommand.ARTICLE_VOTE, worldId, argument, articleId, now);
        votes.flush();
        return new PressResult(WorldCommandResult.Status.APPLIED, view(article, me, now));
    }

    @Transactional
    public PressResult comment(Player player, UUID commandId, String worldId, String articleId, String parentId,
            String body) {
        String text = body == null ? "" : body.strip();
        int max = rules.press().commentMax();
        if (text.isEmpty() || text.length() > max) {
            throw new InvalidCommandException("Comando inválido", Map.of("body", "de 1 a " + max + " caracteres"));
        }
        Optional<PressResult> replay = replay(player, commandId, WorldCommand.ARTICLE_COMMENT, worldId, articleId,
                () -> articleId);
        if (replay.isPresent()) {
            return replay.get();
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = active(worldId, player.id());
        require(worldId, articleId);
        Article article = articles.findByIdForUpdate(articleId).orElseThrow();
        if (parentId != null && comments.findById(parentId).filter(c -> c.getArticleId().equals(articleId))
                .isEmpty()) {
            throw refused("Comentário respondido não encontrado neste artigo");
        }
        comments.save(new ArticleComment(UUID.randomUUID().toString(), articleId, player.id(), parentId, text, now));
        article.commented();
        save(commandId, player.id(), WorldCommand.ARTICLE_COMMENT, worldId, articleId, articleId, now);
        comments.flush();
        return new PressResult(WorldCommandResult.Status.APPLIED, view(article, me, now));
    }

    /** Curte um comentário; a curtida não se desfaz. */
    @Transactional
    public PressResult like(Player player, UUID commandId, String worldId, String commentId) {
        Optional<PressResult> replay = replay(player, commandId, WorldCommand.COMMENT_LIKE, worldId, commentId,
                () -> comments.findById(commentId).map(ArticleComment::getArticleId).orElse(null));
        if (replay.isPresent()) {
            return replay.get();
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = active(worldId, player.id());
        ArticleComment peek = comments.findById(commentId).orElseThrow(() -> refused("Comentário não encontrado"));
        Article article = require(worldId, peek.getArticleId());
        ArticleComment comment = comments.findByIdForUpdate(commentId).orElseThrow();
        if (comment.getAuthorAccountId().equals(player.id())) {
            throw refused("Não dá para curtir o próprio comentário");
        }
        if (likes.existsById(new CommentLike.Key(commentId, player.id()))) {
            throw refused("Você já curtiu este comentário");
        }
        likes.save(new CommentLike(commentId, player.id()));
        comment.liked();
        save(commandId, player.id(), WorldCommand.COMMENT_LIKE, worldId, commentId, article.getId(), now);
        likes.flush();
        return new PressResult(WorldCommandResult.Status.APPLIED, view(article, me, now));
    }

    // ------------------------------------------------------------------- apoio

    /** Peso do voto pelo nível de quem vota. */
    int weight(int level) {
        GameRulesFile.Press press = rules.press();
        int weight = press.voteWeights().get(0);
        for (int i = 0; i < press.voteLevels().size(); i++) {
            if (level >= press.voteLevels().get(i)) {
                weight = press.voteWeights().get(i);
            }
        }
        return weight;
    }

    private OffsetDateTime nextArticleAt(WorldPlayer me, OffsetDateTime now) {
        GameRulesFile.Press press = rules.press();
        long minutes = Math.max(press.articleMinCooldownMinutes(), press.articleCooldownMinutes()
                - (long) me.passive(Passive.PROPAGANDA) * rules.skills().propagandaMinutesPerPoint());
        return articles.findFirstByWorldIdAndAuthorAccountIdAndNewspaperIdIsNullAndPartyIdIsNullOrderByCreatedAtDesc(me.getWorldId(),
                me.getAccountId())
                .map(last -> last.getCreatedAt().plus(rules.gameMinutes(minutes)))
                .filter(now::isBefore).orElse(null);
    }

    private Duration voteWindow() {
        return rules.gameMinutes(rules.press().voteHours() * 60L);
    }

    private String voteProblem(Article article, WorldPlayer me, OffsetDateTime now) {
        if (article.getAuthorAccountId().equals(me.getAccountId())) {
            return "não se vota no próprio artigo";
        }
        if (votes.existsById(new ArticleVote.Key(article.getId(), me.getAccountId()))) {
            return "você já votou neste artigo";
        }
        if (!now.isBefore(article.getCreatedAt().plus(voteWindow()))) {
            return "a votação deste artigo fechou";
        }
        return null;
    }

    ArticleView view(Article article, WorldPlayer me, OffsetDateTime now) {
        List<ArticleComment> list = comments.findByArticleIdOrderByCreatedAt(article.getId());
        Set<String> ids = new HashSet<>();
        ids.add(article.getAuthorAccountId());
        list.forEach(c -> ids.add(c.getAuthorAccountId()));
        Map<String, String> names = names(ids);
        Set<String> liked = likes.findByAccountIdAndCommentIdIn(me.getAccountId(),
                list.stream().map(ArticleComment::getId).toList()).stream().map(CommentLike::getCommentId)
                .collect(Collectors.toSet());
        Summary summary = summaries(List.of(article), me.getAccountId()).get(0);
        return new ArticleView(summary, article.getBody(), article.getCreatedAt().plus(voteWindow()),
                article.getAuthorAccountId().equals(me.getAccountId()), voteProblem(article, me, now),
                weight(me.getLevel()), list.stream().map(c -> new Comment(c.getId(), c.getAuthorAccountId(),
                        names.get(c.getAuthorAccountId()), c.getParentId(), c.getBody(), c.getLikes(),
                        c.getCreatedAt(), liked.contains(c.getId()))).toList());
    }

    List<Summary> summaries(List<Article> list, String viewerId) {
        Map<String, String> names = names(list.stream().map(Article::getAuthorAccountId).collect(Collectors.toSet()));
        Map<String, String> papers = newspapers.findAllById(list.stream().map(Article::getNewspaperId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(com.warzation.domain.press.Newspaper::getId,
                        com.warzation.domain.press.Newspaper::getName));
        Map<String, String> partyNames = parties.findAllById(list.stream().map(Article::getPartyId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(com.warzation.domain.politics.Party::getId,
                        com.warzation.domain.politics.Party::getName));
        Map<String, Boolean> mine = votes.findByAccountIdAndArticleIdIn(viewerId,
                list.stream().map(Article::getId).toList()).stream()
                .collect(Collectors.toMap(ArticleVote::getArticleId, ArticleVote::isUp));
        return list.stream().map(a -> new Summary(a.getId(), a.getAuthorAccountId(),
                names.get(a.getAuthorAccountId()), a.getLanguage(), a.getTitle(), preview(a.getBody()), a.getScore(),
                a.getLikes(), a.getDislikes(), a.getComments(), a.getCreatedAt(), a.getEditedAt(), a.getPrize(),
                mine.get(a.getId()), a.getNewspaperId(),
                a.getNewspaperId() == null ? null : papers.get(a.getNewspaperId()), a.getPartyId(),
                a.getPartyId() == null ? null : partyNames.get(a.getPartyId()))).toList();
    }

    private Map<String, String> names(Set<String> ids) {
        return accounts.findAllById(ids).stream().collect(Collectors.toMap(Account::getId, Account::getName));
    }

    private static String preview(String body) {
        return body.length() <= PREVIEW ? body : body.substring(0, PREVIEW).stripTrailing() + "…";
    }

    void checkText(String title, String body, Map<String, String> fields) {
        GameRulesFile.Press press = rules.press();
        if (title.length() < press.titleMin() || title.length() > press.titleMax()) {
            fields.put("title", "de " + press.titleMin() + " a " + press.titleMax() + " caracteres");
        }
        if (body.length() < press.bodyMin() || body.length() > press.bodyMax()) {
            fields.put("body", "de " + press.bodyMin() + " a " + press.bodyMax() + " caracteres");
        }
    }

    static String clean(String title) {
        return title == null ? "" : title.strip().replaceAll("\\s+", " ");
    }

    private Article require(String worldId, String articleId) {
        return articles.findById(articleId).filter(a -> a.getWorldId().equals(worldId))
                .orElseThrow(() -> refused("Artigo não encontrado"));
    }

    private Optional<PressResult> replay(Player player, UUID commandId, String type, String worldId,
            String argument, java.util.function.Supplier<String> articleOf) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        WorldPlayer me = active(worldId, player.id());
        String articleId = articleOf.get();
        return Optional.of(new PressResult(WorldCommandResult.Status.DUPLICATE,
                view(require(worldId, articleId), me, OffsetDateTime.now(clock))));
    }

    private void save(UUID commandId, String accountId, String type, String worldId, String argument,
            String articleId, OffsetDateTime now) {
        commands.save(WorldCommand.action(commandId, accountId, type, worldId, argument, now));
    }

    private WorldPlayer active(String worldId, String accountId) {
        return players.findById(new WorldPlayerKey(worldId, accountId)).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    private WorldPlayer lock(String worldId, String accountId, OffsetDateTime now) {
        WorldPlayer me = players.findByIdForUpdate(worldId, accountId).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        playerService.settle(me, now);
        return me;
    }

    private static WorldRuleException refused(String message) {
        return new WorldRuleException(WorldRuleException.Reason.PRESS_NOT_ALLOWED, message);
    }
}
