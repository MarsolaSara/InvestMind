ALTER TABLE usuarios ADD (
    data_atualizacao TIMESTAMP(6) DEFAULT SYSTIMESTAMP NOT NULL,
    data_exclusao TIMESTAMP(6),
    versao_token NUMBER(10, 0) DEFAULT 0 NOT NULL
);

ALTER TABLE usuarios ADD CONSTRAINT ck_usuario_versao_token
    CHECK (versao_token >= 0);

UPDATE usuarios
SET email = LOWER(TRIM(email));

ALTER TABLE codigos_verificacao DROP CONSTRAINT ck_codigo_tipo;

ALTER TABLE codigos_verificacao ADD CONSTRAINT ck_codigo_tipo
    CHECK (
        tipo_codigo IN (
            'CONFIRMACAO_EMAIL',
            'LOGIN_2FA',
            'RECUPERACAO_SENHA'
        )
    );
