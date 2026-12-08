-- Telas, T2 (Docs/06): dano de cada lado por hora (gráfico da guerra) e chat de cada guerra.
CREATE TABLE war_damage_hours (
    war_id VARCHAR(36) NOT NULL,
    hour_start TIMESTAMP WITH TIME ZONE NOT NULL,
    side VARCHAR(10) NOT NULL,
    damage BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (war_id, hour_start, side)
);

CREATE TABLE war_chat_messages (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    war_id VARCHAR(36) NOT NULL,
    author_account_id VARCHAR(50) NOT NULL,
    body VARCHAR(1000) NOT NULL,
    posted_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX war_chat_messages_war ON war_chat_messages (war_id, posted_at);
