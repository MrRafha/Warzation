-- Etapa A2, parte 1: partidos políticos (Docs/01, seção 8.2).
-- O país do partido é o dono da província sede, calculado na leitura.
CREATE TABLE parties (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    name VARCHAR(50) NOT NULL,
    -- Nome em minúsculas para a unicidade; vira nulo quando o partido é dissolvido.
    name_key VARCHAR(50),
    acronym VARCHAR(5),
    manifesto VARCHAR(500),
    ideology VARCHAR(20),
    open_access BOOLEAN NOT NULL,
    hq_province_id VARCHAR(50) NOT NULL,
    treasury BIGINT NOT NULL DEFAULT 0,
    founded_at TIMESTAMP WITH TIME ZONE NOT NULL,
    dissolved_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_parties_name UNIQUE (world_id, name_key)
);
CREATE INDEX ix_parties_world ON parties (world_id);

-- Livro-caixa do partido: todo movimento aparece para os membros.
CREATE TABLE party_ledger (
    id VARCHAR(36) PRIMARY KEY,
    party_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    kind VARCHAR(20) NOT NULL,
    amount BIGINT NOT NULL,
    at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX ix_party_ledger_party ON party_ledger (party_id, at);

-- Um partido por jogador e um pedido pendente por vez.
ALTER TABLE world_players ADD COLUMN party_id VARCHAR(36);
ALTER TABLE world_players ADD COLUMN party_role VARCHAR(20);
ALTER TABLE world_players ADD COLUMN party_joined_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE world_players ADD COLUMN party_request_id VARCHAR(36);
ALTER TABLE world_players ADD COLUMN party_requested_at TIMESTAMP WITH TIME ZONE;
CREATE INDEX ix_world_players_party ON world_players (party_id);
CREATE INDEX ix_world_players_party_request ON world_players (party_request_id);

-- Argumentos de comando maiores (partido + jogador).
ALTER TABLE world_commands ALTER COLUMN argument SET DATA TYPE VARCHAR(200);
