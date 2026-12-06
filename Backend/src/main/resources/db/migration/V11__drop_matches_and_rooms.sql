-- Etapa 0, parte 3: o modelo de mundos substitui partidas, salas e nações.
-- Ver Docs/03, seção 9.1 (migração para o modelo novo).

-- Partidas (V5 a V8) e sala de desenvolvimento (V2, V4).
DROP TABLE IF EXISTS match_events;
DROP TABLE IF EXISTS match_province_stocks;
DROP TABLE IF EXISTS match_units;
DROP TABLE IF EXISTS match_provinces;
DROP TABLE IF EXISTS match_commands;
DROP TABLE IF EXISTS match_participants;
DROP TABLE IF EXISTS matches;
DROP TABLE IF EXISTS processed_commands;
DROP TABLE IF EXISTS rooms;

-- Nações de teste e espaços de construção saem do cenário; cada estado ganha
-- uma capital no scenario.json, onde o jogador começa.
DROP TABLE IF EXISTS scenario_nation_provinces;
DROP TABLE IF EXISTS scenario_nations;
ALTER TABLE scenario_provinces DROP COLUMN building_slots;

-- Os mundos de teste criados antes desta versão usam o cenário antigo, que
-- muda de conteúdo (capitais). Eles são apagados para o cenário novo ser
-- carregado; as contas ficam, sem mundo ativo.
UPDATE accounts SET active_world_id = NULL;
DELETE FROM world_events;
DELETE FROM world_commands;
DELETE FROM world_players;
DELETE FROM world_provinces;
DELETE FROM world_countries;
DELETE FROM worlds;

-- Virada do dia de cada mundo (relógio do servidor).
-- next_day_at: quando vence a próxima virada; days_processed: viradas aplicadas;
-- days_skipped: viradas descartadas por excederem a recuperação máxima.
ALTER TABLE worlds ADD COLUMN next_day_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE worlds ADD COLUMN days_processed BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE worlds ADD COLUMN days_skipped BIGINT DEFAULT 0 NOT NULL;

CREATE INDEX idx_worlds_day_due ON worlds (status, next_day_at);
