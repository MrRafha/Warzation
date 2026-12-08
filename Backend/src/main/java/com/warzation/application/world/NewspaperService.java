package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.press.Article;
import com.warzation.domain.press.ArticleCommentRepository;
import com.warzation.domain.press.ArticleRepository;
import com.warzation.domain.press.ArticleVoteRepository;
import com.warzation.domain.press.Newspaper;
import com.warzation.domain.press.NewspaperInvite;
import com.warzation.domain.press.NewspaperInviteRepository;
import com.warzation.domain.press.NewspaperRepository;
import com.warzation.domain.press.NewspaperRole;
import com.warzation.domain.press.NewspaperStaff;
import com.warzation.domain.press.NewspaperStaffRepository;
import com.warzation.domain.press.NewspaperSubscription;
import com.warzation.domain.press.NewspaperSubscriptionRepository;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashMap;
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
 * Jornais (Docs/01, seção 10, parte 4d1): criar (nível 10, R$ 100.000, um
 * por jogador, sede onde o criador está), equipe por convite de 3 dias,
 * um texto por membro a cada dia, manchete, assinantes de nível 10+,
 * retirar artigo e fechar o jornal (sem volta; o caixa vai ao dono).
 */
@Service
public class NewspaperService {

    public record Card(String id, String name, String slogan, String language, String provinceId,
            String provinceName, String ownerId, String ownerName, long subscribers, long articles) {
    }

    public record Invite(String newspaperId, String newspaperName, String accountId, String name,
            NewspaperRole role, OffsetDateTime expiresAt) {
    }

    public record Member(String accountId, String name, NewspaperRole role, OffsetDateTime joinedAt,
            boolean postedToday) {
    }

    public record Membership(String newspaperId, String newspaperName, NewspaperRole role) {
    }

    public record ListView(List<Card> newspapers, Membership mine, List<Invite> invites,
            /** Por que eu não posso criar um jornal; nulo se posso. */
            String createProblem, int cost, int minLevel, int nameMin, int nameMax, int sloganMax,
            List<String> languages) {
    }

    public record NewspaperView(Card newspaper, long treasury, List<Member> staff,
            /** Convites pendentes, para quem cuida da equipe. */
            List<Invite> invites,
            /** Vagas livres por cargo. */
            Map<NewspaperRole, Long> openSlots, NewspaperRole myRole, boolean subscribed,
            /** Por que eu não posso assinar; nulo se posso. */
            String subscribeProblem,
            /** Por que eu não posso publicar hoje; nulo se posso. */
            String publishProblem, PressService.Summary headline, List<PressService.Summary> articles,
            boolean open) {
    }

    public record NewspaperResult(WorldCommandResult.Status status, NewspaperView newspaper) {
    }

    private static final int ARTICLES_SHOWN = 20;

    private final NewspaperRepository newspapers;
    private final NewspaperStaffRepository staff;
    private final NewspaperInviteRepository invites;
    private final NewspaperSubscriptionRepository subscriptions;
    private final ArticleRepository articles;
    private final ArticleVoteRepository votes;
    private final ArticleCommentRepository comments;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final PressService press;
    private final ProvinceTransfers transfers;
    private final GameRules rules;
    private final Clock clock;

