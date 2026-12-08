package com.warzation.application.world;

import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.application.player.PlayerDirectory;
import com.warzation.domain.chat.ChatMessage;
import com.warzation.domain.chat.ChatMessageRepository;
import com.warzation.domain.chat.ChatReport;
import com.warzation.domain.chat.ChatReportRepository;
import com.warzation.domain.press.Article;
import com.warzation.domain.press.ArticleCommentRepository;
import com.warzation.domain.press.ArticleRepository;
import com.warzation.domain.press.ArticleVoteRepository;
import com.warzation.domain.press.NewspaperRepository;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moderação do painel do admin (Docs/06, seção 8.2): expulsar e banir
 * jogador, apagar mensagem do chat do país e apagar artigo.
 */
@Service
public class ModerationService {

    /** Quantas mensagens e artigos recentes o painel mostra. */
    static final int RECENT = 100;
    static final int MAX_REASON = 200;
    /** Autor das remoções feitas pelo admin. */
    static final String ADMIN = "admin";

    private final WorldRepository worlds;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final ChatMessageRepository chat;
    private final ChatReportRepository reports;
    private final ArticleRepository articles;
    private final ArticleVoteRepository votes;
    private final ArticleCommentRepository comments;
    private final NewspaperRepository newspapers;
    private final PlayerDirectory directory;
    private final WorldEventLog eventLog;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final WarRoomService warRooms;

    public ModerationService(WorldRepository worlds, WorldPlayerRepository players, AccountRepository accounts,
            ChatMessageRepository chat, ChatReportRepository reports, ArticleRepository articles,
            ArticleVoteRepository votes, ArticleCommentRepository comments, NewspaperRepository newspapers,
            PlayerDirectory directory, WorldEventLog eventLog, ApplicationEventPublisher events, Clock clock,
            WarRoomService warRooms) {
        this.warRooms = warRooms;
        this.worlds = worlds;
        this.players = players;
        this.accounts = accounts;
        this.chat = chat;
        this.reports = reports;
        this.articles = articles;
        this.votes = votes;
        this.comments = comments;
        this.newspapers = newspapers;
        this.directory = directory;
        this.eventLog = eventLog;
        this.events = events;
        this.clock = clock;
    }

    /** Mensagem de chat: do país ({@code countryId}) ou de uma guerra ({@code warId}). */
    public record ChatLine(String id, String countryId, String authorId, String authorName, String body,
            OffsetDateTime postedAt, int reports, String warId) {
    }

    public record ArticleLine(String id, String authorId, String authorName, String language, String title,
            String excerpt, OffsetDateTime createdAt, boolean inNewspaper, int comments) {
    }

    public record Ban(String accountId, String name, OffsetDateTime bannedAt, String reason) {
    }

