-- Fase A (clone do Diplomacia): o mundo é único e não acaba. Sem temporada,
-- não há duração, prazo de cadastro nem data de fim; ficam nulos.
ALTER TABLE worlds ALTER COLUMN season_days DROP NOT NULL;
ALTER TABLE worlds ALTER COLUMN registration_ends_at DROP NOT NULL;
ALTER TABLE worlds ALTER COLUMN ends_at DROP NOT NULL;
