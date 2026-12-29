CREATE INDEX idx_usuarios_ativo_id
    ON usuarios (ativo, id);

CREATE INDEX idx_faturas_fechamento
    ON faturas_cartao (status, data_fechamento, id);

CREATE INDEX idx_orcamentos_comp_ativos
    ON orcamentos_mensais (ano, mes, ativo, id);

CREATE INDEX idx_metas_pendentes_id
    ON metas_financeiras (concluida, id, usuario_id);

CREATE INDEX idx_lanc_usr_status_data
    ON lancamentos_financeiros (
        usuario_id,
        status,
        data_lancamento,
        tipo,
        categoria
    );

CREATE INDEX idx_parcelas_cartao_venc
    ON parcelas_cartao (
        cartao_id,
        data_vencimento,
        status,
        compra_id
    );
