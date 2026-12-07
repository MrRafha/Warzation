-- Etapa A3, parte 3a: exército do jogador (principal e reserva).
CREATE TABLE army_units (
    world_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    main_count BIGINT NOT NULL DEFAULT 0,
    reserve_count BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (world_id, account_id, unit)
);

-- Quem já está no mundo recebe o exército inicial (200 infantarias e 100 caças).
INSERT INTO army_units (world_id, account_id, unit, main_count, reserve_count)
SELECT world_id, account_id, 'INFANTARIA', 200, 0 FROM world_players;
INSERT INTO army_units (world_id, account_id, unit, main_count, reserve_count)
SELECT world_id, account_id, 'CACA', 100, 0 FROM world_players;
