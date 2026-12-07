-- Etapa A2, parte 6e: fronteiras e vistos.
ALTER TABLE world_countries ADD COLUMN borders_closed BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE visas (
    world_id VARCHAR(36) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL,
    requested_at TIMESTAMP WITH TIME ZONE NOT NULL,
    decided_at TIMESTAMP WITH TIME ZONE,
    decided_by VARCHAR(50),
    PRIMARY KEY (world_id, country_id, account_id)
);
CREATE INDEX visas_holder ON visas (world_id, account_id, status);
