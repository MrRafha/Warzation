-- Perfil de jogador, parte 2 (Docs/01, seção 13.3, página Oyuncu Profili): biografia, Telegram,
-- sigla do partido, bloqueio de mensagens e data da coroação (coroa do rei no perfil).
ALTER TABLE world_players ADD COLUMN bio VARCHAR(500);
ALTER TABLE world_players ADD COLUMN telegram VARCHAR(32);
ALTER TABLE world_players ADD COLUMN show_party_prefix BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE player_blocks (
    world_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    blocked_account_id VARCHAR(50) NOT NULL,
    blocked_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (world_id, account_id, blocked_account_id)
);

ALTER TABLE world_countries ADD COLUMN crowned_at TIMESTAMP WITH TIME ZONE;
