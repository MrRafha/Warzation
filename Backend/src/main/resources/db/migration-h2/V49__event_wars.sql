-- Etapa A5, parte 5e: guerras de evento (Docs/01, seção 9.4). A guerra fica em wars (kind EVENTO);
-- aqui ficam o nome, os nomes dos lados, o multiplicador de XP e o prêmio do lado vencedor.
CREATE TABLE war_events (
    war_id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    attack_label VARCHAR(40) NOT NULL,
    defense_label VARCHAR(40) NOT NULL,
    xp_multiplier INT NOT NULL,
    prize_money BIGINT NOT NULL,
    prize_paid_at TIMESTAMP WITH TIME ZONE
);
