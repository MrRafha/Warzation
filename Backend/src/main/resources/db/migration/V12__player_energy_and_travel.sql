-- Etapa 1, parte 1: pílulas, viagem e argumento das ações do jogador.
-- O HP continua em hp/hp_updated_at e é calculado na leitura (Docs/01, 4.3).
ALTER TABLE world_players ADD COLUMN pill_used_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE world_players ADD COLUMN travel_to_province_id VARCHAR(50);
ALTER TABLE world_players ADD COLUMN travel_arrives_at TIMESTAMP WITH TIME ZONE;

-- Argumento que define a intenção de uma ação (destino da viagem, quantidade
-- de pílulas): reenviar o mesmo commandId com outro argumento gera 409.
ALTER TABLE world_commands ADD COLUMN argument VARCHAR(60);
