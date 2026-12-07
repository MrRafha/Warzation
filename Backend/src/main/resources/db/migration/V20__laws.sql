-- Etapa A2, parte 3: projetos de lei e imposto (Docs/01, seção 8.5).
-- Imposto do país por tipo de fábrica, em %. Taxa padrão do original: a levantar (provisório 0).
ALTER TABLE world_countries ADD COLUMN tax_diamante INT NOT NULL DEFAULT 0;
ALTER TABLE world_countries ADD COLUMN tax_couro INT NOT NULL DEFAULT 0;
ALTER TABLE world_countries ADD COLUMN tax_trm INT NOT NULL DEFAULT 0;
ALTER TABLE world_countries ADD COLUMN tax_petroleo INT NOT NULL DEFAULT 0;
ALTER TABLE world_countries ADD COLUMN tax_ouro INT NOT NULL DEFAULT 0;

CREATE TABLE bills (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    kind VARCHAR(30) NOT NULL,
    title VARCHAR(100) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    -- Parâmetros do tipo (ex.: "OURO:10" no imposto), já validados.
    params VARCHAR(100),
    proposer_account_id VARCHAR(50) NOT NULL,
    proposed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL,
    closed_at TIMESTAMP WITH TIME ZONE,
    yes_votes INT,
    no_votes INT,
    eligible_voters INT
);
CREATE INDEX ix_bills_country ON bills (world_id, country_id, status, ends_at);

CREATE TABLE bill_votes (
    bill_id VARCHAR(36) NOT NULL,
    voter_account_id VARCHAR(50) NOT NULL,
    approve BOOLEAN NOT NULL,
    voted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (bill_id, voter_account_id)
);
