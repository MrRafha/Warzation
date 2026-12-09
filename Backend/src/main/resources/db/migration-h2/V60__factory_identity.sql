-- Fábrica com nome, ícone e experiência (pedido de 09/12/2026).
-- A fábrica ganha XP com o trabalho; subir de nível pede diamantes e XP.
-- Sem nome, a tela mostra o nome automático ("Fábrica de couro em Teresina").
ALTER TABLE factories ADD COLUMN xp BIGINT NOT NULL DEFAULT 0;
ALTER TABLE factories ADD COLUMN name VARCHAR(40);
ALTER TABLE factories ADD COLUMN icon_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE factory_icons (
    factory_id VARCHAR(36) PRIMARY KEY REFERENCES factories (id) ON DELETE CASCADE,
    content_type VARCHAR(20) NOT NULL,
    data VARBINARY(3000000) NOT NULL
);
