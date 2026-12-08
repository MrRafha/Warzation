-- Etapa A4, parte 4d3: censura de imprensa, jornal oficial e imprensa do partido (Docs/01, seção 10).
ALTER TABLE world_countries ADD COLUMN press_censored BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE world_countries ADD COLUMN official_newspaper_id VARCHAR(36);
ALTER TABLE world_countries ADD COLUMN official_invite_newspaper_id VARCHAR(36);
ALTER TABLE articles ADD COLUMN party_id VARCHAR(36);
CREATE INDEX idx_articles_party ON articles (party_id, created_at);
