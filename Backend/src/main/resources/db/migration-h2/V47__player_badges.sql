-- Etapa A5, parte 5c2: insígnias (Docs/01, seção 13.2, página Rozetler & Başarımlar).
CREATE TABLE player_badges (
    world_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    badge VARCHAR(30) NOT NULL,
    earned_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (world_id, account_id, badge)
);
