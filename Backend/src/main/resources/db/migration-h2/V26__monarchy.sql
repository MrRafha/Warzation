-- Etapa A2, parte 6b: monarquia constitucional (prestígio, herdeiros, regente e títulos).
ALTER TABLE world_countries ADD COLUMN dynasty_prestige INT NOT NULL DEFAULT 0;
ALTER TABLE world_countries ADD COLUMN heir1_account_id VARCHAR(50);
ALTER TABLE world_countries ADD COLUMN heir2_account_id VARCHAR(50);
ALTER TABLE world_countries ADD COLUMN monarch_active_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE noble_titles (
    world_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    rank VARCHAR(10) NOT NULL,
    granted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (world_id, account_id)
);
CREATE INDEX noble_titles_country ON noble_titles (world_id, country_id);
