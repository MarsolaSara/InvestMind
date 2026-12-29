package com.investmind;

import com.investmind.entity.CartaoCredito;
import com.investmind.entity.CompraCartao;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.FaturaCartao;
import com.investmind.entity.ParcelaCartao;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.Role;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.CompraCartaoRepository;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.FaturaCartaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.SessaoAcessoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.security.JwtService;
import com.investmind.service.ExportacaoPessoalService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("oracle-test")
@EnabledIfEnvironmentVariable(
        named = "RUN_ORACLE_TESTS",
        matches = "true"
)
class OracleMigrationApplicationTests {

    @DynamicPropertySource
    static void exigirSchemaLocalDescartavel(DynamicPropertyRegistry registry) {
        OracleTestSchemaGuard.configurar(registry, "INV_MIG_");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ContaFinanceiraRepository contaRepository;

    @Autowired
    private CartaoCreditoRepository cartaoRepository;

    @Autowired
    private FaturaCartaoRepository faturaRepository;

    @Autowired
    private CompraCartaoRepository compraRepository;

    @Autowired
    private ParcelaCartaoRepository parcelaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private SessaoAcessoRepository sessaoRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ExportacaoPessoalService exportacaoPessoalService;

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

        Long expressoesIndiceReferencia = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_ind_expressions WHERE "
                        + "index_name = 'UK_LANCAMENTO_REFERENCIA'",
                Long.class
        );

