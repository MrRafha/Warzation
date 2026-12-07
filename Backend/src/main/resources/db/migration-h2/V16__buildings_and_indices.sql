-- Etapa A1, parte 4: prédios, tesouro da província e carreira acadêmica
-- (Docs/01, seção 7). Os índices são calculados na leitura, como ranking.
ALTER TABLE world_provinces ADD COLUMN building_escola INT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN building_base_militar INT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN building_estrada INT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN building_hospital INT NOT NULL DEFAULT 0;

ALTER TABLE world_provinces ADD COLUMN treasury_money BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN treasury_couro BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN treasury_trm BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN treasury_petroleo BIGINT NOT NULL DEFAULT 0;
ALTER TABLE world_provinces ADD COLUMN treasury_ouro BIGINT NOT NULL DEFAULT 0;

ALTER TABLE world_players ADD COLUMN academic_province_id VARCHAR(50);
