-- Fábrica do Estado (decisão de 09/12/2026): uma por província, sem dono.
-- O dono passa a ser opcional; nulo quer dizer "do Estado".
ALTER TABLE factories ALTER COLUMN owner_account_id DROP NOT NULL;
