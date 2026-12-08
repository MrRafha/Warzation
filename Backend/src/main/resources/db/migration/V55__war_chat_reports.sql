-- Denúncia no chat da guerra (Docs/06, T2): as denunciadas vão para a moderação do painel do admin.
ALTER TABLE war_chat_messages ADD COLUMN removed_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE war_chat_messages ADD COLUMN removed_by VARCHAR(50);

CREATE TABLE war_chat_reports (
    message_id VARCHAR(36) NOT NULL,
    reporter_account_id VARCHAR(50) NOT NULL,
    reported_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (message_id, reporter_account_id)
);
