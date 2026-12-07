-- Etapa A2, parte 2: eleições e parlamento (Docs/01, seções 8.1 e 8.4).
ALTER TABLE world_countries ADD COLUMN government_form VARCHAR(20) NOT NULL DEFAULT 'REPUBLICA';
ALTER TABLE world_countries ADD COLUMN head_account_id VARCHAR(50);
ALTER TABLE world_countries ADD COLUMN parliament_size INT NOT NULL DEFAULT 50;

-- Uma eleição (presidencial + parlamentar no mesmo dia) por país e ciclo.
CREATE TABLE elections (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    candidacy_at TIMESTAMP WITH TIME ZONE NOT NULL,
    voting_starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    voting_ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    -- A lista de candidatos congela no início da votação.
    frozen BOOLEAN NOT NULL DEFAULT FALSE,
    seats INT NOT NULL,
    closed_at TIMESTAMP WITH TIME ZONE,
    president_account_id VARCHAR(50),
    CONSTRAINT uq_elections_cycle UNIQUE (world_id, country_id, voting_starts_at)
);
CREATE INDEX ix_elections_country ON elections (world_id, country_id, voting_starts_at);

-- Candidaturas congeladas: um candidato presidencial e uma lista parlamentar por partido.
CREATE TABLE election_candidates (
    election_id VARCHAR(36) NOT NULL,
    kind VARCHAR(12) NOT NULL,
    party_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50),
    -- Resultado, preenchido ao fechar: votos válidos e cadeiras ganhas.
    votes BIGINT,
    seats INT,
    PRIMARY KEY (election_id, kind, party_id)
);

-- Um voto por eleitor e tipo; imutável e público.
CREATE TABLE election_votes (
    election_id VARCHAR(36) NOT NULL,
    kind VARCHAR(12) NOT NULL,
    voter_account_id VARCHAR(50) NOT NULL,
    party_id VARCHAR(36) NOT NULL,
    voted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (election_id, kind, voter_account_id)
);

-- Cadeiras do parlamento em vigor; account_id nulo é cadeira vaga.
CREATE TABLE parliament_seats (
    world_id VARCHAR(36) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    seat_no INT NOT NULL,
    party_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50),
    PRIMARY KEY (world_id, country_id, seat_no)
);
