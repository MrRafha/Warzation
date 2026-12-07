-- Etapa A2, parte 6d2: independência por lei e eleição de fundação.
ALTER TABLE world_countries ADD COLUMN capital_province_id VARCHAR(50);
ALTER TABLE world_countries ADD COLUMN independent_since TIMESTAMP WITH TIME ZONE;
ALTER TABLE world_countries ADD COLUMN founded_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE founding_elections (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    province_id VARCHAR(50) NOT NULL,
    voting_starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    voting_ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    closed_at TIMESTAMP WITH TIME ZONE,
    winner_account_id VARCHAR(50)
);
CREATE INDEX founding_elections_province ON founding_elections (world_id, province_id);

CREATE TABLE founding_votes (
    election_id VARCHAR(36) NOT NULL,
    voter_account_id VARCHAR(50) NOT NULL,
    candidate_account_id VARCHAR(50) NOT NULL,
    voted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (election_id, voter_account_id)
);
