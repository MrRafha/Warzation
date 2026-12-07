-- Etapa A1, parte 3: habilidades e passivas (Docs/01, seção 6).
-- As quatro habilidades começam no 1; uma sobe por vez, até upgrade_ends_at.
ALTER TABLE world_players ADD COLUMN skill_quartel INT NOT NULL DEFAULT 1;
ALTER TABLE world_players ADD COLUMN skill_tecnicas INT NOT NULL DEFAULT 1;
ALTER TABLE world_players ADD COLUMN skill_cientista INT NOT NULL DEFAULT 1;
ALTER TABLE world_players ADD COLUMN skill_suprimento INT NOT NULL DEFAULT 1;
ALTER TABLE world_players ADD COLUMN upgrade_skill VARCHAR(30);
ALTER TABLE world_players ADD COLUMN upgrade_ends_at TIMESTAMP WITH TIME ZONE;

-- Pontos passivos distribuídos (1 por nível do jogador).
ALTER TABLE world_players ADD COLUMN passive_propaganda INT NOT NULL DEFAULT 0;
ALTER TABLE world_players ADD COLUMN passive_impostos INT NOT NULL DEFAULT 0;
ALTER TABLE world_players ADD COLUMN passive_voo_rapido INT NOT NULL DEFAULT 0;
ALTER TABLE world_players ADD COLUMN passive_armazem_grande INT NOT NULL DEFAULT 0;
