-- Etapa A3, parte 3e: cessar-fogo.
ALTER TABLE wars ADD COLUMN ceasefire_country_id VARCHAR(10);
ALTER TABLE wars ADD COLUMN ceasefire_account_id VARCHAR(50);
ALTER TABLE wars ADD COLUMN ceasefire_at TIMESTAMP WITH TIME ZONE;
