-- Etapa 0: modelo de mundos (Docs/03, seções 3 e 5). Convive com as partidas
-- até elas serem removidas.

-- Conta global. Por enquanto, uma por jogador de teste. active_world_id
-- garante um mundo ativo por conta.
CREATE TABLE accounts (
    id VARCHAR(50) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    active_world_id VARCHAR(36),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE worlds (
    id VARCHAR(36) PRIMARY KEY,
    scenario_id VARCHAR(50) NOT NULL REFERENCES scenarios (id),
    name VARCHAR(60) NOT NULL,
    status VARCHAR(20) NOT NULL,
    max_players INT NOT NULL,
    season_days INT NOT NULL,
    opens_at TIMESTAMP WITH TIME ZONE NOT NULL,
    registration_ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by VARCHAR(50) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_worlds_status ON worlds (status, opens_at);

ALTER TABLE accounts ADD CONSTRAINT fk_accounts_active_world
    FOREIGN KEY (active_world_id) REFERENCES worlds (id);

-- Países do mundo; no começo, um por estado do cenário.
CREATE TABLE world_countries (
    world_id VARCHAR(36) NOT NULL REFERENCES worlds (id) ON DELETE CASCADE,
    id VARCHAR(10) NOT NULL,
    name VARCHAR(100) NOT NULL,
    treasury BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (world_id, id)
);

-- Províncias copiadas do cenário ao abrir o mundo, com o país dono.
CREATE TABLE world_provinces (
    world_id VARCHAR(36) NOT NULL REFERENCES worlds (id) ON DELETE CASCADE,
    id VARCHAR(50) NOT NULL,
    scenario_id VARCHAR(50) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    PRIMARY KEY (world_id, id),
    FOREIGN KEY (scenario_id, id) REFERENCES scenario_provinces (scenario_id, id),
    FOREIGN KEY (world_id, country_id) REFERENCES world_countries (world_id, id)
);

-- Jogador: um por conta por mundo. left_at preenchido = saiu do mundo.
CREATE TABLE world_players (
    world_id VARCHAR(36) NOT NULL REFERENCES worlds (id) ON DELETE CASCADE,
    account_id VARCHAR(50) NOT NULL REFERENCES accounts (id),
    level INT NOT NULL,
    xp BIGINT NOT NULL,
    hp INT NOT NULL,
    hp_updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    money BIGINT NOT NULL CHECK (money >= 0),
    diamonds INT NOT NULL CHECK (diamonds >= 0),
    pills INT NOT NULL CHECK (pills >= 0),
    citizenship_country_id VARCHAR(10) NOT NULL,
    location_province_id VARCHAR(50) NOT NULL,
    joined_at TIMESTAMP WITH TIME ZONE NOT NULL,
    left_at TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (world_id, account_id),
    FOREIGN KEY (world_id, citizenship_country_id) REFERENCES world_countries (world_id, id),
    FOREIGN KEY (world_id, location_province_id) REFERENCES world_provinces (world_id, id)
);

CREATE INDEX idx_world_players_country ON world_players (world_id, citizenship_country_id);

-- Comandos de mundo já aplicados (idempotência).
CREATE TABLE world_commands (
    command_id UUID PRIMARY KEY,
    account_id VARCHAR(50) NOT NULL,
    command_type VARCHAR(30) NOT NULL,
    world_id VARCHAR(36) NOT NULL REFERENCES worlds (id) ON DELETE CASCADE,
    country_id VARCHAR(10),
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);

-- Log de eventos do mundo: um por mudança de estado, na mesma transação.
CREATE TABLE world_events (
    id UUID PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL REFERENCES worlds (id) ON DELETE CASCADE,
    seq BIGINT NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    account_id VARCHAR(50),
    command_id UUID,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    data VARCHAR(4000) NOT NULL,
    UNIQUE (world_id, seq)
);
