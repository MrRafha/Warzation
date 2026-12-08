-- Etapa A5, parte 5a: missões diárias, tarefas de início e histórico de XP (Docs/01, seção 13).
CREATE TABLE daily_task_claims (
    world_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    task_day DATE NOT NULL,
    task_key VARCHAR(30) NOT NULL,
    claimed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (world_id, account_id, task_day, task_key)
);

CREATE TABLE xp_gains (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    source VARCHAR(20) NOT NULL,
    amount BIGINT NOT NULL,
    gained_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_xp_gains_player ON xp_gains (world_id, account_id, gained_at);

-- Tarefas de início: quantas já foram feitas, quando a atual abriu e as telas vistas na de explorar.
ALTER TABLE world_players ADD COLUMN starter_step INTEGER NOT NULL DEFAULT 0;
ALTER TABLE world_players ADD COLUMN starter_step_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE world_players ADD COLUMN starter_explored VARCHAR(100);

CREATE INDEX idx_world_events_player ON world_events (world_id, account_id, event_type, occurred_at);
