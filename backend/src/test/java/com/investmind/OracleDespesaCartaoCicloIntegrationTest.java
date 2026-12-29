package com.investmind;

import com.investmind.dto.CompraCartaoCadastroDTO;
import com.investmind.dto.CompraCartaoResponseDTO;
import com.investmind.dto.LancamentoFinanceiroCadastroDTO;
import com.investmind.dto.OrcamentoMensalCadastroDTO;
import com.investmind.dto.PagamentoFaturaCadastroDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusOrcamentoMensal;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.FaturaCartaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.service.CartaoCreditoService;
import com.investmind.service.CarteiraService;
import com.investmind.service.CompraCartaoService;
import com.investmind.service.ContaFinanceiraService;
import com.investmind.service.LancamentoFinanceiroService;
import com.investmind.service.OrcamentoMensalService;
import com.investmind.service.PagamentoFaturaService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Commits reais apenas no schema Oracle temporário, removido ao final do ensaio. */
@SpringBootTest
@ActiveProfiles("oracle-test")
@EnabledIfEnvironmentVariable(named = "RUN_ORACLE_TESTS", matches = "true")
class OracleDespesaCartaoCicloIntegrationTest {

    @DynamicPropertySource
    static void exigirSchemaLocalDescartavel(DynamicPropertyRegistry registry) {
        OracleTestSchemaGuard.configurar(registry, "INV_MIG_");
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private ContaFinanceiraRepository contas;
    @Autowired private CartaoCreditoRepository cartoes;
    @Autowired private FaturaCartaoRepository faturas;
    @Autowired private ParcelaCartaoRepository parcelas;
    @Autowired private CompraCartaoService compras;
    @Autowired private LancamentoFinanceiroService lancamentos;
    @Autowired private PagamentoFaturaService pagamentos;
    @Autowired private OrcamentoMensalService orcamentos;
    @Autowired private ContaFinanceiraService saldos;
    @Autowired private CarteiraService carteira;
    @Autowired private CartaoCreditoService limites;

    @Test
    void pagamentoEEstornoNaoDuplicamDespesaNemMudamPatrimonio() {
        Usuario titular = usuario();
        ContaFinanceira conta = conta(titular);
        CartaoCredito cartao = cartao(titular, conta);
        Long orcamentoId = orcamento(titular);

        CompraCartaoResponseDTO ativa = compra(titular, cartao, "50.01", 8);
        CompraCartaoResponseDTO cancelada = compra(titular, cartao, "25.00", 9);
        compras.cancelar(titular.getEmail(), cancelada.id());
        despesaManual(titular, conta);
        Long faturaId = ativa.parcelas().getFirst().faturaId();

        assertEquals(StatusParcelaCartao.PENDENTE, statusParcela(ativa.id()));
        assertEquals(StatusParcelaCartao.CANCELADA, statusParcela(cancelada.id()));
        assertConsumo(titular, orcamentoId);
        assertSaldoPatrimonioELimite(titular, conta, cartao, "990.00", "50.01", "50.01");

        PagamentoFaturaCadastroDTO pedido = new PagamentoFaturaCadastroDTO();
        pedido.setContaId(conta.getId());
        pedido.setDataPagamento(LocalDate.of(2026, 1, 21));
        var pagamento = pagamentos.pagar(titular.getEmail(), faturaId, pedido);

        assertValor("50.01", pagamento.valor());
        assertEquals("EFETIVADO", statusPagamentoPersistido(pagamento.id()));
        assertEquals(StatusFaturaCartao.PAGA, faturas.findById(faturaId).orElseThrow().getStatus());
        assertEquals(StatusParcelaCartao.PAGA, statusParcela(ativa.id()));
        assertEquals(StatusParcelaCartao.CANCELADA, statusParcela(cancelada.id()));
        assertConsumo(titular, orcamentoId);
        assertSaldoPatrimonioELimite(titular, conta, cartao, "939.99", "0.00", "0.00");

        pagamentos.cancelar(titular.getEmail(), pagamento.id());

        assertEquals("CANCELADO", statusPagamentoPersistido(pagamento.id()));
        assertEquals(StatusFaturaCartao.FECHADA, faturas.findById(faturaId).orElseThrow().getStatus());
        assertEquals(StatusParcelaCartao.PENDENTE, statusParcela(ativa.id()));
        assertEquals(StatusParcelaCartao.CANCELADA, statusParcela(cancelada.id()));
        assertConsumo(titular, orcamentoId);
        assertSaldoPatrimonioELimite(titular, conta, cartao, "990.00", "50.01", "50.01");
        assertEquals(0L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamentos_financeiros "
                        + "WHERE pagamento_fatura_id = ? AND status = 'EFETIVADO'",
                Long.class, pagamento.id()));
    }

