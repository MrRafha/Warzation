-- Etapa A3, parte 3b: guerra de conquista.
CREATE TABLE wars (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    kind VARCHAR(20) NOT NULL,
    attacker_country_id VARCHAR(10) NOT NULL,
    defender_country_id VARCHAR(10) NOT NULL,
    attacker_province_id VARCHAR(50) NOT NULL,
    target_province_id VARCHAR(50) NOT NULL,
    declared_at TIMESTAMP WITH TIME ZONE NOT NULL,
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    attack_damage BIGINT NOT NULL DEFAULT 0,
    defense_damage BIGINT NOT NULL DEFAULT 0,
    closed_at TIMESTAMP WITH TIME ZONE,
    result VARCHAR(20)
);
CREATE INDEX wars_open ON wars (world_id, closed_at, ends_at);

CREATE TABLE war_participants (
    war_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    side VARCHAR(10) NOT NULL,
    damage BIGINT NOT NULL DEFAULT 0,
    hits INT NOT NULL DEFAULT 0,
    last_hit_at TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (war_id, account_id)
);

ALTER TABLE world_players ADD COLUMN free_attack_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE world_countries ADD COLUMN extinct_at TIMESTAMP WITH TIME ZONE;
