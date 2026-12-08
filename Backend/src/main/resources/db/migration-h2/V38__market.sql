-- Etapa A4, parte 4a: mercado de recursos (Docs/01, seção 5.4).
CREATE TABLE market_offers (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    seller_account_id VARCHAR(50) NOT NULL,
    resource VARCHAR(20) NOT NULL,
    price BIGINT NOT NULL,
    units BIGINT NOT NULL,
    units_left BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    closed_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_market_offers_book ON market_offers (world_id, resource, status, price, created_at);
CREATE INDEX idx_market_offers_seller ON market_offers (world_id, seller_account_id, resource, created_at);

CREATE TABLE market_sales (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    offer_id VARCHAR(36) NOT NULL,
    seller_account_id VARCHAR(50) NOT NULL,
    buyer_account_id VARCHAR(50) NOT NULL,
    resource VARCHAR(20) NOT NULL,
    units BIGINT NOT NULL,
    price BIGINT NOT NULL,
    sold_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_market_sales_time ON market_sales (world_id, resource, sold_at);

-- Uma linha por recurso e mundo: serializa o livro e guarda o último ponto do gráfico.
CREATE TABLE market_books (
    world_id VARCHAR(36) NOT NULL,
    resource VARCHAR(20) NOT NULL,
    charted_at TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (world_id, resource)
);

CREATE TABLE market_points (
    world_id VARCHAR(36) NOT NULL,
    resource VARCHAR(20) NOT NULL,
    at TIMESTAMP WITH TIME ZONE NOT NULL,
    price BIGINT,
    sale_average BIGINT,
    volume BIGINT NOT NULL,
    trades INTEGER NOT NULL,
    PRIMARY KEY (world_id, resource, at)
);
