-- Aceite dos Termos e regras (pedido de 09/12/2026): quando e qual versão a
-- conta aceitou. Contas antigas ficam nulas até aceitar.
ALTER TABLE accounts ADD COLUMN terms_accepted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE accounts ADD COLUMN terms_version VARCHAR(20);
