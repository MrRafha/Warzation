-- Etapa A2, parte 4b: virada do dia do partido e salário do Estado (Docs/01, seções 8.2 e 8.9).

-- Última vez que o jogador apareceu no mundo: decide quem é membro de elite
-- (entrou no jogo naquele dia) e quem cai por inatividade de 14 dias. Quem já
-- existia começa como visto agora, para ninguém ser tirado do partido na
-- primeira virada.
ALTER TABLE world_players ADD COLUMN last_seen_at TIMESTAMP WITH TIME ZONE;
UPDATE world_players SET last_seen_at = CURRENT_TIMESTAMP;
ALTER TABLE world_players ALTER COLUMN last_seen_at SET NOT NULL;

-- Salário diário por cargo, definido pelo líder (o líder não recebe).
ALTER TABLE parties ADD COLUMN salary_vice BIGINT NOT NULL DEFAULT 0;
ALTER TABLE parties ADD COLUMN salary_porta_voz BIGINT NOT NULL DEFAULT 0;
ALTER TABLE parties ADD COLUMN salary_secretario BIGINT NOT NULL DEFAULT 0;
ALTER TABLE parties ADD COLUMN salary_membro BIGINT NOT NULL DEFAULT 0;
