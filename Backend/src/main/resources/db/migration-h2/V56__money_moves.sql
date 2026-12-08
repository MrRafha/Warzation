-- Telas, T4 (Docs/06): histórico econômico. Cada entrada ou saída de dinheiro do jogador, com o motivo
-- e o saldo depois dela. O tique do relógio apaga as de mais de 3 dias; a tela mostra 48 horas.
CREATE TABLE money_moves (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    reason VARCHAR(20) NOT NULL,
    amount BIGINT NOT NULL,
    balance BIGINT NOT NULL,
    moved_at TIMESTAMP WITH TIME ZONE NOT NULL,
    seq BIGINT NOT NULL
);
CREATE INDEX money_moves_player ON money_moves (world_id, account_id, moved_at);
