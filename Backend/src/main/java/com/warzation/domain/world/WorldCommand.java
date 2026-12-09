package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/** Comando de mundo já aplicado; garante que reenvios não repitam o efeito. */
@Entity
@Table(name = "world_commands")
public class WorldCommand {

    public static final String CREATE_WORLD = "CREATE_WORLD";
    public static final String JOIN_WORLD = "JOIN_WORLD";
    public static final String LEAVE_WORLD = "LEAVE_WORLD";
    public static final String USE_PILLS = "USE_PILLS";
    public static final String TRAVEL = "TRAVEL";
    public static final String BUILD_FACTORY = "BUILD_FACTORY";
    public static final String SET_WAGE = "SET_WAGE";
    public static final String FACTORY_DEPOSIT = "FACTORY_DEPOSIT";
    public static final String FACTORY_WITHDRAW = "FACTORY_WITHDRAW";
    public static final String UPGRADE_FACTORY = "UPGRADE_FACTORY";
    public static final String TAKE_JOB = "TAKE_JOB";
    public static final String LEAVE_JOB = "LEAVE_JOB";
    public static final String WORK = "WORK";
    public static final String UPGRADE_SKILL = "UPGRADE_SKILL";
    public static final String SET_PASSIVES = "SET_PASSIVES";
    public static final String CHOOSE_CLASS = "CHOOSE_CLASS";
    public static final String PROFILE_SETTINGS = "PROFILE_SETTINGS";
    public static final String RENAME = "RENAME";
    public static final String PHOTO = "PHOTO";
    public static final String RENAME_FACTORY = "RENAME_FACTORY";
    public static final String FACTORY_ICON = "FACTORY_ICON";
    public static final String BLOCK_PLAYER = "BLOCK_PLAYER";
    public static final String DONATE_PROVINCE = "DONATE_PROVINCE";
    public static final String BUILD = "BUILD";
    public static final String SET_ACADEMIC = "SET_ACADEMIC";
    public static final String FOUND_PARTY = "FOUND_PARTY";
    public static final String JOIN_PARTY = "JOIN_PARTY";
    public static final String ANSWER_PARTY_REQUEST = "ANSWER_PARTY_REQUEST";
    public static final String LEAVE_PARTY = "LEAVE_PARTY";
    public static final String KICK_FROM_PARTY = "KICK_FROM_PARTY";
    public static final String SET_PARTY_ROLE = "SET_PARTY_ROLE";
    public static final String TRANSFER_PARTY = "TRANSFER_PARTY";
    public static final String CONFIGURE_PARTY = "CONFIGURE_PARTY";
    public static final String PARTY_DONATE = "PARTY_DONATE";
    public static final String SET_PARTY_SALARIES = "SET_PARTY_SALARIES";
    public static final String BUILD_PARTY = "BUILD_PARTY";
    public static final String MOVE_PARTY_HQ = "MOVE_PARTY_HQ";
    public static final String PARTY_WITHDRAW = "PARTY_WITHDRAW";
    public static final String DISSOLVE_PARTY = "DISSOLVE_PARTY";
    public static final String VOTE = "VOTE";
    public static final String PROPOSE_BILL = "PROPOSE_BILL";
    public static final String VOTE_BILL = "VOTE_BILL";
    public static final String VETO_BILL = "VETO_BILL";
    public static final String WITHDRAW_BILL = "WITHDRAW_BILL";
    public static final String RETURN_BILL = "RETURN_BILL";
    public static final String APPOINT_PRIME_MINISTER = "APPOINT_PRIME_MINISTER";
    public static final String GRANT_TITLE = "GRANT_TITLE";
    public static final String CHAT_POST = "CHAT_POST";
    public static final String WAR_CHAT_POST = "WAR_CHAT_POST";
    public static final String AUTO_WORK = "AUTO_WORK";
    public static final String CHAT_REPORT = "CHAT_REPORT";
    public static final String CHAT_REMOVE = "CHAT_REMOVE";
    public static final String ANNOUNCE = "ANNOUNCE";
    public static final String SEND_MESSAGE = "SEND_MESSAGE";
    public static final String READ_MESSAGES = "READ_MESSAGES";
    public static final String STATE_MESSAGE = "STATE_MESSAGE";
    public static final String FOUNDING_VOTE = "FOUNDING_VOTE";
    public static final String VISA = "VISA";
    public static final String ARMY = "ARMY";
    public static final String WAR_ATTACK = "WAR_ATTACK";
    public static final String WAR_AUTO = "WAR_AUTO";
    public static final String WAR_AUTO_STOP = "WAR_AUTO_STOP";
    public static final String OPERATION_JOIN = "OPERATION_JOIN";
    public static final String REVOLT_START = "REVOLT_START";
    public static final String INDEPENDENCE_SIGN = "INDEPENDENCE_SIGN";
    public static final String CEASEFIRE = "CEASEFIRE";
    public static final String MARKET_SELL = "MARKET_SELL";
    public static final String MARKET_BUY = "MARKET_BUY";
    public static final String MARKET_CANCEL = "MARKET_CANCEL";
    public static final String EMBARGO = "EMBARGO";
    public static final String MONEY_SEND = "MONEY_SEND";
    public static final String ARTICLE = "ARTICLE";
    public static final String ARTICLE_EDIT = "ARTICLE_EDIT";
    public static final String ARTICLE_VOTE = "ARTICLE_VOTE";
    public static final String ARTICLE_COMMENT = "ARTICLE_COMMENT";
    public static final String COMMENT_LIKE = "COMMENT_LIKE";
    public static final String NEWSPAPER = "NEWSPAPER";
    public static final String PARTY_PRESS = "PARTY_PRESS";
    public static final String AUCTION = "AUCTION";
    public static final String DAILY_TASK = "DAILY_TASK";
    public static final String APPOINT_MINISTER = "APPOINT_MINISTER";
    public static final String RESIGN_MINISTER = "RESIGN_MINISTER";
    public static final String TRANSFER_HEAD = "TRANSFER_HEAD";
    public static final String APPOINT_GOVERNOR = "APPOINT_GOVERNOR";
    public static final String ANSWER_ACADEMIC = "ANSWER_ACADEMIC";

