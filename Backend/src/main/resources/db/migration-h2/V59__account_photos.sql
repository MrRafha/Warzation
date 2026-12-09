-- Foto do jogador (pedido de 09/12/2026): uma por conta, trocada no máximo a
-- cada 2 dias. A imagem chega já reduzida pelo navegador.
CREATE TABLE account_photos (
    account_id VARCHAR(50) PRIMARY KEY REFERENCES accounts (id) ON DELETE CASCADE,
    content_type VARCHAR(20) NOT NULL,
    data VARBINARY(2000000) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
