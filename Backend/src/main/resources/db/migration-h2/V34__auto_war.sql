-- Etapa A3, parte 3c: guerra automática e operação militar.
ALTER TABLE world_players ADD COLUMN auto_war_id VARCHAR(36);
ALTER TABLE world_players ADD COLUMN auto_side VARCHAR(10);
ALTER TABLE world_players ADD COLUMN auto_mode VARCHAR(10);
ALTER TABLE world_players ADD COLUMN auto_until TIMESTAMP WITH TIME ZONE;
ALTER TABLE world_players ADD COLUMN auto_next_at TIMESTAMP WITH TIME ZONE;
CREATE INDEX world_players_auto ON world_players (world_id, auto_war_id);