    public NewspaperService(NewspaperRepository newspapers, NewspaperStaffRepository staff,
            NewspaperInviteRepository invites, NewspaperSubscriptionRepository subscriptions,
            ArticleRepository articles, ArticleVoteRepository votes, ArticleCommentRepository comments,
            WorldPlayerRepository players, AccountRepository accounts, WorldCommandRepository commands,
            WorldEventLog eventLog, PlayerService playerService, PressService press, ProvinceTransfers transfers,
            GameRules rules, Clock clock) {
        this.newspapers = newspapers;
        this.staff = staff;
        this.invites = invites;
        this.subscriptions = subscriptions;
        this.articles = articles;
        this.votes = votes;
        this.comments = comments;
        this.players = players;
        this.accounts = accounts;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.press = press;
        this.transfers = transfers;
        this.rules = rules;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ leitura

    @Transactional(readOnly = true)
    public ListView list(Player player, String worldId) {
        World world = playerService.require(worldId);
        WorldPlayer me = active(worldId, player.id());
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<Newspaper> open = newspapers.findByWorldIdAndClosedAtIsNull(worldId);
        Map<String, Long> subscribers = subscriberCounts(open);
        List<Card> cards = open.stream().map(n -> card(n, subscribers.getOrDefault(n.getId(), 0L)))
                .sorted(Comparator.comparingLong(Card::subscribers).reversed().thenComparing(Card::name))
                .toList();
        GameRulesFile.Press rule = rules.press();
        List<String> languages = new java.util.ArrayList<>(rule.languages());
        languages.add(0, Newspaper.GENERAL);
        return new ListView(cards, membership(worldId, me.getAccountId()), myInvites(worldId, me.getAccountId(), now),
                createProblem(me, now), rule.newspaperCost(), rule.newspaperMinLevel(), rule.newspaperNameMin(),
                rule.newspaperNameMax(), rule.newspaperSloganMax(), languages);
    }

    @Transactional(readOnly = true)
    public NewspaperView view(Player player, String worldId, String newspaperId) {
        World world = playerService.require(worldId);
        WorldPlayer me = active(worldId, player.id());
        return view(world, require(worldId, newspaperId), me, OffsetDateTime.now(clock));
    }

    // ----------------------------------------------------------------- comandos

    @Transactional
    public NewspaperResult create(Player player, UUID commandId, String worldId, String name, String slogan,
            String language) {
        GameRulesFile.Press rule = rules.press();
        String title = PressService.clean(name);
        String motto = slogan == null ? "" : PressService.clean(slogan);
        String lang = language == null ? "" : language.trim().toUpperCase(Locale.ROOT);
        Map<String, String> fields = new LinkedHashMap<>();
        if (title.length() < rule.newspaperNameMin() || title.length() > rule.newspaperNameMax()) {
            fields.put("name", "de " + rule.newspaperNameMin() + " a " + rule.newspaperNameMax() + " caracteres");
        }
        if (motto.length() > rule.newspaperSloganMax()) {
            fields.put("slogan", "até " + rule.newspaperSloganMax() + " caracteres");
        }
        if (!Newspaper.GENERAL.equals(lang) && !rule.languages().contains(lang)) {
            fields.put("language", "um idioma da lista ou GERAL");
        }
        if (!fields.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", fields);
        }
        Optional<NewspaperResult> replay = replay(player, commandId, worldId, "criar:" + title, () -> newspapers
                .findFirstByWorldIdAndOwnerAccountIdAndClosedAtIsNull(worldId, player.id()).map(Newspaper::getId)
                .orElse(null));
        if (replay.isPresent()) {
            return replay.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = lock(worldId, player.id(), now);
        String problem = createProblem(me, now);
        if (problem != null) {
            throw refused(problem);
        }
        me.pay(rule.newspaperCost());
        Newspaper paper = newspapers.save(new Newspaper(UUID.randomUUID().toString(), worldId, player.id(), title,
                motto.isEmpty() ? null : motto, lang, me.getLocationProvinceId(), now));
        staff.save(new NewspaperStaff(paper.getId(), player.id(), worldId, NewspaperRole.DONO, now));
        invites.deleteByWorldIdAndAccountId(worldId, player.id());
        eventLog.record(worldId, WorldEvent.NEWSPAPER_FOUNDED, player.id(), commandId, now,
                Map.of("newspaperId", paper.getId(), "name", title));
        return done(commandId, player, worldId, "criar:" + title, world, paper, me, now);
    }

    /** Convida um jogador para um cargo; quem cuida da equipe convida, e o convite vale alguns dias. */
    @Transactional
    public NewspaperResult invite(Player player, UUID commandId, String worldId, String newspaperId,
            String accountId, NewspaperRole role) {
        String argument = "convidar:" + newspaperId + ":" + accountId + ":" + role;
        Optional<NewspaperResult> replay = replay(player, commandId, worldId, argument, () -> newspaperId);
        if (replay.isPresent()) {
            return replay.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Newspaper paper = lockOpen(worldId, newspaperId);
        WorldPlayer me = active(worldId, player.id());
        NewspaperRole mine = roleOf(paper, player.id())
                .filter(NewspaperRole::managesStaff)
                .orElseThrow(() -> refused("Só o dono e o editor-chefe convidam"));
        if (role == NewspaperRole.DONO) {
            throw refused("O jornal tem um dono só");
        }
        if (role == NewspaperRole.EDITOR_CHEFE && mine != NewspaperRole.DONO) {
            throw refused("Só o dono escolhe o editor-chefe");
        }
        players.findById(new WorldPlayerKey(worldId, accountId)).filter(WorldPlayer::isActive)
                .orElseThrow(() -> refused("Jogador não encontrado neste mundo"));
        if (staff.findFirstByWorldIdAndAccountId(worldId, accountId).isPresent()) {
            throw refused("Este jogador já está na equipe de um jornal");
        }
        if (openSlots(paper).getOrDefault(role, 0L) <= 0) {
            throw refused("Não há vaga para este cargo");
        }
        invites.save(new NewspaperInvite(newspaperId, accountId, worldId, role, player.id(), now,
                now.plus(rules.gameMinutes(rules.press().newspaperInviteDays() * 24L * 60))));
        return done(commandId, player, worldId, argument, world, paper, me, now);
    }

    /** O convidado aceita ou recusa. */
    @Transactional
    public NewspaperResult answer(Player player, UUID commandId, String worldId, String newspaperId,
            boolean accept) {
        String argument = "responder:" + newspaperId + ":" + accept;
        Optional<NewspaperResult> replay = replay(player, commandId, worldId, argument, () -> newspaperId);
        if (replay.isPresent()) {
            return replay.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Newspaper paper = lockOpen(worldId, newspaperId);
        WorldPlayer me = active(worldId, player.id());
        NewspaperInvite invite = invites.findById(new NewspaperInvite.Key(newspaperId, player.id()))
                .filter(i -> now.isBefore(i.getExpiresAt()))
                .orElseThrow(() -> refused("Não há convite válido deste jornal"));
        invites.delete(invite);
        if (accept) {
            if (staff.findFirstByWorldIdAndAccountId(worldId, player.id()).isPresent()) {
                throw refused("Você já está na equipe de um jornal");
            }
            if (openSlots(paper).getOrDefault(invite.getRole(), 0L) <= 0) {
                throw refused("A vaga deste cargo já foi preenchida");
            }
            staff.save(new NewspaperStaff(newspaperId, player.id(), worldId, invite.getRole(), now));
            invites.deleteByWorldIdAndAccountId(worldId, player.id());
        }
        return done(commandId, player, worldId, argument, world, paper, me, now);
    }

    /** Tira alguém da equipe (dono e editor-chefe, menos o dono) ou sai dela (qualquer membro, menos o dono). */
    @Transactional
    public NewspaperResult removeStaff(Player player, UUID commandId, String worldId, String newspaperId,
            String accountId) {
        String argument = "tirar:" + newspaperId + ":" + accountId;
        Optional<NewspaperResult> replay = replay(player, commandId, worldId, argument, () -> newspaperId);
        if (replay.isPresent()) {
            return replay.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Newspaper paper = lockOpen(worldId, newspaperId);
        WorldPlayer me = active(worldId, player.id());
        NewspaperStaff member = staff.findById(new NewspaperStaff.Key(newspaperId, accountId))
                .orElseThrow(() -> refused("Este jogador não está na equipe"));
        if (member.getRole() == NewspaperRole.DONO) {
            throw refused("O dono não sai do jornal; ele pode fechar o jornal");
        }
        boolean self = accountId.equals(player.id());
        if (!self) {
            NewspaperRole mine = roleOf(paper, player.id()).filter(NewspaperRole::managesStaff)
                    .orElseThrow(() -> refused("Só o dono e o editor-chefe cuidam da equipe"));
            if (member.getRole() == NewspaperRole.EDITOR_CHEFE && mine != NewspaperRole.DONO) {
                throw refused("Só o dono tira o editor-chefe");
            }
        }
        staff.delete(member);
        return done(commandId, player, worldId, argument, world, paper, me, now);
    }

    /** Publica em nome do jornal: um texto por membro a cada dia, sem recarga pessoal nem reputação. */
    @Transactional
    public PressService.PressResult publish(Player player, UUID commandId, String worldId, String newspaperId,
            String language, String title, String body) {
        String head = PressService.clean(title);
        String text = body == null ? "" : body.strip();
        Map<String, String> fields = new LinkedHashMap<>();
        press.checkText(head, text, fields);
        if (!fields.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", fields);
        }
        String argument = "publicar:" + newspaperId + ":" + head;
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.NEWSPAPER, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            WorldPlayer me = active(worldId, player.id());
            Article last = articles.findByNewspaperIdOrderByCreatedAtDesc(newspaperId, PageRequest.of(0, 1)).stream()
                    .findFirst().orElseThrow(() -> refused("Artigo não encontrado"));
            return new PressService.PressResult(WorldCommandResult.Status.DUPLICATE,
                    press.view(last, me, OffsetDateTime.now(clock)));
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Newspaper paper = lockOpen(worldId, newspaperId);
        WorldPlayer me = active(worldId, player.id());
        NewspaperStaff member = staff.findById(new NewspaperStaff.Key(newspaperId, player.id()))
                .orElseThrow(() -> refused("Só a equipe publica no jornal"));
        String lang = Newspaper.GENERAL.equals(paper.getLanguage())
                ? (language == null ? "" : language.trim().toUpperCase(Locale.ROOT)) : paper.getLanguage();
        if (!rules.press().languages().contains(lang)) {
            throw new InvalidCommandException("Comando inválido", Map.of("language", "escolha o idioma do texto"));
        }
        String problem = publishProblem(world, member, now);
        if (problem != null) {
            throw refused(problem);
        }
        member.published(now);
        Article article = articles.save(new Article(UUID.randomUUID().toString(), worldId, player.id(), lang, head,
                text, now).inNewspaper(newspaperId));
        eventLog.record(worldId, WorldEvent.ARTICLE_PUBLISHED, player.id(), commandId, now,
                Map.of("articleId", article.getId(), "language", lang, "newspaperId", newspaperId));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.NEWSPAPER, worldId, argument, now));
        return new PressService.PressResult(WorldCommandResult.Status.APPLIED, press.view(article, me, now));
    }

    /** Escolhe a manchete (dono, editor-chefe e editores), entre os textos do jornal; nulo tira. */
    @Transactional
    public NewspaperResult headline(Player player, UUID commandId, String worldId, String newspaperId,
            String articleId) {
        String argument = "manchete:" + newspaperId + ":" + articleId;
        Optional<NewspaperResult> replay = replay(player, commandId, worldId, argument, () -> newspaperId);
        if (replay.isPresent()) {
            return replay.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Newspaper paper = lockOpen(worldId, newspaperId);
        WorldPlayer me = active(worldId, player.id());
        roleOf(paper, player.id()).filter(NewspaperRole::choosesHeadline)
                .orElseThrow(() -> refused("Só o dono, o editor-chefe e os editores escolhem a manchete"));
        if (articleId != null && articles.findById(articleId).filter(a -> newspaperId.equals(a.getNewspaperId()))
                .isEmpty()) {
            throw refused("A manchete precisa ser um texto do jornal");
        }
        paper.headline(articleId);
        return done(commandId, player, worldId, argument, world, paper, me, now);
    }

    /** Retira um texto do jornal (dono e editor-chefe); a vez do autor não volta. */
    @Transactional
    public NewspaperResult withdraw(Player player, UUID commandId, String worldId, String newspaperId,
            String articleId) {
        String argument = "retirar:" + newspaperId + ":" + articleId;
        Optional<NewspaperResult> replay = replay(player, commandId, worldId, argument, () -> newspaperId);
        if (replay.isPresent()) {
            return replay.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Newspaper paper = lockOpen(worldId, newspaperId);
        WorldPlayer me = active(worldId, player.id());
        roleOf(paper, player.id()).filter(NewspaperRole::managesStaff)
                .orElseThrow(() -> refused("Só o dono e o editor-chefe retiram textos"));
        Article article = articles.findById(articleId).filter(a -> newspaperId.equals(a.getNewspaperId()))
                .orElseThrow(() -> refused("Este texto não é do jornal"));
        if (articleId.equals(paper.getHeadlineArticleId())) {
            paper.headline(null);
        }
        votes.deleteByArticleId(articleId);
        comments.deleteByArticleId(articleId);
        articles.delete(article);
        return done(commandId, player, worldId, argument, world, paper, me, now);
    }

    @Transactional
    public NewspaperResult subscribe(Player player, UUID commandId, String worldId, String newspaperId,
            boolean subscribe) {
        String argument = "assinar:" + newspaperId + ":" + subscribe;
        Optional<NewspaperResult> replay = replay(player, commandId, worldId, argument, () -> newspaperId);
        if (replay.isPresent()) {
            return replay.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Newspaper paper = lockOpen(worldId, newspaperId);
        WorldPlayer me = active(worldId, player.id());
        NewspaperSubscription.Key key = new NewspaperSubscription.Key(newspaperId, player.id());
        if (subscribe) {
            String problem = subscribeProblem(me, paper);
            if (problem != null) {
                throw refused(problem);
            }
            subscriptions.save(new NewspaperSubscription(newspaperId, player.id(), now));
        } else {
            NewspaperSubscription found = subscriptions.findById(key)
                    .orElseThrow(() -> refused("Você não assina este jornal"));
            subscriptions.delete(found);
        }
        return done(commandId, player, worldId, argument, world, paper, me, now);
    }

    /** Fecha o jornal, sem volta: perde equipe, convites e assinantes; o caixa vai ao dono. */
    @Transactional
    public NewspaperResult close(Player player, UUID commandId, String worldId, String newspaperId) {
        String argument = "fechar:" + newspaperId;
        Optional<NewspaperResult> replay = replay(player, commandId, worldId, argument, () -> newspaperId);
        if (replay.isPresent()) {
            return replay.get();
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Newspaper paper = lockOpen(worldId, newspaperId);
        if (!paper.getOwnerAccountId().equals(player.id())) {
            throw refused("Só o dono fecha o jornal");
        }
        WorldPlayer me = lock(worldId, player.id(), now);
        me.earn(paper.empty());
        paper.headline(null);
        paper.close(now);
        staff.deleteByNewspaperId(newspaperId);
        invites.deleteByNewspaperId(newspaperId);
        subscriptions.deleteByNewspaperId(newspaperId);
        eventLog.record(worldId, WorldEvent.NEWSPAPER_CLOSED, player.id(), commandId, now,
                Map.of("newspaperId", newspaperId));
        return done(commandId, player, worldId, argument, world, paper, me, now);
    }

    // ------------------------------------------------------------------- apoio

    private NewspaperView view(World world, Newspaper paper, WorldPlayer me, OffsetDateTime now) {
        String worldId = world.getId();
        List<NewspaperStaff> members = staff.findByNewspaperIdOrderByJoinedAt(paper.getId());
        List<NewspaperInvite> pending = invites.findByNewspaperIdOrderByInvitedAt(paper.getId()).stream()
                .filter(i -> now.isBefore(i.getExpiresAt())).toList();
        Set<String> ids = new HashSet<>();
        members.forEach(m -> ids.add(m.getAccountId()));
        pending.forEach(i -> ids.add(i.getAccountId()));
        Map<String, String> names = names(ids);
        NewspaperRole myRole = members.stream().filter(m -> m.getAccountId().equals(me.getAccountId()))
                .map(NewspaperStaff::getRole).findFirst().orElse(null);
        OffsetDateTime dayStart = dayStart(world, now);
        List<Member> team = members.stream().sorted(Comparator.comparing(NewspaperStaff::getRole)
                .thenComparing(NewspaperStaff::getJoinedAt)).map(m -> new Member(m.getAccountId(),
                        names.get(m.getAccountId()), m.getRole(), m.getJoinedAt(),
                        m.getPublishedAt() != null && !m.getPublishedAt().isBefore(dayStart))).toList();
        List<Invite> invited = myRole != null && myRole.managesStaff() ? pending.stream()
                .map(i -> new Invite(paper.getId(), paper.getName(), i.getAccountId(), names.get(i.getAccountId()),
                        i.getRole(), i.getExpiresAt())).toList() : List.of();
        String publishProblem = members.stream().filter(m -> m.getAccountId().equals(me.getAccountId())).findFirst()
                .map(m -> publishProblem(world, m, now)).orElse("só a equipe publica no jornal");
        if (!paper.isOpen()) {
            publishProblem = "o jornal fechou";
        }
        List<Article> latest = articles.findByNewspaperIdOrderByCreatedAtDesc(paper.getId(),
                PageRequest.of(0, ARTICLES_SHOWN));
        PressService.Summary headline = paper.getHeadlineArticleId() == null ? null
                : articles.findById(paper.getHeadlineArticleId())
                        .map(a -> press.summaries(List.of(a), me.getAccountId()).get(0)).orElse(null);
        long subscribers = subscriptions.countByNewspaperId(paper.getId());
        boolean subscribed = subscriptions.existsById(new NewspaperSubscription.Key(paper.getId(),
                me.getAccountId()));
        return new NewspaperView(card(paper, subscribers),
                myRole == NewspaperRole.DONO ? paper.getTreasury() : 0, team, invited, openSlots(paper), myRole,
                subscribed, subscribed ? null : subscribeProblem(me, paper), publishProblem, headline,
                press.summaries(latest, me.getAccountId()), paper.isOpen());
    }

    private Card card(Newspaper paper, long subscribers) {
        String owner = accounts.findById(paper.getOwnerAccountId()).map(Account::getName).orElse(null);
        return new Card(paper.getId(), paper.getName(), paper.getSlogan(), paper.getLanguage(),
                paper.getProvinceId(), transfers.provinceNameOf(paper.getWorldId(), paper.getProvinceId()),
                paper.getOwnerAccountId(), owner, subscribers, articles.countByNewspaperId(paper.getId()));
    }

    private Map<NewspaperRole, Long> openSlots(Newspaper paper) {
        GameRulesFile.Press rule = rules.press();
        Map<NewspaperRole, Long> open = new LinkedHashMap<>();
        Map<NewspaperRole, Integer> slots = Map.of(NewspaperRole.EDITOR_CHEFE, rule.newspaperChiefSlots(),
                NewspaperRole.EDITOR, rule.newspaperEditorSlots(), NewspaperRole.COLUNISTA,
                rule.newspaperColumnistSlots(), NewspaperRole.REPORTER, rule.newspaperReporterSlots());
        for (NewspaperRole role : List.of(NewspaperRole.EDITOR_CHEFE, NewspaperRole.EDITOR, NewspaperRole.COLUNISTA,
                NewspaperRole.REPORTER)) {
            open.put(role, Math.max(0, slots.get(role) - staff.countByNewspaperIdAndRole(paper.getId(), role)));
        }
        return open;
    }

    private String createProblem(WorldPlayer me, OffsetDateTime now) {
        GameRulesFile.Press rule = rules.press();
        if (me.getLevel() < rule.newspaperMinLevel()) {
            return "cria jornal quem tem nível " + rule.newspaperMinLevel() + " ou mais";
        }
        if (newspapers.findFirstByWorldIdAndOwnerAccountIdAndClosedAtIsNull(me.getWorldId(), me.getAccountId())
                .isPresent()) {
            return "você já tem um jornal";
        }
        if (staff.findFirstByWorldIdAndAccountId(me.getWorldId(), me.getAccountId()).isPresent()) {
            return "saia da equipe do outro jornal antes";
        }
        if (me.isTravelingAt(now)) {
            return "não se cria jornal em viagem";
        }
        if (me.getMoney() < rule.newspaperCost()) {
            return "faltam R$ " + (rule.newspaperCost() - me.getMoney());
        }
        return null;
    }

    private String subscribeProblem(WorldPlayer me, Newspaper paper) {
        int level = rules.press().newspaperSubscribeMinLevel();
        if (!paper.isOpen()) {
            return "o jornal fechou";
        }
        if (subscriptions.existsById(new NewspaperSubscription.Key(paper.getId(), me.getAccountId()))) {
            return "você já assina este jornal";
        }
        return me.getLevel() < level ? "assina quem tem nível " + level + " ou mais" : null;
    }

    private String publishProblem(World world, NewspaperStaff member, OffsetDateTime now) {
        OffsetDateTime start = dayStart(world, now);
        if (member.getPublishedAt() != null && !member.getPublishedAt().isBefore(start)) {
            return "você já publicou hoje no jornal; a vez volta na virada do dia";
        }
        return null;
    }

    /** Começo do dia do mundo: a última virada. */
    private OffsetDateTime dayStart(World world, OffsetDateTime now) {
        OffsetDateTime next = world.getNextDayAt();
        return next == null ? now.minus(rules.dayDuration()) : next.minus(rules.dayDuration());
    }

    private Membership membership(String worldId, String accountId) {
        return staff.findFirstByWorldIdAndAccountId(worldId, accountId)
                .flatMap(m -> newspapers.findById(m.getNewspaperId())
                        .map(n -> new Membership(n.getId(), n.getName(), m.getRole())))
                .orElse(null);
    }

    private List<Invite> myInvites(String worldId, String accountId, OffsetDateTime now) {
        return invites.findByWorldIdAndAccountIdOrderByInvitedAt(worldId, accountId).stream()
                .filter(i -> now.isBefore(i.getExpiresAt()))
                .flatMap(i -> newspapers.findById(i.getNewspaperId()).filter(Newspaper::isOpen).stream()
                        .map(n -> new Invite(n.getId(), n.getName(), accountId, null, i.getRole(),
                                i.getExpiresAt())))
                .toList();
    }

    private Map<String, Long> subscriberCounts(List<Newspaper> list) {
        Map<String, Long> counts = new HashMap<>();
        if (list.isEmpty()) {
            return counts;
        }
        for (Object[] row : subscriptions.countAll(list.stream().map(Newspaper::getId).toList())) {
            counts.put((String) row[0], ((Number) row[1]).longValue());
        }
        return counts;
    }

    private Optional<NewspaperRole> roleOf(Newspaper paper, String accountId) {
        return staff.findById(new NewspaperStaff.Key(paper.getId(), accountId)).map(NewspaperStaff::getRole);
    }

    private Map<String, String> names(Set<String> ids) {
        return accounts.findAllById(ids).stream().collect(Collectors.toMap(Account::getId, Account::getName));
    }

    private Newspaper require(String worldId, String newspaperId) {
        return newspapers.findById(newspaperId).filter(n -> n.getWorldId().equals(worldId))
                .orElseThrow(() -> refused("Jornal não encontrado"));
    }

    private Newspaper lockOpen(String worldId, String newspaperId) {
        require(worldId, newspaperId);
        Newspaper paper = newspapers.findByIdForUpdate(newspaperId).orElseThrow();
        if (!paper.isOpen()) {
            throw refused("O jornal fechou");
        }
        return paper;
    }

    private Optional<NewspaperResult> replay(Player player, UUID commandId, String worldId, String argument,
            java.util.function.Supplier<String> newspaperOf) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), WorldCommand.NEWSPAPER, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        World world = playerService.require(worldId);
        WorldPlayer me = active(worldId, player.id());
        Newspaper paper = require(worldId, newspaperOf.get());
        return Optional.of(new NewspaperResult(WorldCommandResult.Status.DUPLICATE,
                view(world, paper, me, OffsetDateTime.now(clock))));
    }

    private NewspaperResult done(UUID commandId, Player player, String worldId, String argument, World world,
            Newspaper paper, WorldPlayer me, OffsetDateTime now) {
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.NEWSPAPER, worldId, argument, now));
        staff.flush();
        return new NewspaperResult(WorldCommandResult.Status.APPLIED, view(world, paper, me, now));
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
        return new WorldRuleException(WorldRuleException.Reason.NEWSPAPER_NOT_ALLOWED, message);
    }
}
