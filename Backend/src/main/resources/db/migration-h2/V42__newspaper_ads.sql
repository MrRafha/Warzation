-- Etapa A4, parte 4d2: anúncios, salários, caixa e mudança de sede do jornal (Docs/01, seção 10).
ALTER TABLE newspapers ADD COLUMN ad_price BIGINT NOT NULL DEFAULT 10000;
ALTER TABLE newspapers ADD COLUMN ads_paused BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE newspapers ADD COLUMN moved_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE newspapers ADD COLUMN salary_chief BIGINT NOT NULL DEFAULT 0;
ALTER TABLE newspapers ADD COLUMN salary_editor BIGINT NOT NULL DEFAULT 0;
ALTER TABLE newspapers ADD COLUMN salary_columnist BIGINT NOT NULL DEFAULT 0;
ALTER TABLE newspapers ADD COLUMN salary_reporter BIGINT NOT NULL DEFAULT 0;
ALTER TABLE newspapers ADD COLUMN salary_owner BIGINT NOT NULL DEFAULT 0;

CREATE TABLE newspaper_ads (
    id VARCHAR(36) PRIMARY KEY,
    newspaper_id VARCHAR(36) NOT NULL,
    world_id VARCHAR(36) NOT NULL,
    buyer_account_id VARCHAR(50) NOT NULL,
    text VARCHAR(300) NOT NULL,
    link_type VARCHAR(20) NOT NULL,
    link_id VARCHAR(50) NOT NULL,
    price BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_newspaper_ads_paper ON newspaper_ads (newspaper_id, ends_at);
