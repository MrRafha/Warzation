-- Etapa A4, parte 4b: embargo e transferência de dinheiro.
CREATE TABLE embargoes (
    world_id VARCHAR(36) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    target_country_id VARCHAR(10) NOT NULL,
    imposed_by VARCHAR(50) NOT NULL,
    imposed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (world_id, country_id, target_country_id)
);

CREATE TABLE money_transfers (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    from_account_id VARCHAR(50) NOT NULL,
    to_account_id VARCHAR(50) NOT NULL,
    amount BIGINT NOT NULL,
    sent_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_money_transfers_from ON money_transfers (world_id, from_account_id, sent_at);
CREATE INDEX idx_money_transfers_to ON money_transfers (world_id, to_account_id, sent_at);
