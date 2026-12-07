-- Etapa A2, parte 4c: prédios de partido, manutenção e mudança de sede (Docs/01, seção 8.2).
ALTER TABLE parties ADD COLUMN building_sede_formacao INTEGER NOT NULL DEFAULT 0;
ALTER TABLE parties ADD COLUMN building_quartel_general INTEGER NOT NULL DEFAULT 0;
ALTER TABLE parties ADD COLUMN building_agencia_viagens INTEGER NOT NULL DEFAULT 0;
ALTER TABLE parties ADD COLUMN building_assessoria_imprensa INTEGER NOT NULL DEFAULT 0;

-- Uma obra por vez: o prédio sobe um nível em build_ends_at, aplicado na leitura.
ALTER TABLE parties ADD COLUMN build_type VARCHAR(30);
ALTER TABLE parties ADD COLUMN build_ends_at TIMESTAMP WITH TIME ZONE;

-- Total investido em prédios (base da manutenção) e a dívida de manutenção.
ALTER TABLE parties ADD COLUMN invested BIGINT NOT NULL DEFAULT 0;
ALTER TABLE parties ADD COLUMN maintenance_debt BIGINT NOT NULL DEFAULT 0;

-- Última mudança de sede, para o intervalo mínimo.
ALTER TABLE parties ADD COLUMN hq_moved_at TIMESTAMP WITH TIME ZONE;