        Long expressoesIndicesRelacoesOpcionais = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_ind_expressions WHERE "
                        + "index_name IN ("
                        + "'UK_LANCAMENTO_TRANSFERENCIA_TIPO', "
                        + "'UK_LANCAMENTO_RECORRENCIA_DATA')",
                Long.class
        );

        Long indicesPerformanceFase3 = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_indexes WHERE index_name IN ("
                        + "'IDX_USUARIOS_ATIVO_ID', "
                        + "'IDX_FATURAS_FECHAMENTO', "
                        + "'IDX_ORCAMENTOS_COMP_ATIVOS', "
                        + "'IDX_METAS_PENDENTES_ID', "
                        + "'IDX_LANC_USR_STATUS_DATA', "
                        + "'IDX_PARCELAS_CARTAO_VENC')",
                Long.class
        );

        Long colunasIdempotenciaInvestimentos = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tab_columns WHERE "
                        + "(table_name = 'MOVIMENTACOES' "
                        + "AND column_name = 'CHAVE_IDEMPOTENCIA') OR "
                        + "(table_name = 'INVESTIMENTOS' "
                        + "AND column_name = 'CHAVE_IDEMPOTENCIA')",
                Long.class
        );

        Long restricoesIdempotenciaInvestimentos = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_constraints WHERE "
                        + "constraint_type = 'U' AND constraint_name IN ("
                        + "'UK_MOV_INVEST_IDEMPOTENCIA', "
                        + "'UK_INVEST_USUARIO_IDEMPOTENCIA', "
                        + "'UK_NOTIFICACAO_REFERENCIA')",
                Long.class
        );

        Long indicesUnicidadeOpcional = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_indexes WHERE index_name IN ("
                        + "'UK_MOV_INVEST_IDEMPOTENCIA', "
                        + "'UK_INVEST_USUARIO_IDEMPOTENCIA', "
                        + "'UK_NOTIFICACAO_REFERENCIA')",
                Long.class
        );

        Long expressoesUnicidadeOpcional = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_ind_expressions WHERE "
                        + "index_name IN ("
                        + "'UK_MOV_INVEST_IDEMPOTENCIA', "
                        + "'UK_INVEST_USUARIO_IDEMPOTENCIA', "
                        + "'UK_NOTIFICACAO_REFERENCIA')",
                Long.class
        );

        Long tabelaConsentimentoAssistente = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tables WHERE "
                        + "table_name = 'CONSENTIMENTOS_IA'",
                Long.class
        );

        Long colunasConsentimentoAssistente = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tab_columns WHERE "
                        + "table_name = 'CONSENTIMENTOS_IA' AND column_name IN ("
                        + "'ID', 'VERSION', 'USUARIO_ID', 'CONSENTIDO', "
                        + "'VERSAO_TERMOS', 'DATA_CONSENTIMENTO', "
                        + "'DATA_REVOGACAO', 'DATA_ATUALIZACAO')",
                Long.class
        );

        Long restricoesConsentimentoAssistente = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_constraints WHERE "
                        + "table_name = 'CONSENTIMENTOS_IA' AND "
                        + "constraint_name IN ('PK_CONSENTIMENTOS_IA', "
                        + "'FK_CONSENT_IA_USUARIO', "
                        + "'UK_CONSENT_IA_USUARIO', 'CK_CONSENT_IA_DATAS')",
                Long.class
        );

        Long tabelaSessoes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tables WHERE table_name = 'SESSOES_ACESSO'",
                Long.class
        );

        Long colunasSessoes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_tab_columns WHERE "
                        + "table_name = 'SESSOES_ACESSO' AND column_name IN ("
                        + "'ID', 'VERSION', 'USUARIO_ID', 'DATA_CRIACAO', "
                        + "'DATA_EXPIRACAO', 'DATA_REVOGACAO', 'IP', 'USER_AGENT')",
                Long.class
        );

        Long restricoesSessoes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_constraints WHERE "
                        + "table_name = 'SESSOES_ACESSO' AND "
                        + "constraint_name IN ('PK_SESSOES_ACESSO', "
                        + "'FK_SESSOES_ACESSO_USUARIO', "
                        + "'CK_SESSOES_ACESSO_EXPIRACAO')",
                Long.class
        );

        Long indiceSessoes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_indexes WHERE "
                        + "index_name = 'IDX_SESSOES_ACESSO_USUARIO_ESTADO'",
                Long.class
        );

        assertEquals(17L, migrationsAplicadas);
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
        assertEquals(2L, expressoesIndiceReferencia);
        assertEquals(4L, expressoesIndicesRelacoesOpcionais);
        assertEquals(6L, indicesPerformanceFase3);
        assertEquals(2L, colunasIdempotenciaInvestimentos);
        assertEquals(0L, restricoesIdempotenciaInvestimentos);
        assertEquals(3L, indicesUnicidadeOpcional);
        assertEquals(6L, expressoesUnicidadeOpcional);
        assertEquals(1L, tabelaConsentimentoAssistente);
        assertEquals(8L, colunasConsentimentoAssistente);
        assertEquals(4L, restricoesConsentimentoAssistente);
        assertEquals(1L, tabelaSessoes);
        assertEquals(8L, colunasSessoes);
        assertEquals(3L, restricoesSessoes);
        assertEquals(1L, indiceSessoes);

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

    @Test
    @Transactional
    void sessaoOracleAutenticaEDeixaDeAutenticarAposLogout() throws Exception {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário de teste Oracle");
        usuario.setEmail("oracle-" + UUID.randomUUID() + "@example.test");
        usuario.setSenha("hash-de-teste-sem-login");
        usuario.setAtivo(true);
        usuario.setEmailVerificado(true);
        usuario.setRole(Role.USER);
        usuario = usuarioRepository.saveAndFlush(usuario);

        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(usuario);
        conta.setNome("Conta de teste Oracle");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal("10.25"));
        conta.setDataSaldoInicial(LocalDate.of(2026, 12, 1));
        contaRepository.saveAndFlush(conta);

        String token = jwtService.gerarToken(usuario, "192.0.2.10", "Teste Oracle");
        String id = jwtService.validarEExtrair(token).orElseThrow().sessaoId();
        mockMvc.perform(get("/api/auth/sessoes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessoes.length()").value(1))
                .andExpect(jsonPath("$.sessoes[0].id").value(id))
                .andExpect(jsonPath("$.sessoes[0].atual").value(true));

        ByteArrayOutputStream arquivo = new ByteArrayOutputStream();
        exportacaoPessoalService.escrever(usuario.getId(), arquivo);
        String json = arquivo.toString(StandardCharsets.UTF_8);
        assertTrue(json.contains(usuario.getEmail()));
        assertTrue(json.contains("\"sessoesAcesso\""));
        assertTrue(json.contains("\"saldoInicial\":\"10.25\""));
        assertTrue(json.endsWith(",\"exportacaoConcluida\":true}"));
        assertFalse(json.contains("hash-de-teste-sem-login"));
        assertFalse(json.contains(token));

        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        assertFalse(sessaoRepository
                .existsByIdAndUsuarioIdAndDataRevogacaoIsNullAndDataExpiracaoAfter(
                        id, usuario.getId(), java.time.LocalDateTime.now()
                ));
        mockMvc.perform(get("/api/auth/sessoes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void resumoDeFaturasNoOracleExcluiCanceladasPagasEOutroTitular() throws Exception {
        Usuario titular = usuarioParaFaturas();
        Usuario outro = usuarioParaFaturas();
        CartaoCredito cartao = cartao(titular);
        CartaoCredito cartaoAlheio = cartao(outro);

        FaturaCartao aberta = fatura(cartao, 1, false, false);
        FaturaCartao fechada = fatura(cartao, 2, true, false);
        FaturaCartao paga = fatura(cartao, 3, true, true);
        FaturaCartao alheia = fatura(cartaoAlheio, 1, false, false);
        parcela(cartao, aberta, "100.00", false);
        parcela(cartao, aberta, "50.00", true);
        parcela(cartao, fechada, "25.50", false);
        parcela(cartao, paga, "300.00", false);
        parcela(cartaoAlheio, alheia, "700.00", false);

        mockMvc.perform(get("/api/faturas-cartao/resumo")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtService.gerarToken(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidade").value(2))
                .andExpect(jsonPath("$.valorTotal").value(125.50));
        mockMvc.perform(get("/api/faturas-cartao/resumo")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtService.gerarToken(outro)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidade").value(1))
                .andExpect(jsonPath("$.valorTotal").value(700.00));
        mockMvc.perform(get("/api/faturas-cartao/resumo"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/faturas-cartao")
                        .param("pagina", "0")
                        .param("tamanho", "1")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtService.gerarToken(titular)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Has-Next", "true"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    private Usuario usuarioParaFaturas() {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário sintético Oracle");
        usuario.setEmail("faturas-" + UUID.randomUUID() + "@example.test");
        usuario.setSenha("hash-de-teste-sem-login");
        usuario.setAtivo(true);
        usuario.setEmailVerificado(true);
        usuario.setRole(Role.USER);
        return usuarioRepository.saveAndFlush(usuario);
    }

    private CartaoCredito cartao(Usuario usuario) {
        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(usuario);
        cartao.setNome("Cartão sintético Oracle");
        cartao.setLimiteTotal(new BigDecimal("1000.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(17);
        return cartaoRepository.saveAndFlush(cartao);
    }

    private FaturaCartao fatura(CartaoCredito cartao, int mes,
                               boolean fechada, boolean paga) {
        FaturaCartao fatura = new FaturaCartao();
        fatura.setCartao(cartao);
        fatura.setAno(2026);
        fatura.setMes(mes);
        fatura.setDataFechamento(LocalDate.of(2026, mes, 10));
        fatura.setDataVencimento(LocalDate.of(2026, mes, 17));
        if (fechada) fatura.fechar();
        if (paga) fatura.marcarPaga();
        return faturaRepository.saveAndFlush(fatura);
    }

    private void parcela(CartaoCredito cartao, FaturaCartao fatura,
                         String valor, boolean cancelada) {
        CompraCartao compra = new CompraCartao();
        compra.setCartao(cartao);
        compra.setDescricao("Compra sintética Oracle");
        compra.setCategoria(CategoriaFinanceira.ALIMENTACAO);
        compra.setValorTotal(new BigDecimal(valor));
        compra.setDataCompra(LocalDate.of(2026, 1, 2));
        compra.setQuantidadeParcelas(1);
        compra = compraRepository.saveAndFlush(compra);

        ParcelaCartao parcela = new ParcelaCartao();
        parcela.setCartao(cartao);
        parcela.setCompra(compra);
        parcela.setFatura(fatura);
        parcela.setNumeroParcela(1);
        parcela.setTotalParcelas(1);
        parcela.setValor(new BigDecimal(valor));
        parcela.setDataVencimento(fatura.getDataVencimento());
        if (cancelada) parcela.cancelar();
        parcelaRepository.saveAndFlush(parcela);
    }
}
