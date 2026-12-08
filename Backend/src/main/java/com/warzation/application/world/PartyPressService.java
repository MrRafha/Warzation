package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.politics.Party;
import com.warzation.domain.politics.PartyBuilding;
import com.warzation.domain.politics.PartyRepository;
import com.warzation.domain.politics.PartyRole;
import com.warzation.domain.press.Article;
import com.warzation.domain.press.ArticleRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Imprensa do partido (Docs/01, seção 10): o porta-voz, com 3 dias de
 * filiação, publica em nome do partido 1 texto por dia por nível da
 * Assessoria de Imprensa (até 5), com a manutenção em dia. Não usa a espera
 * pessoal, não mexe na reputação e não concorre ao prêmio.
 */
@Service
public class PartyPressService {

    /** Situação do porta-voz; para quem não é porta-voz, o partido vem nulo. */
    public record Status(String partyId, String partyName, int quota, long used, String problem) {
    }

    private final PartyRepository parties;
    private final ArticleRepository articles;
    private final WorldPlayerRepository players;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final PressService press;
    private final GameRules rules;
    private final Clock clock;

    public PartyPressService(PartyRepository parties, ArticleRepository articles, WorldPlayerRepository players,
            WorldCommandRepository commands, WorldEventLog eventLog, PlayerService playerService, PressService press,
            GameRules rules, Clock clock) {
        this.parties = parties;
        this.articles = articles;
        this.players = players;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.press = press;
        this.rules = rules;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Status status(Player player, String worldId) {
        World world = playerService.require(worldId);
        WorldPlayer me = active(worldId, player.id());
        Status none = new Status(null, null, 0, 0, "só o porta-voz publica em nome do partido");
        if (me.getPartyRole() != PartyRole.PORTA_VOZ || me.getPartyId() == null) {
            return none;
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        return parties.findByWorldIdAndId(worldId, me.getPartyId()).map(party -> status(world, party, me, now))
                .orElse(none);
    }

    @Transactional
    public PressService.PressResult publish(Player player, UUID commandId, String worldId, String language,
            String title, String body) {
        String head = PressService.clean(title);
        String text = body == null ? "" : body.strip();
        String lang = language == null ? "" : language.trim().toUpperCase(Locale.ROOT);
        Map<String, String> fields = new LinkedHashMap<>();
        press.checkText(head, text, fields);
        if (!rules.press().languages().contains(lang)) {
            fields.put("language", "um dos idiomas da lista");
        }
        if (!fields.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", fields);
        }
        String argument = lang + ":" + head;
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.PARTY_PRESS, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            WorldPlayer me = active(worldId, player.id());
            Article last = Optional.ofNullable(me.getPartyId()).flatMap(articles::findFirstByPartyIdOrderByCreatedAtDesc)
                    .orElseThrow(() -> refused("Artigo não encontrado"));
            return new PressService.PressResult(WorldCommandResult.Status.DUPLICATE,
                    press.view(last, me, OffsetDateTime.now(clock)));
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = active(worldId, player.id());
        if (me.getPartyRole() != PartyRole.PORTA_VOZ || me.getPartyId() == null) {
            throw refused("Só o porta-voz publica em nome do partido");
        }
        Party party = parties.findByIdForUpdate(worldId, me.getPartyId())
                .orElseThrow(() -> refused("Partido não encontrado"));
        String problem = status(world, party, me, now).problem();
        if (problem != null) {
            throw refused(problem);
        }
        Article article = articles.save(new Article(UUID.randomUUID().toString(), worldId, player.id(), lang, head,
                text, now).inParty(party.getId()));
        eventLog.record(worldId, WorldEvent.ARTICLE_PUBLISHED, player.id(), commandId, now,
                Map.of("articleId", article.getId(), "language", lang, "partyId", party.getId()));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.PARTY_PRESS, worldId, argument, now));
        return new PressService.PressResult(WorldCommandResult.Status.APPLIED, press.view(article, me, now));
    }

    private Status status(World world, Party party, WorldPlayer me, OffsetDateTime now) {
        GameRulesFile.Press rule = rules.press();
        int level = party.levelAt(PartyBuilding.ASSESSORIA_IMPRENSA, now);
        int quota = Math.min(level, rule.partyPressMaxPosts());
        OffsetDateTime next = world.getNextDayAt();
        OffsetDateTime dayStart = (next == null ? now : next).minus(rules.dayDuration());
        long used = articles.countByPartyIdAndCreatedAtGreaterThanEqual(party.getId(), dayStart);
        String problem = null;
        if (party.isDissolved()) {
            problem = "o partido foi dissolvido";
        } else if (me.getPartyJoinedAt() != null && now.isBefore(me.getPartyJoinedAt()
                .plus(rules.gameMinutes(rule.partyPressMinDays() * 24L * 60)))) {
            problem = "o porta-voz precisa de " + rule.partyPressMinDays() + " dias de filiação";
        } else if (level < 1) {
            problem = "o partido não tem a Assessoria de Imprensa";
        } else if (party.inDebt()) {
            problem = "a manutenção dos prédios do partido está atrasada";
        } else if (used >= quota) {
            problem = "o partido já publicou " + used + " de " + quota + " textos hoje";
        }
        return new Status(party.getId(), party.getName(), quota, used, problem);
    }

    private WorldPlayer active(String worldId, String accountId) {
        return players.findById(new WorldPlayerKey(worldId, accountId)).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    private static WorldRuleException refused(String message) {
        return new WorldRuleException(WorldRuleException.Reason.PRESS_NOT_ALLOWED, message);
    }
}
