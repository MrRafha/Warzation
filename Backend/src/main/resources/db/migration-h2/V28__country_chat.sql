-- Etapa A2, parte 7a: chat do país, denúncias e anúncio fixo.
ALTER TABLE world_countries ADD COLUMN announcement VARCHAR(500);
ALTER TABLE world_countries ADD COLUMN announcement_by VARCHAR(50);
ALTER TABLE world_countries ADD COLUMN announcement_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE chat_messages (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    author_account_id VARCHAR(50) NOT NULL,
    body VARCHAR(1000) NOT NULL,
    posted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    removed_at TIMESTAMP WITH TIME ZONE,
    removed_by VARCHAR(50)
);
CREATE INDEX chat_messages_country ON chat_messages (world_id, country_id, posted_at);

CREATE TABLE chat_reports (
    message_id VARCHAR(36) NOT NULL,
    reporter_account_id VARCHAR(50) NOT NULL,
    reported_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (message_id, reporter_account_id)
);
