package com.investmind.service;

import tools.jackson.core.JsonGenerator;
import tools.jackson.core.json.JsonFactory;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.UsuarioRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class ExportacaoPessoalService {

    // Colunas permitidas explicitamente: nunca exportar senhas, hashes de códigos,
    // desafios de autenticação, JWTs ou o estado interno das credenciais.
    private static final List<Secao> SECOES = List.of(
            new Secao("usuario", """
                    SELECT id, nome, email, ativo, role, email_verificado,
                           data_cadastro, data_atualizacao, data_exclusao
                    FROM usuarios WHERE id = ? ORDER BY id
                    """),
            new Secao("contasFinanceiras", """
                    SELECT id, nome, tipo, instituicao, saldo_inicial,
                           data_saldo_inicial, ativa, incluir_patrimonio,
                           data_criacao, data_atualizacao, data_exclusao
                    FROM contas_financeiras WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("lancamentosFinanceiros", """
                    SELECT id, conta_id, tipo, categoria, descricao, valor,
                           data_lancamento, status, origem, transferencia_id,
                           recorrencia_id, movimentacao_id, pagamento_fatura_id,
                           data_criacao, data_atualizacao, data_exclusao
                    FROM lancamentos_financeiros WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("transferenciasFinanceiras", """
                    SELECT id, conta_origem_id, conta_destino_id, valor, descricao,
                           data_transferencia, status, data_criacao,
                           data_atualizacao, data_cancelamento
                    FROM transferencias_financeiras WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("recorrenciasFinanceiras", """
                    SELECT id, conta_id, tipo, categoria, descricao, valor,
                           dia_do_mes, data_inicio, data_fim, proxima_data_geracao,
                           ativa, data_criacao, data_atualizacao, data_desativacao
                    FROM recorrencias_financeiras WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("cartoesCredito", """
                    SELECT id, conta_pagamento_padrao_id, nome, instituicao,
                           final_cartao, limite_total, dia_fechamento, dia_vencimento,
                           status, incluir_patrimonio, data_criacao,
                           data_atualizacao, data_desativacao
                    FROM cartoes_credito WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("faturasCartao", """
                    SELECT f.id, f.cartao_id, f.ano, f.mes, f.data_fechamento,
                           f.data_vencimento, f.status, f.data_criacao,
                           f.data_atualizacao, f.data_pagamento
                    FROM faturas_cartao f
                    JOIN cartoes_credito c ON c.id = f.cartao_id
                    WHERE c.usuario_id = ? ORDER BY f.id
                    """),
            new Secao("comprasCartao", """
                    SELECT p.id, p.cartao_id, p.descricao, p.categoria,
                           p.valor_total, p.data_compra, p.quantidade_parcelas,
                           p.status, p.data_criacao, p.data_cancelamento
                    FROM compras_cartao p
                    JOIN cartoes_credito c ON c.id = p.cartao_id
                    WHERE c.usuario_id = ? ORDER BY p.id
                    """),
            new Secao("parcelasCartao", """
                    SELECT p.id, p.compra_id, p.cartao_id, p.fatura_id,
                           p.numero_parcela, p.total_parcelas, p.valor,
                           p.data_vencimento, p.status
                    FROM parcelas_cartao p
                    JOIN cartoes_credito c ON c.id = p.cartao_id
                    WHERE c.usuario_id = ? ORDER BY p.id
                    """),
            new Secao("pagamentosFatura", """
                    SELECT id, fatura_id, conta_id, valor, data_pagamento,
                           status, data_criacao, data_atualizacao, data_cancelamento
                    FROM pagamentos_fatura WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("orcamentosMensais", """
                    SELECT id, categoria, ano, mes, valor_limite, ativo,
                           data_criacao, data_atualizacao, data_exclusao
                    FROM orcamentos_mensais WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("metasFinanceiras", """
                    SELECT id, nome, valor_alvo, valor_atual, data_limite,
                           concluida, data_criacao
                    FROM metas_financeiras WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("investimentos", """
                    SELECT id, ticker, nome, tipo_ativo, quantidade, preco_medio,
                           data_compra, ativo, data_criacao, data_atualizacao,
                           data_exclusao
                    FROM investimentos WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("movimentacoes", """
                    SELECT m.id, m.investimento_id, m.conta_id, m.tipo,
                           m.quantidade, m.preco_unitario, m.data_movimentacao,
                           m.lucro_realizado, m.data_criacao
                    FROM movimentacoes m
                    JOIN investimentos i ON i.id = m.investimento_id
                    WHERE i.usuario_id = ? ORDER BY m.id
                    """),
            new Secao("snapshotsCarteira", """
                    SELECT id, data_snapshot, patrimonio_total, valor_investido,
                           lucro_total, rentabilidade_percentual, data_criacao
                    FROM snapshots_carteira WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("perfilInvestidor", """
                    SELECT id, tipo_perfil, pontuacao, data_calculo
                    FROM perfis_investidor WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("respostasPerfil", """
                    SELECT r.id, r.pergunta_id, p.texto AS pergunta,
                           r.alternativa_id, a.texto AS alternativa, r.data_resposta
                    FROM respostas_usuario r
                    JOIN perguntas p ON p.id = r.pergunta_id
                    JOIN alternativas a ON a.id = r.alternativa_id
                    WHERE r.usuario_id = ? ORDER BY r.id
                    """),
            new Secao("notificacoes", """
                    SELECT id, titulo, mensagem, lida, tipo, data_criacao
                    FROM notificacoes WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("consentimentosIa", """
                    SELECT id, consentido, versao_termos, data_consentimento,
                           data_revogacao, data_atualizacao
                    FROM consentimentos_ia WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("historicoLogin", """
                    SELECT id, resultado, data, ip, user_agent
                    FROM historico_login WHERE usuario_id = ? ORDER BY id
                    """),
            new Secao("sessoesAcesso", """
                    SELECT id, data_criacao, data_expiracao, data_revogacao,
                           ip, user_agent
                    FROM sessoes_acesso WHERE usuario_id = ? ORDER BY data_criacao, id
                    """)
    );
    private static final JsonFactory JSON_FACTORY = new JsonFactory();

    private final JdbcTemplate jdbcTemplate;
    private final UsuarioRepository usuarioRepository;

    public ExportacaoPessoalService(JdbcTemplate jdbcTemplate,
                                   UsuarioRepository usuarioRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(readOnly = true)
    public Long identificarTitular(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email))
                .getId();
    }

    @Transactional(readOnly = true)
    public void escrever(Long usuarioId, OutputStream destino) throws IOException {
        try (JsonGenerator json = JSON_FACTORY.createGenerator(destino)) {
            json.writeStartObject();
            json.writeStringProperty("formato", "investmind-exportacao-pessoal");
            json.writeNumberProperty("versao", 1);
            json.writeStringProperty("geradoEm", Instant.now().toString());
            for (Secao secao : SECOES) {
                json.writeArrayPropertyStart(secao.nome());
                jdbcTemplate.query(secao.sql(), statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setFetchSize(100);
                }, (RowCallbackHandler) resultado -> escreverLinha(json, resultado));
                json.writeEndArray();
            }
            // Última propriedade: o cliente só oferece o arquivo se toda a geração terminou.
            json.writeBooleanProperty("exportacaoConcluida", true);
            json.writeEndObject();
        }
    }

    private void escreverLinha(JsonGenerator json, ResultSet resultado)
            throws SQLException {
        ResultSetMetaData colunas = resultado.getMetaData();
        json.writeStartObject();
        for (int coluna = 1; coluna <= colunas.getColumnCount(); coluna++) {
            json.writeName(camelCase(colunas.getColumnLabel(coluna)));
            switch (colunas.getColumnType(coluna)) {
                case Types.DATE -> {
                    var valor = resultado.getDate(coluna);
                    if (valor == null) json.writeNull();
                    else json.writeString(valor.toLocalDate().toString());
                }
                case Types.TIMESTAMP, Types.TIMESTAMP_WITH_TIMEZONE -> {
                    var valor = resultado.getTimestamp(coluna);
                    if (valor == null) json.writeNull();
                    else json.writeString(valor.toLocalDateTime().toString());
                }
                case Types.BOOLEAN, Types.BIT -> {
                    boolean valor = resultado.getBoolean(coluna);
                    if (resultado.wasNull()) json.writeNull();
                    else json.writeBoolean(valor);
                }
                case Types.NUMERIC, Types.DECIMAL, Types.INTEGER, Types.BIGINT,
                     Types.SMALLINT, Types.TINYINT, Types.FLOAT, Types.DOUBLE -> {
                    var valor = resultado.getBigDecimal(coluna);
                    if (valor == null) json.writeNull();
                    else if (colunas.getScale(coluna) > 0) {
                        json.writeString(valor.toPlainString());
                    } else json.writeNumber(valor);
                }
                case Types.VARCHAR, Types.NVARCHAR, Types.CHAR, Types.NCHAR,
                     Types.LONGVARCHAR -> {
                    String valor = resultado.getString(coluna);
                    if (valor == null) json.writeNull();
                    else json.writeString(valor);
                }
                case Types.OTHER -> {
                    // H2 usa JDBC OTHER para enums; Oracle guarda estes campos como VARCHAR2.
                    if (!colunas.getColumnTypeName(coluna).toUpperCase(Locale.ROOT)
                            .startsWith("ENUM")) {
                        throw new SQLException("Tipo não previsto na exportação pessoal: "
                                + colunas.getColumnLabel(coluna));
                    }
                    String valor = resultado.getString(coluna);
                    if (valor == null) json.writeNull();
                    else json.writeString(valor);
                }
                default -> throw new SQLException("Tipo não previsto na exportação pessoal: "
                        + colunas.getColumnLabel(coluna) + " ("
                        + colunas.getColumnType(coluna) + ")");
            }
        }
        json.writeEndObject();
    }

    private String camelCase(String coluna) {
        String[] partes = coluna.toLowerCase(Locale.ROOT).split("_");
        StringBuilder nome = new StringBuilder(partes[0]);
        for (int indice = 1; indice < partes.length; indice++) {
            nome.append(Character.toUpperCase(partes[indice].charAt(0)))
                    .append(partes[indice].substring(1));
        }
        return nome.toString();
    }

    private record Secao(String nome, String sql) {
    }
}