    /** Tira o jogador do mundo; ele pode voltar pelo Entrar no jogo, com o mesmo personagem. */
    @Transactional
    public void kick(String worldId, String accountId) {
        requireWorld(worldId);
        WorldPlayer player = players.findByIdForUpdate(worldId, accountId)
                .filter(WorldPlayer::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Jogador não está neste mundo: " + accountId));
        OffsetDateTime now = OffsetDateTime.now(clock);
        removeFromWorld(player, now);
        eventLog.record(worldId, WorldEvent.PLAYER_KICKED, accountId, null, now, Map.of());
        events.publishEvent(new WorldChanged(worldId));
    }

    /** Bane a conta: sai do mundo em que está e não entra em nenhum até ser liberada. */
    @Transactional
    public Ban ban(String accountId, String reason) {
        String text = reason == null ? null : reason.strip();
        if (text != null && text.length() > MAX_REASON) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("reason", "no máximo " + MAX_REASON + " caracteres"));
        }
        Account account = accounts.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada: " + accountId));
        OffsetDateTime now = OffsetDateTime.now(clock);
        String worldId = account.getActiveWorldId();
        if (worldId != null) {
            players.findByIdForUpdate(worldId, accountId).filter(WorldPlayer::isActive)
                    .ifPresent(player -> player.leave(now));
            eventLog.record(worldId, WorldEvent.PLAYER_BANNED, accountId, null, now, Map.of());
            events.publishEvent(new WorldChanged(worldId));
        }
        account.ban(text == null || text.isEmpty() ? null : text, now);
        return toBan(account);
    }

    @Transactional
    public void unban(String accountId) {
        accounts.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada: " + accountId))
                .unban();
    }

    @Transactional(readOnly = true)
    public List<Ban> bans() {
        return accounts.findByBannedAtIsNotNullOrderByBannedAtDesc().stream().map(this::toBan).toList();
    }

    /** Mensagens recentes do chat de todos os países; as denunciadas primeiro. */
    @Transactional(readOnly = true)
    public List<ChatLine> chat(String worldId) {
        requireWorld(worldId);
        List<ChatMessage> recent = chat.findByWorldIdAndRemovedAtIsNullOrderByPostedAtDesc(worldId,
                PageRequest.of(0, RECENT));
        Map<String, Long> reported = recent.isEmpty() ? Map.of()
                : reports.findByMessageIdIn(recent.stream().map(ChatMessage::getId).toList()).stream()
                        .collect(Collectors.groupingBy(ChatReport::getMessageId, Collectors.counting()));
        // Chat dos países e das guerras juntos: denunciadas primeiro, depois as mais novas.
        List<ChatLine> lines = new java.util.ArrayList<>(recent.stream()
                .map(m -> new ChatLine(m.getId(), m.getCountryId(), m.getAuthorAccountId(),
                        nameOf(m.getAuthorAccountId()), m.getBody(), m.getPostedAt(),
                        reported.getOrDefault(m.getId(), 0L).intValue(), null))
                .toList());
        warRooms.moderation(worldId, RECENT).forEach(m -> lines.add(new ChatLine(m.id(), null, m.authorId(),
                m.authorName(), m.body(), m.postedAt(), m.reports(), m.warId())));
        lines.sort(Comparator.comparing((ChatLine line) -> line.reports() == 0)
                .thenComparing(ChatLine::postedAt, Comparator.reverseOrder()));
        return lines.size() > RECENT * 2 ? lines.subList(0, RECENT * 2) : lines;
    }

    @Transactional
    public void removeChat(String worldId, String messageId) {
        var found = chat.findById(messageId).filter(m -> m.getWorldId().equals(worldId));
        if (found.isEmpty()) {
            if (!warRooms.remove(worldId, messageId, ADMIN)) {
                throw new ResourceNotFoundException("Mensagem não encontrada: " + messageId);
            }
            return;
        }
        ChatMessage message = found.get();
        if (!message.isRemoved()) {
            message.remove(ADMIN, OffsetDateTime.now(clock));
            events.publishEvent(new ChatService.ChatChanged(worldId, message.getCountryId()));
        }
    }

    @Transactional(readOnly = true)
    public List<ArticleLine> articles(String worldId) {
        requireWorld(worldId);
        return articles.findByWorldIdOrderByCreatedAtDesc(worldId, PageRequest.of(0, RECENT)).stream()
                .map(a -> new ArticleLine(a.getId(), a.getAuthorAccountId(), nameOf(a.getAuthorAccountId()),
                        a.getLanguage(), a.getTitle(), excerpt(a.getBody()), a.getCreatedAt(),
                        a.getNewspaperId() != null, a.getComments()))
                .toList();
    }

    /** Apaga o artigo com votos e comentários, como a retirada de texto do jornal. */
    @Transactional
    public void deleteArticle(String worldId, String articleId) {
        Article article = articles.findById(articleId).filter(a -> a.getWorldId().equals(worldId))
                .orElseThrow(() -> new ResourceNotFoundException("Artigo não encontrado: " + articleId));
        if (article.getNewspaperId() != null) {
            newspapers.findById(article.getNewspaperId())
                    .filter(paper -> articleId.equals(paper.getHeadlineArticleId()))
                    .ifPresent(paper -> paper.headline(null));
        }
        votes.deleteByArticleId(articleId);
        comments.deleteByArticleId(articleId);
        articles.delete(article);
        eventLog.record(worldId, WorldEvent.ARTICLE_REMOVED, article.getAuthorAccountId(), null,
                OffsetDateTime.now(clock), Map.of());
    }

    private void removeFromWorld(WorldPlayer player, OffsetDateTime now) {
        player.leave(now);
        accounts.findByIdForUpdate(player.getAccountId())
                .filter(account -> player.getWorldId().equals(account.getActiveWorldId()))
                .ifPresent(Account::leaveWorld);
    }

    private void requireWorld(String worldId) {
        if (!worlds.existsById(worldId)) {
            throw new ResourceNotFoundException("Mundo não encontrado: " + worldId);
        }
    }

    private Ban toBan(Account account) {
        return new Ban(account.getId(), account.getName(), account.getBannedAt(), account.getBanReason());
    }

    private String nameOf(String accountId) {
        return directory.findById(accountId).map(Player::name)
                .or(() -> accounts.findById(accountId).map(Account::getName))
                .orElse(accountId);
    }

    private static String excerpt(String body) {
        String flat = body.replaceAll("\\s+", " ").strip();
        return flat.length() <= 160 ? flat : flat.substring(0, 159) + "…";
    }
}