    @Id
    @Column(name = "command_id", nullable = false)
    private UUID commandId;

    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "command_type", nullable = false, length = 30)
    private String commandType;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "country_id", length = 10)
    private String countryId;

    /** Argumento da ação (província de destino, quantidade...), para comparar a intenção. */
    @Column(name = "argument", length = 200)
    private String argument;

    @Column(name = "processed_at", nullable = false, updatable = false)
    private OffsetDateTime processedAt;

    protected WorldCommand() {
    }

    public WorldCommand(UUID commandId, String accountId, String commandType, String worldId, String countryId,
            OffsetDateTime processedAt) {
        this.commandId = commandId;
        this.accountId = accountId;
        this.commandType = commandType;
        this.worldId = worldId;
        this.countryId = countryId;
        this.processedAt = processedAt;
    }

    /** Ação de jogador dentro de um mundo, com o argumento que define a intenção. */
    public static WorldCommand action(UUID commandId, String accountId, String commandType, String worldId,
            String argument, OffsetDateTime processedAt) {
        WorldCommand command = new WorldCommand(commandId, accountId, commandType, worldId, null, processedAt);
        command.argument = argument;
        return command;
    }

    public boolean sameAction(String accountId, String commandType, String worldId, String argument) {
        return sameIntent(accountId, commandType, worldId, null) && Objects.equals(this.argument, argument);
    }

    /** {@code worldId} nulo significa "qualquer mundo" (criação, em que o id nasce no servidor). */
    public boolean sameIntent(String accountId, String commandType, String worldId, String countryId) {
        return this.accountId.equals(accountId)
                && this.commandType.equals(commandType)
                && (worldId == null || this.worldId.equals(worldId))
                && Objects.equals(this.countryId, countryId);
    }

    public String getWorldId() {
        return worldId;
    }

    public String getCountryId() {
        return countryId;
    }

    /** Mesmo autor e mesmo tipo, sem olhar o alvo (entrada automática, em que o servidor escolhe o mundo). */
    public boolean madeBy(String accountId, String commandType) {
        return this.accountId.equals(accountId) && this.commandType.equals(commandType);
    }
}
