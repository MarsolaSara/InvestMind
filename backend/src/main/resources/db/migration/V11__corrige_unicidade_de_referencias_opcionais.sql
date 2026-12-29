DROP INDEX uk_lancamento_referencia;

CREATE UNIQUE INDEX uk_lancamento_referencia
    ON lancamentos_financeiros (
        CASE
            WHEN referencia_externa IS NOT NULL THEN origem
        END,
        CASE
            WHEN referencia_externa IS NOT NULL THEN referencia_externa
        END
    );
