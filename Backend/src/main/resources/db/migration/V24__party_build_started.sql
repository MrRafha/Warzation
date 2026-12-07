-- Etapa A2, parte 5b: início da obra do partido, para a tela mostrar o progresso.
ALTER TABLE parties ADD COLUMN build_started_at TIMESTAMP WITH TIME ZONE;
