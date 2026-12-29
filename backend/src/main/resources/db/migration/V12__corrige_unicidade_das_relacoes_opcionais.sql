DROP INDEX uk_lancamento_transferencia_tipo;

CREATE UNIQUE INDEX uk_lancamento_transferencia_tipo
    ON lancamentos_financeiros (
        CASE
            WHEN transferencia_id IS NOT NULL THEN transferencia_id
        END,
        CASE
            WHEN transferencia_id IS NOT NULL THEN tipo
        END
    );

DROP INDEX uk_lancamento_recorrencia_data;

CREATE UNIQUE INDEX uk_lancamento_recorrencia_data
    ON lancamentos_financeiros (
        CASE
            WHEN recorrencia_id IS NOT NULL THEN recorrencia_id
        END,
        CASE
            WHEN recorrencia_id IS NOT NULL THEN data_lancamento
        END
    );
