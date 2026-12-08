-- Etapa A4, parte 4e: leilão de diamantes e leilão de fábricas (Docs/01, seção 5.5).
CREATE TABLE diamond_lots (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    diamonds INTEGER NOT NULL,
    top_account_id VARCHAR(50),
    top_bid BIGINT NOT NULL,
    resolved_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_diamond_lots_hour UNIQUE (world_id, starts_at)
);
CREATE INDEX idx_diamond_lots_due ON diamond_lots (world_id, resolved_at, ends_at);

CREATE TABLE factory_auctions (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    factory_id VARCHAR(36) NOT NULL,
    seller_account_id VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL,
    queued_at TIMESTAMP WITH TIME ZONE NOT NULL,
    starts_at TIMESTAMP WITH TIME ZONE,
    ends_at TIMESTAMP WITH TIME ZONE,
    min_bid INTEGER NOT NULL,
    top_account_id VARCHAR(50),
    top_bid INTEGER NOT NULL,
    resolved_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_factory_auctions_world ON factory_auctions (world_id, status, queued_at);
CREATE INDEX idx_factory_auctions_factory ON factory_auctions (factory_id, status);

-- Última abertura diária do leilão de fábricas de cada mundo.
CREATE TABLE auction_clocks (
    world_id VARCHAR(36) PRIMARY KEY,
    factories_opened_at TIMESTAMP WITH TIME ZONE
);
