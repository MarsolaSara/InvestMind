package com.investmind;

import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("oracle-test")
@EnabledIfEnvironmentVariable(
        named = "RUN_ORACLE_TESTS",
        matches = "true"
)
class OracleMigrationApplicationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ContaFinanceiraRepository contaRepository;

    @Autowired
    private ParcelaCartaoRepository parcelaRepository;

    @Test
    void flywayMigrationsAndJpaMappingsAreValid() {
        Long migrationsAplicadas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" "
                        + "WHERE \"success\" = 1",
                Long.class
        );

        Long perguntasAtivas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM perguntas WHERE ativa = TRUE",
                Long.class
        );

        Long alternativas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM alternativas",
                Long.class
        );

        Long tabelaContas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tables "
                        + "WHERE table_name = 'CONTAS_FINANCEIRAS'",
                Long.class
        );

        Long tabelaTransferencias = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tables "
                        + "WHERE table_name = 'TRANSFERENCIAS_FINANCEIRAS'",
                Long.class
        );

        Long tabelaRecorrencias = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tables "
                        + "WHERE table_name = 'RECORRENCIAS_FINANCEIRAS'",
                Long.class
        );

        Long tabelasCartao = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tables WHERE table_name IN ("
                        + "'CARTOES_CREDITO', 'FATURAS_CARTAO', "
                        + "'COMPRAS_CARTAO', 'PARCELAS_CARTAO')",
                Long.class
        );

        Long tabelaPagamentosFatura = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tables "
                        + "WHERE table_name = 'PAGAMENTOS_FATURA'",
                Long.class
        );

        Long tabelaOrcamentos = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tables "
                        + "WHERE table_name = 'ORCAMENTOS_MENSAIS'",
                Long.class
        );

        Long colunasIntegracaoInvestimentos = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tab_columns WHERE "
                        + "(table_name = 'MOVIMENTACOES' "
                        + "AND column_name = 'CONTA_ID') OR "
                        + "(table_name = 'LANCAMENTOS_FINANCEIROS' "
                        + "AND column_name = 'MOVIMENTACAO_ID')",
                Long.class
        );

        Long colunasSegurancaUsuario = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tab_columns WHERE "
                        + "table_name = 'USUARIOS' AND column_name IN ("
                        + "'DATA_ATUALIZACAO', 'DATA_EXCLUSAO', "
                        + "'VERSAO_TOKEN')",
                Long.class
        );

        Long indiceEmailNormalizado = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_indexes WHERE "
                        + "index_name = 'UK_USUARIOS_EMAIL_NORMALIZADO'",
                Long.class
        );

        Long restricaoRecuperacaoSenha = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_constraints WHERE "
                        + "constraint_name = 'CK_CODIGO_TIPO' AND "
                        + "search_condition_vc LIKE '%RECUPERACAO_SENHA%'",
                Long.class
        );

        assertEquals(10L, migrationsAplicadas);
        assertEquals(10L, perguntasAtivas);
        assertEquals(30L, alternativas);
        assertEquals(1L, tabelaContas);
        assertEquals(1L, tabelaTransferencias);
        assertEquals(1L, tabelaRecorrencias);
        assertEquals(4L, tabelasCartao);
        assertEquals(1L, tabelaPagamentosFatura);
        assertEquals(1L, tabelaOrcamentos);
        assertEquals(2L, colunasIntegracaoInvestimentos);
        assertEquals(3L, colunasSegurancaUsuario);
        assertEquals(1L, indiceEmailNormalizado);
        assertEquals(1L, restricaoRecuperacaoSenha);

        assertTrue(
                contaRepository
                        .findByUsuarioIdAndAtivaTrueAndIncluirPatrimonioTrueOrderByNomeAsc(
                                -1L
                        )
                        .isEmpty()
        );
        BigDecimal dividaPatrimonial = parcelaRepository
                .somarDividaPatrimonialDoUsuario(
                        -1L,
                        StatusParcelaCartao.PENDENTE,
                        List.of(
                                StatusFaturaCartao.ABERTA,
                                StatusFaturaCartao.FECHADA
                        )
                );
        assertEquals(0, dividaPatrimonial.compareTo(BigDecimal.ZERO));
    }
}
