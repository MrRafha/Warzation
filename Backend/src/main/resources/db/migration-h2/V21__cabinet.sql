-- Etapa A2, parte 4: gabinete, governadores e carreira acadêmica com aprovação
-- (Docs/01, seções 6, 7.2, 8.6 e 8.10). Ficam em tabelas próprias para que
-- nomear alguém não bloqueie a linha do jogador nem a da província.

-- Um cargo de gabinete por jogador, em qualquer país; um ocupante por cargo.
CREATE TABLE cabinet_members (
    world_id VARCHAR(36) NOT NULL,
    country_id VARCHAR(10) NOT NULL,
    role VARCHAR(30) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    appointed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (world_id, country_id, role),
    CONSTRAINT uq_cabinet_member UNIQUE (world_id, account_id)
);

CREATE TABLE province_governors (
    world_id VARCHAR(36) NOT NULL,
    province_id VARCHAR(50) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    appointed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (world_id, province_id)
);

-- Pedido de carreira acadêmica (um por jogador), aprovado pelo chefe de Estado
-- ou pelo Ministro da Educação do país dono da província.
CREATE TABLE academic_requests (
    world_id VARCHAR(36) NOT NULL,
    account_id VARCHAR(50) NOT NULL,
    province_id VARCHAR(50) NOT NULL,
    requested_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (world_id, account_id)
);

