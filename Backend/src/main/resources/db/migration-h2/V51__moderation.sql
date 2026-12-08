-- Painel do admin, parte 3 (Docs/06, seção 8.2): conta banida não entra em mundo nenhum.
ALTER TABLE accounts ADD COLUMN banned_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE accounts ADD COLUMN ban_reason VARCHAR(200);
