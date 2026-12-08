-- Painel do admin, parte 4 (Docs/06, seção 8.3): aviso do admin para todos os jogadores do mundo.
ALTER TABLE worlds ADD COLUMN admin_notice VARCHAR(500);
ALTER TABLE worlds ADD COLUMN admin_notice_at TIMESTAMP WITH TIME ZONE;
