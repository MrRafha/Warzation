package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Prêmio de missão diária resgatado (Docs/01, seção 13). */
@Entity
@Table(name = "daily_task_claims")
@IdClass(DailyTaskClaim.Key.class)
public class DailyTaskClaim {

    public record Key(String worldId, String accountId, LocalDate day, String taskKey) implements Serializable {
        public Key() {
            this(null, null, null, null);
        }
    }

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Id
    @Column(name = "task_day", nullable = false)
    private LocalDate day;

    @Id
    @Column(name = "task_key", nullable = false, length = 30)
    private String taskKey;

    @Column(name = "claimed_at", nullable = false)
    private OffsetDateTime claimedAt;

    protected DailyTaskClaim() {
    }

    public DailyTaskClaim(String worldId, String accountId, LocalDate day, String taskKey, OffsetDateTime at) {
        this.worldId = worldId;
        this.accountId = accountId;
        this.day = day;
        this.taskKey = taskKey;
        this.claimedAt = at;
    }

    public String getTaskKey() {
        return taskKey;
    }
}
