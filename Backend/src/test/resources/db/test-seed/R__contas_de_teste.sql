-- Só nos testes automatizados (application-test.yml): as contas jogador-1..3 e uma
-- sessão para cada, com os tokens "token-de-teste-jogador-N". Em produção não há
-- tokens fixos: o jogador entra com e-mail e senha (POST /api/v1/auth/login).
-- created_at fica no futuro para a conta contar como nova em qualquer relógio de teste
-- (regras de idade da conta, ex.: 14 dias para primeiro-ministro); os testes envelhecem com UPDATE.
INSERT INTO accounts (id, name, email, created_at) VALUES ('jogador-1', 'Jogador 1', 'jogador1@teste.local', TIMESTAMP WITH TIME ZONE '2999-01-01 00:00:00+00');
INSERT INTO accounts (id, name, email, created_at) VALUES ('jogador-2', 'Jogador 2', 'jogador2@teste.local', TIMESTAMP WITH TIME ZONE '2999-01-01 00:00:00+00');
INSERT INTO accounts (id, name, email, created_at) VALUES ('jogador-3', 'Jogador 3', 'jogador3@teste.local', TIMESTAMP WITH TIME ZONE '2999-01-01 00:00:00+00');
INSERT INTO account_sessions (token_hash, account_id, created_at, last_used_at, expires_at) VALUES ('4a6573a29736eff3cf04642edc05dafd5f416bcb5fe2ba3d00b376301f7b0e27', 'jogador-1', TIMESTAMP WITH TIME ZONE '2026-01-01 00:00:00+00', TIMESTAMP WITH TIME ZONE '2026-01-01 00:00:00+00', TIMESTAMP WITH TIME ZONE '2999-01-01 00:00:00+00');
INSERT INTO account_sessions (token_hash, account_id, created_at, last_used_at, expires_at) VALUES ('ae3b0077c99b19a6f3616f22970c7b009ac8d5f83e933ad89d16d2fcb1b91592', 'jogador-2', TIMESTAMP WITH TIME ZONE '2026-01-01 00:00:00+00', TIMESTAMP WITH TIME ZONE '2026-01-01 00:00:00+00', TIMESTAMP WITH TIME ZONE '2999-01-01 00:00:00+00');
INSERT INTO account_sessions (token_hash, account_id, created_at, last_used_at, expires_at) VALUES ('60924bdf1ef846f822b253d52ab0045716e268a88a2b833eed42cd918e1b4cd7', 'jogador-3', TIMESTAMP WITH TIME ZONE '2026-01-01 00:00:00+00', TIMESTAMP WITH TIME ZONE '2026-01-01 00:00:00+00', TIMESTAMP WITH TIME ZONE '2999-01-01 00:00:00+00');
