package com.investmind.service;

import com.investmind.dto.CompraCartaoCadastroDTO;
import com.investmind.dto.CompraCartaoResponseDTO;
import com.investmind.dto.LancamentoFinanceiroCadastroDTO;
import com.investmind.dto.OrcamentoMensalCadastroDTO;
import com.investmind.dto.OrcamentoMensalResponseDTO;
import com.investmind.dto.PagamentoFaturaCadastroDTO;
import com.investmind.dto.PagamentoFaturaResponseDTO;
import com.investmind.dto.ResumoFinanceiroMensalDTO;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Serviços e agregações reais no H2, sem transação externa nem dados no produto.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-despesa-cartao-ciclo;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DespesaCartaoCicloCompletoIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private CartaoCreditoRepository cartaoRepository;
    @Autowired private FaturaCartaoRepository faturaRepository;
    @Autowired private ParcelaCartaoRepository parcelaRepository;
    @Autowired private CompraCartaoService compraService;
    @Autowired private LancamentoFinanceiroService lancamentoService;
    @Autowired private PagamentoFaturaService pagamentoService;
    @Autowired private OrcamentoMensalService orcamentoService;
    @Autowired private ContaFinanceiraService contaService;
    @Autowired private CarteiraService carteiraService;
    @Autowired private CartaoCreditoService cartaoService;

    @Test
    void parcelaPagaContinuaComoDespesaEEstornoNaoDuplicaCompetencia() {
        Usuario titular = usuario();
        ContaFinanceira conta = conta(titular);
        CartaoCredito cartao = cartao(titular, conta);
        Long orcamentoId = orcamento(titular);

        CompraCartaoResponseDTO ativa = compra(titular, cartao, "50.01", 8);
        CompraCartaoResponseDTO cancelada = compra(titular, cartao, "25.00", 9);
        compraService.cancelar(titular.getEmail(), cancelada.id());
        despesaManual(titular, conta);
        Long faturaId = ativa.parcelas().getFirst().faturaId();

        assertEquals(StatusParcelaCartao.PENDENTE, statusParcela(ativa.id()));
        assertEquals(StatusParcelaCartao.CANCELADA, statusParcela(cancelada.id()));
        assertConsumoMensal(titular, orcamentoId);
        assertEquals(new BigDecimal("990.00"), contaService.calcularSaldoAtual(conta));
        assertPatrimonio(titular, "50.01");
        assertEquals(new BigDecimal("50.01"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));

        PagamentoFaturaCadastroDTO pedido = new PagamentoFaturaCadastroDTO();
        pedido.setContaId(conta.getId());
        pedido.setDataPagamento(LocalDate.of(2026, 1, 21));
        PagamentoFaturaResponseDTO pagamento = pagamentoService.pagar(
                titular.getEmail(), faturaId, pedido);

        assertEquals(new BigDecimal("50.01"), pagamento.valor());
        assertEquals(StatusFaturaCartao.PAGA,
                faturaRepository.findById(faturaId).orElseThrow().getStatus());
        assertEquals(StatusParcelaCartao.PAGA, statusParcela(ativa.id()));
        assertEquals(StatusParcelaCartao.CANCELADA, statusParcela(cancelada.id()));
        assertConsumoMensal(titular, orcamentoId);
        assertEquals(new BigDecimal("939.99"), contaService.calcularSaldoAtual(conta));
        assertPatrimonio(titular, "0.00");
        assertEquals(new BigDecimal("0.00"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));

        pagamentoService.cancelar(titular.getEmail(), pagamento.id());

        assertEquals(StatusFaturaCartao.FECHADA,
                faturaRepository.findById(faturaId).orElseThrow().getStatus());
        assertEquals(StatusParcelaCartao.PENDENTE, statusParcela(ativa.id()));
        assertEquals(StatusParcelaCartao.CANCELADA, statusParcela(cancelada.id()));
        assertConsumoMensal(titular, orcamentoId);
        assertEquals(new BigDecimal("990.00"), contaService.calcularSaldoAtual(conta));
        assertPatrimonio(titular, "50.01");
        assertEquals(new BigDecimal("50.01"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));
    }

    private void assertConsumoMensal(Usuario titular, Long orcamentoId) {
        ResumoFinanceiroMensalDTO resumo = lancamentoService.resumoMensal(
                titular.getEmail(), 2026, 1);
        assertEquals(new BigDecimal("60.01"), resumo.getDespesas());
        assertEquals(new BigDecimal("-60.01"), resumo.getSaldoLivre());
        assertEquals(new BigDecimal("60.01"), lancamentoService
                .gastosPorCategoria(titular.getEmail(), 2026, 1).stream()
                .filter(gasto -> gasto.getCategoria() == CategoriaFinanceira.EDUCACAO)
                .findFirst().orElseThrow().getValor());
        OrcamentoMensalResponseDTO orcamento = orcamentoService.buscar(
                titular.getEmail(), orcamentoId);
        assertEquals(new BigDecimal("60.01"), orcamento.valorConsumido());
        assertEquals(StatusOrcamentoMensal.DENTRO_DO_LIMITE, orcamento.status());
        assertEquals(orcamento.valorConsumido(), orcamentoService.listar(
                titular.getEmail(), 2026, 1).getFirst().valorConsumido());
    }

    private void assertPatrimonio(Usuario titular, String faturas) {
        var resumo = carteiraService.calcularResumo(titular.getEmail());
        assertEquals(new BigDecimal(faturas), resumo.getFaturasEmAberto());
        assertEquals(new BigDecimal("939.99"), resumo.getPatrimonioTotal());
    }

    private Usuario usuario() {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail("cartao-ciclo@email.test");
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private ContaFinanceira conta(Usuario titular) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(titular);
        conta.setNome("Conta sintética");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal("1000.00"));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contaRepository.saveAndFlush(conta);
    }

    private CartaoCredito cartao(Usuario titular, ContaFinanceira conta) {
        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(titular);
        cartao.setNome("Cartão sintético");
        cartao.setLimiteTotal(new BigDecimal("500.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(20);
        cartao.setContaPagamentoPadrao(conta);
        return cartaoRepository.saveAndFlush(cartao);
    }

    private Long orcamento(Usuario titular) {
        OrcamentoMensalCadastroDTO dto = new OrcamentoMensalCadastroDTO();
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setAno(2026);
        dto.setMes(1);
        dto.setValorLimite(new BigDecimal("100.00"));
        return orcamentoService.cadastrar(titular.getEmail(), dto).id();
    }

    private CompraCartaoResponseDTO compra(
            Usuario titular, CartaoCredito cartao, String valor, int dia
    ) {
        CompraCartaoCadastroDTO dto = new CompraCartaoCadastroDTO();
        dto.setCartaoId(cartao.getId());
        dto.setDescricao("Compra sintética");
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setValorTotal(new BigDecimal(valor));
        dto.setQuantidadeParcelas(1);
        dto.setDataCompra(LocalDate.of(2026, 1, dia));
        return compraService.cadastrar(titular.getEmail(), dto);
    }

    private void despesaManual(Usuario titular, ContaFinanceira conta) {
        LancamentoFinanceiroCadastroDTO dto = new LancamentoFinanceiroCadastroDTO();
        dto.setContaId(conta.getId());
        dto.setTipo(TipoLancamento.DESPESA);
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setDescricao("Despesa sintética");
        dto.setValor(new BigDecimal("10.00"));
        dto.setDataLancamento(LocalDate.of(2026, 1, 15));
        lancamentoService.cadastrar(titular.getEmail(), dto);
    }

    private StatusParcelaCartao statusParcela(Long compraId) {
        return parcelaRepository.findByCompraIdOrderByNumeroParcela(
                compraId).getFirst().getStatus();
    }
}
