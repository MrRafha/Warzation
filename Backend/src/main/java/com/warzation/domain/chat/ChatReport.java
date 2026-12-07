package com.warzation.domain.chat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

/** Denúncia de uma mensagem do chat: uma por pessoa. */
@Entity
@Table(name = "chat_reports")
@IdClass(ChatReport.Key.class)
public class ChatReport {

    @Id
    @Column(name = "message_id", nullable = false, length = 36)
    private String messageId;

    @Id
    @Column(name = "reporter_account_id", nullable = false, length = 50)
    private String reporterAccountId;

    @Column(name = "reported_at", nullable = false)
    private OffsetDateTime reportedAt;

    protected ChatReport() {
    }

    public ChatReport(String messageId, String reporterAccountId, OffsetDateTime reportedAt) {
        this.messageId = messageId;
        this.reporterAccountId = reporterAccountId;
        this.reportedAt = reportedAt;
    }

    public String getMessageId() {
        return messageId;
    }

    public String getReporterAccountId() {
        return reporterAccountId;
    }

    public static class Key implements Serializable {
        private String messageId;
        private String reporterAccountId;

        protected Key() {
        }

        public Key(String messageId, String reporterAccountId) {
            this.messageId = messageId;
            this.reporterAccountId = reporterAccountId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(messageId, key.messageId)
                    && Objects.equals(reporterAccountId, key.reporterAccountId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(messageId, reporterAccountId);
        }
    }
}
