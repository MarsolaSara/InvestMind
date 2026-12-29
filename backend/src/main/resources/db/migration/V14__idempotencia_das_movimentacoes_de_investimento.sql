ALTER TABLE movimentacoes ADD (
    chave_idempotencia VARCHAR2(64 CHAR)
);

ALTER TABLE movimentacoes ADD CONSTRAINT uk_mov_invest_idempotencia
    UNIQUE (investimento_id, chave_idempotencia);

ALTER TABLE investimentos ADD (
    chave_idempotencia VARCHAR2(64 CHAR)
);

ALTER TABLE investimentos ADD CONSTRAINT uk_invest_usuario_idempotencia
    UNIQUE (usuario_id, chave_idempotencia);
