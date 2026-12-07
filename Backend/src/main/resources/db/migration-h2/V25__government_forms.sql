-- Etapa A2, parte 6a: primeiro-ministro, trava da troca de forma e devolução de lei.
ALTER TABLE world_countries ADD COLUMN prime_minister_account_id VARCHAR(50);
ALTER TABLE world_countries ADD COLUMN form_changed_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE bills ADD COLUMN returned_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE world_countries ALTER COLUMN government_form SET DATA TYPE VARCHAR(30);
