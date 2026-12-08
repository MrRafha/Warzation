-- Etapa A4, parte 4d1: jornais com equipe, convites, assinantes e manchete (Docs/01, seção 10).
CREATE TABLE newspapers (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    owner_account_id VARCHAR(50) NOT NULL,
    name VARCHAR(60) NOT NULL,
    slogan VARCHAR(150),
    language VARCHAR(5) NOT NULL,
    province_id VARCHAR(50) NOT NULL,
    treasury BIGINT NOT NULL,
    headline_article_id VARCHAR(36),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    closed_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_newspapers_world ON newspapers (world_id, closed_at);

-- A equipe, com o dono numa linha de cargo DONO; guarda o último texto de cada um.
CREATE TABLE newspaper_staff (
    newspaper_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    world_id VARCHAR(36) NOT NULL,
    role VARCHAR(20) NOT NULL,
    joined_at TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (newspaper_id, account_id)
);
CREATE INDEX idx_newspaper_staff_player ON newspaper_staff (world_id, account_id);

CREATE TABLE newspaper_invites (
    newspaper_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    world_id VARCHAR(36) NOT NULL,
    role VARCHAR(20) NOT NULL,
    invited_by VARCHAR(50) NOT NULL,
    invited_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (newspaper_id, account_id)
);
CREATE INDEX idx_newspaper_invites_player ON newspaper_invites (world_id, account_id);

CREATE TABLE newspaper_subscriptions (
    newspaper_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    subscribed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (newspaper_id, account_id)
);

ALTER TABLE articles ADD COLUMN newspaper_id VARCHAR(36);
CREATE INDEX idx_articles_newspaper ON articles (newspaper_id, created_at);
