-- Etapa A4, parte 4c: artigos, votos, comentários e reputação (Docs/01, seção 10).
ALTER TABLE world_players ADD COLUMN reputation BIGINT NOT NULL DEFAULT 0;

CREATE TABLE articles (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    author_account_id VARCHAR(50) NOT NULL,
    language VARCHAR(5) NOT NULL,
    title VARCHAR(120) NOT NULL,
    body TEXT NOT NULL,
    score BIGINT NOT NULL,
    likes INTEGER NOT NULL,
    dislikes INTEGER NOT NULL,
    comments INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    edited_at TIMESTAMP WITH TIME ZONE,
    prize INTEGER
);
CREATE INDEX idx_articles_world_time ON articles (world_id, created_at);
CREATE INDEX idx_articles_author ON articles (world_id, author_account_id, created_at);

CREATE TABLE article_votes (
    article_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    up BOOLEAN NOT NULL,
    weight INTEGER NOT NULL,
    voted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (article_id, account_id)
);

CREATE TABLE article_comments (
    id VARCHAR(36) PRIMARY KEY,
    article_id VARCHAR(36) NOT NULL,
    author_account_id VARCHAR(50) NOT NULL,
    parent_id VARCHAR(36),
    body VARCHAR(1000) NOT NULL,
    likes INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_article_comments ON article_comments (article_id, created_at);

CREATE TABLE comment_likes (
    comment_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    PRIMARY KEY (comment_id, account_id)
);
