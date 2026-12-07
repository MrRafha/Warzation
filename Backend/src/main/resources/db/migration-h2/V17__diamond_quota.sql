-- Portão da Etapa A1: a fábrica de diamante dá 20 diamantes por turno, com
-- cota diária própria por província (Docs/01, seção 5.1).
ALTER TABLE world_provinces ADD COLUMN quota_used_diamante BIGINT NOT NULL DEFAULT 0;
