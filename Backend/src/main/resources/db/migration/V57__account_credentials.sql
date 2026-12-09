-- Contas com e-mail e senha (substituem os jogadores de teste com token fixo).
-- Contas antigas ficam sem e-mail até o admin ligar um pelo painel.
ALTER TABLE accounts ADD COLUMN email VARCHAR(254);
ALTER TABLE accounts ADD COLUMN password_hash VARCHAR(100);
ALTER TABLE accounts ADD CONSTRAINT uq_accounts_email UNIQUE (email);

-- Sessões de login: só o hash SHA-256 do token fica no banco.
CREATE TABLE account_sessions (
    token_hash VARCHAR(64) PRIMARY KEY,
    account_id VARCHAR(50) NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    last_used_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX account_sessions_account ON account_sessions (account_id);

-- "Esqueci minha senha": o pedido fica para o admin, que gera uma senha provisória no painel.
CREATE TABLE password_reset_requests (
    id VARCHAR(36) PRIMARY KEY,
    account_id VARCHAR(50) NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
    email VARCHAR(254) NOT NULL,
    requested_at TIMESTAMP WITH TIME ZONE NOT NULL,
    handled_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX password_reset_requests_open ON password_reset_requests (handled_at, requested_at);
