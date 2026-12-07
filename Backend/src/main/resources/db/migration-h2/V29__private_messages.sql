-- Etapa A2, parte 7b: mensagens privadas e mensagem de Estado.
CREATE TABLE private_messages (
    id VARCHAR(36) PRIMARY KEY,
    world_id VARCHAR(36) NOT NULL,
    sender_account_id VARCHAR(50) NOT NULL,
    recipient_account_id VARCHAR(50) NOT NULL,
    state_country_id VARCHAR(10),
    body VARCHAR(1000) NOT NULL,
    sent_at TIMESTAMP WITH TIME ZONE NOT NULL,
    read_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX private_messages_recipient ON private_messages (world_id, recipient_account_id, sent_at);
CREATE INDEX private_messages_sender ON private_messages (world_id, sender_account_id, sent_at);
CREATE INDEX private_messages_state ON private_messages (world_id, state_country_id, sent_at);
