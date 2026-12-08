-- Painel do admin, parte 2 (Docs/06, seção 8): métricas de linha de base do portão da A5.
-- Dia em que o jogador abriu o jogo (data UTC); base da retenção e dos ativos por dia.
CREATE TABLE player_active_days (
    world_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    active_on DATE NOT NULL,
    PRIMARY KEY (world_id, account_id, active_on)
);

-- Foto diária das métricas de cada mundo, em JSON, para comparar depois com a Fase B.
CREATE TABLE metric_snapshots (
    world_id VARCHAR(36) NOT NULL,
    taken_on DATE NOT NULL,
    taken_at TIMESTAMP WITH TIME ZONE NOT NULL,
    data TEXT NOT NULL,
    PRIMARY KEY (world_id, taken_on)
);
