-- Telas, T3 (Docs/06): modo automático de fábrica. Por 24 horas, um turno de trabalho a cada 10 minutos.
ALTER TABLE world_players ADD COLUMN auto_work_until TIMESTAMP WITH TIME ZONE;
ALTER TABLE world_players ADD COLUMN auto_work_next_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE world_players ADD COLUMN auto_work_turns INT NOT NULL DEFAULT 0;
ALTER TABLE world_players ADD COLUMN auto_work_stop VARCHAR(30);
CREATE INDEX world_players_auto_work ON world_players (auto_work_next_at);
