-- Etapa A1, parte 2: fábricas, emprego, trabalho, cota diária e armazém
-- (Docs/01, seção 5).

CREATE TABLE factories (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL REFERENCES worlds (id) ON DELETE CASCADE,
    owner_account_id VARCHAR(50) NOT NULL,
    province_id VARCHAR(50) NOT NULL,
    factory_type VARCHAR(20) NOT NULL,
    level INT NOT NULL,
    wage_mode VARCHAR(10) NOT NULL,
    wage_value BIGINT NOT NULL,
    cash BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    FOREIGN KEY (world_id, owner_account_id) REFERENCES world_players (world_id, account_id),
    FOREIGN KEY (world_id, province_id) REFERENCES world_provinces (world_id, id),
    CHECK (level >= 1),
    CHECK (cash >= 0),
    CHECK (wage_value >= 0)
);

CREATE INDEX idx_factories_province ON factories (world_id, province_id);
CREATE INDEX idx_factories_owner ON factories (world_id, owner_account_id);

-- Emprego (um por jogador) e armazém pessoal.
ALTER TABLE world_players ADD COLUMN job_factory_id VARCHAR(36) REFERENCES factories (id);
ALTER TABLE world_players ADD COLUMN stock_couro BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_players ADD COLUMN stock_trm BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_players ADD COLUMN stock_petroleo BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_players ADD COLUMN stock_ouro BIGINT NOT NULL DEFAULT 0;
CREATE INDEX idx_world_players_job ON world_players (job_factory_id);

-- Cota diária por recurso em cada província: o uso vale para quota_day e
-- volta a zero quando o dia do mundo muda.
ALTER TABLE world_provinces ADD COLUMN quota_day BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN quota_used_couro BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN quota_used_trm BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN quota_used_petroleo BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN quota_used_ouro BIGINT NOT NULL DEFAULT 0;
