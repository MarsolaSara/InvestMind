ALTER TABLE movimentacoes DROP CONSTRAINT uk_mov_invest_idempotencia;

ALTER TABLE investimentos DROP CONSTRAINT uk_invest_usuario_idempotencia;

ALTER TABLE notificacoes DROP CONSTRAINT uk_notificacao_referencia;

CREATE UNIQUE INDEX uk_mov_invest_idempotencia
    ON movimentacoes (
        CASE
            WHEN chave_idempotencia IS NOT NULL THEN investimento_id
        END,
        CASE
            WHEN chave_idempotencia IS NOT NULL THEN chave_idempotencia
        END
    );

CREATE UNIQUE INDEX uk_invest_usuario_idempotencia
    ON investimentos (
        CASE
            WHEN chave_idempotencia IS NOT NULL THEN usuario_id
        END,
        CASE
            WHEN chave_idempotencia IS NOT NULL THEN chave_idempotencia
        END
    );

CREATE UNIQUE INDEX uk_notificacao_referencia
    ON notificacoes (
        CASE
            WHEN codigo_referencia IS NOT NULL THEN usuario_id
        END,
        CASE
            WHEN codigo_referencia IS NOT NULL THEN codigo_referencia
        END
    );
