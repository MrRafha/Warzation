-- Etapa A5, parte 5c1: classe do jogador (Docs/01, seção 5.6, página Sınıf Sistemi).
ALTER TABLE world_players ADD COLUMN player_class VARCHAR(20);
ALTER TABLE world_players ADD COLUMN class_chosen_at TIMESTAMP WITH TIME ZONE;
