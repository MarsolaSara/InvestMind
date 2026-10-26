ALTER TABLE investimentos ADD (
    ativo BOOLEAN DEFAULT TRUE NOT NULL,
    data_criacao TIMESTAMP(6) DEFAULT SYSTIMESTAMP NOT NULL,
    data_atualizacao TIMESTAMP(6) DEFAULT SYSTIMESTAMP NOT NULL,
    data_exclusao TIMESTAMP(6)
);

ALTER TABLE investimentos
    DROP CONSTRAINT uk_investimento_usuario_ticker;

CREATE UNIQUE INDEX uk_investimento_ativo_ticker
    ON investimentos (
        CASE WHEN ativo = TRUE THEN usuario_id END,
        CASE WHEN ativo = TRUE THEN ticker END
    );

CREATE INDEX idx_investimentos_usuario_ativo
    ON investimentos (usuario_id, ativo);

ALTER TABLE movimentacoes ADD (
    version NUMBER(19, 0) DEFAULT 0 NOT NULL,
    conta_id NUMBER(19, 0),
    data_criacao TIMESTAMP(6) DEFAULT SYSTIMESTAMP NOT NULL
);

INSERT INTO contas_financeiras (
    usuario_id,
    nome,
    tipo,
    saldo_inicial,
    data_saldo_inicial,
    ativa,
    incluir_patrimonio,
    data_criacao,
    data_atualizacao
)
SELECT
    i.usuario_id,
    'Conta principal',
    'CORRENTE',
    0,
    TRUNC(MIN(CAST(m.data_movimentacao AS DATE))),
    TRUE,
    TRUE,
    SYSTIMESTAMP,
    SYSTIMESTAMP
FROM movimentacoes m
JOIN investimentos i ON i.id = m.investimento_id
WHERE NOT EXISTS (
    SELECT 1
    FROM contas_financeiras c
    WHERE c.usuario_id = i.usuario_id
)
GROUP BY i.usuario_id;

UPDATE movimentacoes m
SET m.conta_id = (
    SELECT COALESCE(
        MIN(CASE WHEN c.ativa = TRUE THEN c.id END),
        MIN(c.id)
    )
    FROM contas_financeiras c
    JOIN investimentos i ON i.usuario_id = c.usuario_id
    WHERE i.id = m.investimento_id
);

ALTER TABLE movimentacoes MODIFY (conta_id NOT NULL);

ALTER TABLE movimentacoes
    ADD CONSTRAINT fk_movimentacao_conta
        FOREIGN KEY (conta_id) REFERENCES contas_financeiras (id);

CREATE INDEX idx_movimentacoes_conta_data
    ON movimentacoes (conta_id, data_movimentacao);

UPDATE contas_financeiras c
SET c.data_saldo_inicial = LEAST(
    c.data_saldo_inicial,
    (
        SELECT MIN(CAST(m.data_movimentacao AS DATE))
        FROM movimentacoes m
        WHERE m.conta_id = c.id
    )
)
WHERE EXISTS (
    SELECT 1
    FROM movimentacoes m
    WHERE m.conta_id = c.id
      AND CAST(m.data_movimentacao AS DATE) < c.data_saldo_inicial
);

ALTER TABLE movimentacoes MODIFY (
    lucro_realizado NUMBER(21, 4)
);

ALTER TABLE lancamentos_financeiros ADD (
    movimentacao_id NUMBER(19, 0)
);

ALTER TABLE lancamentos_financeiros
    ADD CONSTRAINT fk_lancamento_movimentacao
        FOREIGN KEY (movimentacao_id) REFERENCES movimentacoes (id);

CREATE UNIQUE INDEX uk_lancamento_movimentacao
    ON lancamentos_financeiros (movimentacao_id);

INSERT INTO lancamentos_financeiros (
    version,
    usuario_id,
    conta_id,
    movimentacao_id,
    tipo,
    categoria,
    status,
    origem,
    referencia_externa,
    descricao,
    valor,
    data_lancamento,
    data_criacao,
    data_atualizacao
)
SELECT
    0,
    i.usuario_id,
    m.conta_id,
    m.id,
    CASE m.tipo
        WHEN 'COMPRA' THEN 'INVESTIMENTO'
        ELSE 'RESGATE'
    END,
    NULL,
    'EFETIVADO',
    'INVESTIMENTO',
    'INVESTIMENTO:' || m.id || ':' || m.tipo,
    CASE m.tipo
        WHEN 'COMPRA' THEN 'Compra de ' || i.ticker
        ELSE 'Venda de ' || i.ticker
    END,
    CASE
        WHEN ROUND(m.quantidade * m.preco_unitario, 2) > 0
            THEN ROUND(m.quantidade * m.preco_unitario, 2)
        ELSE 0.01
    END,
    CAST(m.data_movimentacao AS DATE),
    m.data_movimentacao,
    m.data_movimentacao
FROM movimentacoes m
JOIN investimentos i ON i.id = m.investimento_id;