    private void assertConsumo(Usuario titular, Long orcamentoId) {
        var resumo = lancamentos.resumoMensal(titular.getEmail(), 2026, 1);
        assertValor("60.01", resumo.getDespesas());
        assertValor("-60.01", resumo.getSaldoLivre());
        assertValor("60.01", lancamentos.gastosPorCategoria(titular.getEmail(), 2026, 1)
                .stream().filter(gasto -> gasto.getCategoria() == CategoriaFinanceira.EDUCACAO)
                .findFirst().orElseThrow().getValor());
        var orcamento = orcamentos.buscar(titular.getEmail(), orcamentoId);
        assertValor("60.01", orcamento.valorConsumido());
        assertEquals(StatusOrcamentoMensal.DENTRO_DO_LIMITE, orcamento.status());
        assertValor("60.01", orcamentos.listar(titular.getEmail(), 2026, 1)
                .getFirst().valorConsumido());
    }

    private void assertSaldoPatrimonioELimite(Usuario titular, ContaFinanceira conta,
                                               CartaoCredito cartao, String saldo,
                                               String divida, String limiteUtilizado) {
        assertValor(saldo, saldos.calcularSaldoAtual(conta));
        var resumo = carteira.calcularResumo(titular.getEmail());
        assertValor(divida, resumo.getFaturasEmAberto());
        assertValor("939.99", resumo.getPatrimonioTotal());
        assertValor(limiteUtilizado, limites.calcularLimiteUtilizado(cartao.getId()));
    }

    private void assertValor(String esperado, BigDecimal atual) {
        assertEquals(0, new BigDecimal(esperado).compareTo(atual));
    }

    private String statusPagamentoPersistido(Long pagamentoId) {
        return jdbc.queryForObject("SELECT status FROM pagamentos_fatura WHERE id = ?",
                String.class, pagamentoId);
    }

    private Usuario usuario() {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético Oracle");
        titular.setEmail("cartao-ciclo-" + UUID.randomUUID() + "@example.test");
        titular.setSenha("hash-de-teste-sem-login");
        titular.setAtivo(true);
        titular.setEmailVerificado(true);
        return usuarios.saveAndFlush(titular);
    }

    private ContaFinanceira conta(Usuario titular) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(titular);
        conta.setNome("Conta sintética Oracle");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal("1000.00"));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contas.saveAndFlush(conta);
    }

    private CartaoCredito cartao(Usuario titular, ContaFinanceira conta) {
        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(titular);
        cartao.setNome("Cartão sintético Oracle");
        cartao.setLimiteTotal(new BigDecimal("500.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(20);
        cartao.setContaPagamentoPadrao(conta);
        return cartoes.saveAndFlush(cartao);
    }

    private Long orcamento(Usuario titular) {
        OrcamentoMensalCadastroDTO dto = new OrcamentoMensalCadastroDTO();
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setAno(2026);
        dto.setMes(1);
        dto.setValorLimite(new BigDecimal("100.00"));
        return orcamentos.cadastrar(titular.getEmail(), dto).id();
    }

    private CompraCartaoResponseDTO compra(Usuario titular, CartaoCredito cartao,
                                            String valor, int dia) {
        CompraCartaoCadastroDTO dto = new CompraCartaoCadastroDTO();
        dto.setCartaoId(cartao.getId());
        dto.setDescricao("Compra sintética Oracle");
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setValorTotal(new BigDecimal(valor));
        dto.setQuantidadeParcelas(1);
        dto.setDataCompra(LocalDate.of(2026, 1, dia));
        return compras.cadastrar(titular.getEmail(), dto);
    }

    private void despesaManual(Usuario titular, ContaFinanceira conta) {
        LancamentoFinanceiroCadastroDTO dto = new LancamentoFinanceiroCadastroDTO();
        dto.setContaId(conta.getId());
        dto.setTipo(TipoLancamento.DESPESA);
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setDescricao("Despesa sintética Oracle");
        dto.setValor(new BigDecimal("10.00"));
        dto.setDataLancamento(LocalDate.of(2026, 1, 15));
        lancamentos.cadastrar(titular.getEmail(), dto);
    }

    private StatusParcelaCartao statusParcela(Long compraId) {
        return parcelas.findByCompraIdOrderByNumeroParcela(compraId).getFirst().getStatus();
    }
}
