package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Entrada do log de eventos do mundo. {@code data} é JSON e nunca contém tokens. */
@Entity
@Table(name = "world_events")
public class WorldEvent {

    public static final String WORLD_CREATED = "WORLD_CREATED";
    public static final String WORLD_FINISHED = "WORLD_FINISHED";
    public static final String ADMIN_NOTICE = "ADMIN_NOTICE";
    public static final String ADMIN_MONEY = "ADMIN_MONEY";
    public static final String ADMIN_DIAMONDS = "ADMIN_DIAMONDS";
    public static final String ADMIN_OFFICE = "ADMIN_OFFICE";
    public static final String PLAYER_JOINED = "PLAYER_JOINED";
    public static final String PLAYER_LEFT = "PLAYER_LEFT";
    public static final String PLAYER_KICKED = "PLAYER_KICKED";
    public static final String PLAYER_BANNED = "PLAYER_BANNED";
    public static final String ARTICLE_REMOVED = "ARTICLE_REMOVED";
    public static final String PLAYER_TRAVELED = "PLAYER_TRAVELED";
    public static final String PILLS_USED = "PILLS_USED";
    public static final String FACTORY_BUILT = "FACTORY_BUILT";
    public static final String WAGE_SET = "WAGE_SET";
    public static final String FACTORY_CASH = "FACTORY_CASH";
    public static final String FACTORY_UPGRADED = "FACTORY_UPGRADED";
    public static final String JOB_TAKEN = "JOB_TAKEN";
    public static final String JOB_LEFT = "JOB_LEFT";
    public static final String WORKED = "WORKED";
    public static final String SKILL_UPGRADE_STARTED = "SKILL_UPGRADE_STARTED";
    public static final String PASSIVES_SET = "PASSIVES_SET";
    public static final String CLASS_CHOSEN = "CLASS_CHOSEN";
    public static final String PROVINCE_DONATION = "PROVINCE_DONATION";
    public static final String BUILT = "BUILT";
    public static final String ACADEMIC_CAREER_SET = "ACADEMIC_CAREER_SET";
    public static final String PARTY_FOUNDED = "PARTY_FOUNDED";
    public static final String PARTY_JOINED = "PARTY_JOINED";
    public static final String PARTY_REQUESTED = "PARTY_REQUESTED";
    public static final String PARTY_REQUEST_ANSWERED = "PARTY_REQUEST_ANSWERED";
    public static final String PARTY_LEFT = "PARTY_LEFT";
    public static final String PARTY_KICKED = "PARTY_KICKED";
    public static final String PARTY_ROLE_SET = "PARTY_ROLE_SET";
    public static final String PARTY_TRANSFERRED = "PARTY_TRANSFERRED";
    public static final String PARTY_CONFIGURED = "PARTY_CONFIGURED";
    public static final String PARTY_TREASURY = "PARTY_TREASURY";
    public static final String PARTY_DISSOLVED = "PARTY_DISSOLVED";
    public static final String PARTY_SALARIES_SET = "PARTY_SALARIES_SET";
    public static final String PARTY_BUILDING = "PARTY_BUILDING";
    public static final String PARTY_HQ_MOVED = "PARTY_HQ_MOVED";
    /** Virada do dia de um partido: salários pagos e diamantes dos membros de elite. */
    public static final String PARTY_DAY = "PARTY_DAY";
    /** Inatividade de 14 dias: quem saiu, a liderança que passou ou o partido que fechou. */
    public static final String PARTY_INACTIVITY = "PARTY_INACTIVITY";
    /** Salário do Estado em diamantes pago na virada do dia, por país. */
    public static final String STATE_SALARY = "STATE_SALARY";
    public static final String ELECTION_OPENED = "ELECTION_OPENED";
    public static final String VOTED = "VOTED";
    public static final String ELECTION_CLOSED = "ELECTION_CLOSED";
    public static final String BILL_PROPOSED = "BILL_PROPOSED";
    public static final String BILL_VOTED = "BILL_VOTED";
    public static final String BILL_CLOSED = "BILL_CLOSED";
    public static final String MINISTER_APPOINTED = "MINISTER_APPOINTED";
    public static final String HEAD_TRANSFERRED = "HEAD_TRANSFERRED";
    public static final String GOVERNOR_APPOINTED = "GOVERNOR_APPOINTED";
    public static final String ACADEMIC_CAREER_REQUESTED = "ACADEMIC_CAREER_REQUESTED";
    public static final String GOVERNMENT_FORM_CHANGED = "GOVERNMENT_FORM_CHANGED";
    public static final String PRIME_MINISTER_CHANGED = "PRIME_MINISTER_CHANGED";
    public static final String BILL_RETURNED = "BILL_RETURNED";
    public static final String MONARCH_CROWNED = "MONARCH_CROWNED";
    public static final String MONARCHY_ENDED = "MONARCHY_ENDED";
    public static final String DYNASTY_PRESTIGE = "DYNASTY_PRESTIGE";
    public static final String TITLE_GRANTED = "TITLE_GRANTED";
    public static final String PROVINCE_TRANSFERRED = "PROVINCE_TRANSFERRED";
    public static final String PROVINCE_INDEPENDENT = "PROVINCE_INDEPENDENT";
    public static final String COUNTRY_FOUNDED = "COUNTRY_FOUNDED";
    public static final String VISA_DECIDED = "VISA_DECIDED";
    public static final String UNITS_TRAINED = "UNITS_TRAINED";
    public static final String WAR_DECLARED = "WAR_DECLARED";
    public static final String WAR_ENDED = "WAR_ENDED";
    public static final String EVENT_WAR_OPENED = "EVENT_WAR_OPENED";
    public static final String PROVINCE_CONQUERED = "PROVINCE_CONQUERED";
    public static final String COUNTRY_EXTINCT = "COUNTRY_EXTINCT";
    public static final String REVOLT_STARTED = "REVOLT_STARTED";
    public static final String REVOLT_WON = "REVOLT_WON";
    public static final String INDEPENDENCE_DECLARED = "INDEPENDENCE_DECLARED";
    public static final String INDEPENDENCE_WAR = "INDEPENDENCE_WAR";
    public static final String INDEPENDENCE_WON = "INDEPENDENCE_WON";
    public static final String CEASEFIRE_PROPOSED = "CEASEFIRE_PROPOSED";
    public static final String CEASEFIRE_SIGNED = "CEASEFIRE_SIGNED";
    public static final String MARKET_LISTED = "MARKET_LISTED";
    public static final String MARKET_BOUGHT = "MARKET_BOUGHT";
    public static final String MARKET_CANCELED = "MARKET_CANCELED";
    public static final String EMBARGO_IMPOSED = "EMBARGO_IMPOSED";
    public static final String EMBARGO_LIFTED = "EMBARGO_LIFTED";
    public static final String MONEY_SENT = "MONEY_SENT";
    public static final String ARTICLE_PUBLISHED = "ARTICLE_PUBLISHED";
    public static final String ARTICLE_PRIZE = "ARTICLE_PRIZE";
    public static final String NEWSPAPER_FOUNDED = "NEWSPAPER_FOUNDED";
    public static final String NEWSPAPER_CLOSED = "NEWSPAPER_CLOSED";
    public static final String NEWSPAPER_SALARY = "NEWSPAPER_SALARY";
    public static final String NEWSPAPER_AD = "NEWSPAPER_AD";
    public static final String DIAMOND_LOT_WON = "DIAMOND_LOT_WON";
    public static final String DAILY_TASK_CLAIMED = "DAILY_TASK_CLAIMED";
    public static final String STARTER_TASK_DONE = "STARTER_TASK_DONE";
    public static final String FACTORY_AUCTION_LISTED = "FACTORY_AUCTION_LISTED";
    public static final String FACTORY_AUCTION_OPENED = "FACTORY_AUCTION_OPENED";
    public static final String FACTORY_AUCTION_ENDED = "FACTORY_AUCTION_ENDED";
    public static final String BORDERS_FEE_PAID = "BORDERS_FEE_PAID";
    public static final String BORDERS_OPENED_UNPAID = "BORDERS_OPENED_UNPAID";
    public static final String FOUNDING_POSTPONED = "FOUNDING_POSTPONED";

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "seq", nullable = false)
    private long seq;

    @Column(name = "event_type", nullable = false, length = 40)
    private String eventType;

    @Column(name = "account_id", length = 50)
    private String accountId;

    @Column(name = "command_id")
    private UUID commandId;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private OffsetDateTime occurredAt;

    @Column(name = "data", nullable = false, length = 4000)
    private String data;

    protected WorldEvent() {
    }

    public WorldEvent(String worldId, long seq, String eventType, String accountId, UUID commandId,
            OffsetDateTime occurredAt, String data) {
        this.id = UUID.randomUUID();
        this.worldId = worldId;
        this.seq = seq;
        this.eventType = eventType;
        this.accountId = accountId;
        this.commandId = commandId;
        this.occurredAt = occurredAt;
        this.data = data;
    }

    public long getSeq() {
        return seq;
    }

    public String getEventType() {
        return eventType;
    }

    public String getAccountId() {
        return accountId;
    }

    public UUID getCommandId() {
        return commandId;
    }

    public OffsetDateTime getOccurredAt() {
        return occurredAt;
    }

    public String getData() {
        return data;
    }
}
