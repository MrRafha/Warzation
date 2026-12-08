-- Etapa A3, parte 3d2: guerra de independência.
CREATE TABLE independence_declarations (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    province_id VARCHAR(50) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    opened_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL,
    closed_at TIMESTAMP WITH TIME ZONE,
    war_id VARCHAR(36),
    new_country_id VARCHAR(10)
);
CREATE INDEX independence_declarations_province ON independence_declarations (world_id, province_id, status);

CREATE TABLE independence_signatures (
    declaration_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    motto VARCHAR(100) NOT NULL,
    diamonds INT NOT NULL,
    signed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (declaration_id, account_id)
);
