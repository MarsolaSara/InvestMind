CREATE TABLE sessoes_acesso (
    id VARCHAR2(36 CHAR) NOT NULL,
    version NUMBER(19, 0) DEFAULT 0 NOT NULL,
    usuario_id NUMBER(19, 0) NOT NULL,
    data_criacao TIMESTAMP(6) NOT NULL,
    data_expiracao TIMESTAMP(6) NOT NULL,
    data_revogacao TIMESTAMP(6),
    ip VARCHAR2(100 CHAR),
    user_agent VARCHAR2(500 CHAR),
    CONSTRAINT pk_sessoes_acesso PRIMARY KEY (id),
    CONSTRAINT fk_sessoes_acesso_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT ck_sessoes_acesso_expiracao
        CHECK (data_expiracao > data_criacao)
);

CREATE INDEX idx_sessoes_acesso_usuario_estado
    ON sessoes_acesso (usuario_id, data_revogacao, data_expiracao, data_criacao);
