package com.investmind.service;

import com.investmind.dto.PagamentoFaturaCadastroDTO;
import com.investmind.dto.PagamentoFaturaResponseDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.CompraCartao;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.FaturaCartao;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.PagamentoFatura;
import com.investmind.entity.ParcelaCartao;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusCompraCartao;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.StatusPagamentoFatura;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoNotificacao;
import com.investmind.exception.PagamentoFaturaInconsistenteException;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.CompraCartaoRepository;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.FaturaCartaoRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.PagamentoFaturaRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// Contexto com mock e create-drop usa banco exclusivo para não interferir
// no H2 em memória dos demais testes de integração em cache.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-pagamento-atomicidade;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PagamentoFaturaAtomicidadeIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private CartaoCreditoRepository cartaoRepository;
    @Autowired private FaturaCartaoRepository faturaRepository;
    @Autowired private CompraCartaoRepository compraRepository;
    @Autowired private ParcelaCartaoRepository parcelaRepository;
    @Autowired private PagamentoFaturaRepository pagamentoRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private ContaFinanceiraService contaService;
    @Autowired private CartaoCreditoService cartaoService;
    @Autowired private PagamentoFaturaService pagamentoService;

    @MockitoBean private NotificacaoService notificacaoService;

    @Test
    void falhaAposMarcarFaturaPagaReverteDebitoPagamentoEParcelas() {
        Usuario titular = usuario("pagamento-rollback@email.test");
        ContaFinanceira conta = conta(titular, "50.00");
        CartaoCredito cartao = cartao(titular, conta);
        FaturaCartao fatura = faturaComParcelas(cartao);

        PagamentoFaturaCadastroDTO pedido = pedido(conta);
        doThrow(new IllegalStateException("Falha sintética após pagamento"))
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));

        assertThrows(IllegalStateException.class,
                () -> pagamentoService.pagar(titular.getEmail(), fatura.getId(), pedido));

        FaturaCartao aposFalha = faturaRepository.findById(fatura.getId()).orElseThrow();
        assertEquals(StatusFaturaCartao.ABERTA, aposFalha.getStatus());
        assertNull(aposFalha.getDataPagamento());
        assertEquals(List.of(StatusParcelaCartao.PENDENTE, StatusParcelaCartao.PENDENTE),
                statusParcelas(fatura));
        assertTrue(pagamentoRepository.findByUsuarioIdOrderByDataPagamentoDescIdDesc(
                titular.getId()).isEmpty());
        assertEquals(0, quantidadeLancamentos(titular));
        assertEquals(0, totalLancado(conta).compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("50.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(new BigDecimal("100.00"), cartaoService.calcularLimiteUtilizado(
                cartao.getId()));

        // Repetição apenas após verificar que não houve pagamento no H2.
        PagamentoFaturaResponseDTO confirmado = pagamentoService.pagar(
                titular.getEmail(), fatura.getId(), pedido
        );

        assertEquals(StatusPagamentoFatura.EFETIVADO, confirmado.status());
        assertEquals(new BigDecimal("100.00"), confirmado.valor());
        assertEquals(StatusFaturaCartao.PAGA,
                faturaRepository.findById(fatura.getId()).orElseThrow().getStatus());
        assertEquals(List.of(StatusParcelaCartao.PAGA, StatusParcelaCartao.PAGA),
                statusParcelas(fatura));
        assertEquals(1, pagamentoRepository.findByUsuarioIdOrderByDataPagamentoDescIdDesc(
                titular.getId()).size());
        assertEquals(1, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("100.00"), totalLancado(conta));
        assertEquals(new BigDecimal("-50.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(0, cartaoService.calcularLimiteUtilizado(
                cartao.getId()).compareTo(BigDecimal.ZERO));
        verify(notificacaoService, times(2)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA)
        );
    }

    @Test
    void falhaNoAlertaDoEstornoPreservaPagamentoFaturaParcelasEDebito() {
        Usuario titular = usuario("estorno-pagamento-rollback@email.test");
        ContaFinanceira conta = conta(titular, "-1.00");
        CartaoCredito cartao = cartao(titular, conta);
        FaturaCartao fatura = faturaComParcelas(cartao);
        PagamentoFaturaResponseDTO confirmado = pagamentoService.pagar(
                titular.getEmail(), fatura.getId(), pedido(conta)
        );
        Long pagamentoId = confirmado.id();
        Long lancamentoId = lancamentoRepository.findByPagamentoFaturaIdAndStatusNot(
                pagamentoId, StatusLancamento.CANCELADO).orElseThrow().getId();
        assertEquals(new BigDecimal("-101.00"), contaService.calcularSaldoAtual(conta));
        clearInvocations(notificacaoService);

        doThrow(new IllegalStateException("Falha sintética após estorno de fatura"))
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));

        assertThrows(IllegalStateException.class,
                () -> pagamentoService.cancelar(titular.getEmail(), pagamentoId));

        PagamentoFatura pagamento = pagamentoRepository.findByIdAndUsuarioId(
                pagamentoId, titular.getId()).orElseThrow();
        assertEquals(StatusPagamentoFatura.EFETIVADO, pagamento.getStatus());
        assertNull(pagamento.getDataCancelamento());
        FaturaCartao aposFalha = faturaRepository.findById(fatura.getId()).orElseThrow();
        assertEquals(StatusFaturaCartao.PAGA, aposFalha.getStatus());
        assertNotNull(aposFalha.getDataPagamento());
        assertEquals(List.of(StatusParcelaCartao.PAGA, StatusParcelaCartao.PAGA),
                statusParcelas(fatura));
        LancamentoFinanceiro lancamento = lancamentoRepository.findByIdAndUsuarioId(
                lancamentoId, titular.getId()).orElseThrow();
        assertEquals(StatusLancamento.EFETIVADO, lancamento.getStatus());
        assertNull(lancamento.getDataExclusao());
        assertEquals(1, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("100.00"), totalLancado(conta));
        assertEquals(new BigDecimal("-101.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(0, cartaoService.calcularLimiteUtilizado(
                cartao.getId()).compareTo(BigDecimal.ZERO));

        // A conferência confirmou que o estorno anterior não foi gravado no H2.
        pagamentoService.cancelar(titular.getEmail(), pagamentoId);

        pagamento = pagamentoRepository.findByIdAndUsuarioId(
                pagamentoId, titular.getId()).orElseThrow();
        assertEquals(StatusPagamentoFatura.CANCELADO, pagamento.getStatus());
        assertNotNull(pagamento.getDataCancelamento());
        FaturaCartao reaberta = faturaRepository.findById(fatura.getId()).orElseThrow();
        assertEquals(StatusFaturaCartao.FECHADA, reaberta.getStatus());
        assertNull(reaberta.getDataPagamento());
        assertEquals(List.of(StatusParcelaCartao.PENDENTE, StatusParcelaCartao.PENDENTE),
                statusParcelas(fatura));
        lancamento = lancamentoRepository.findByIdAndUsuarioId(
                lancamentoId, titular.getId()).orElseThrow();
        assertEquals(StatusLancamento.CANCELADO, lancamento.getStatus());
        assertNotNull(lancamento.getDataExclusao());
        assertEquals(0, quantidadeLancamentos(titular));
        assertEquals(0, totalLancado(conta).compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("-1.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(new BigDecimal("100.00"), cartaoService.calcularLimiteUtilizado(
                cartao.getId()));
        verify(notificacaoService, times(2)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA)
        );
    }

    @Test
    void estornoRecusaDebitoDeValorDivergenteSemReabrirFaturaNoH2() {
        Usuario titular = usuario("pagamento-inconsistente@email.test");
        ContaFinanceira conta = conta(titular, "50.00");
        CartaoCredito cartao = cartao(titular, conta);
        FaturaCartao fatura = faturaComParcelas(cartao);
        PagamentoFaturaResponseDTO confirmado = pagamentoService.pagar(
                titular.getEmail(), fatura.getId(), pedido(conta)
        );
        LancamentoFinanceiro debito = lancamentoRepository
                .findByPagamentoFaturaIdAndStatusNot(
                        confirmado.id(), StatusLancamento.CANCELADO
                ).orElseThrow();
        // Apenas H2 descartável: simula um débito histórico incoerente.
        debito.setValor(new BigDecimal("99.00"));
        lancamentoRepository.saveAndFlush(debito);
        BigDecimal saldoAntes = contaService.calcularSaldoAtual(conta);

        assertThrows(PagamentoFaturaInconsistenteException.class,
                () -> pagamentoService.cancelar(titular.getEmail(), confirmado.id()));

        PagamentoFatura persistido = pagamentoRepository.findByIdAndUsuarioId(
                confirmado.id(), titular.getId()).orElseThrow();
        assertEquals(StatusPagamentoFatura.EFETIVADO, persistido.getStatus());
        assertNull(persistido.getDataCancelamento());
        FaturaCartao aindaPaga = faturaRepository.findById(fatura.getId()).orElseThrow();
        assertEquals(StatusFaturaCartao.PAGA, aindaPaga.getStatus());
        assertNotNull(aindaPaga.getDataPagamento());
        assertEquals(List.of(StatusParcelaCartao.PAGA, StatusParcelaCartao.PAGA),
                statusParcelas(fatura));
        LancamentoFinanceiro aindaEfetivado = lancamentoRepository.findByIdAndUsuarioId(
                debito.getId(), titular.getId()).orElseThrow();
        assertEquals(StatusLancamento.EFETIVADO, aindaEfetivado.getStatus());
        assertNull(aindaEfetivado.getDataExclusao());
        assertEquals(1, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("99.00"), totalLancado(conta));
        assertEquals(saldoAntes, contaService.calcularSaldoAtual(conta));
        assertEquals(0, cartaoService.calcularLimiteUtilizado(
                cartao.getId()).compareTo(BigDecimal.ZERO));
    }

    @Test
    void pagamentoRecusaParcelaPendenteDeCompraCanceladaSemDebitarConta() {
        Usuario titular = usuario("fatura-compra-cancelada@email.test");
        ContaFinanceira conta = conta(titular, "50.00");
        CartaoCredito cartao = cartao(titular, conta);
        FaturaCartao fatura = faturaComParcelas(cartao);
        CompraCartao compra = compraRepository
                .findByCartaoIdAndStatusNotOrderByDataCompraDesc(
                        cartao.getId(), StatusCompraCartao.CANCELADA)
                .getFirst();
        compra.cancelar();
        compraRepository.saveAndFlush(compra);

        // Somente no H2: uma compra cancelada com parcela ainda pendente.
        assertEquals(List.of(StatusParcelaCartao.PENDENTE, StatusParcelaCartao.PENDENTE),
                statusParcelas(fatura));
        assertEquals(new BigDecimal("100.00"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));

        assertThrows(PagamentoFaturaInconsistenteException.class,
                () -> pagamentoService.pagar(
                        titular.getEmail(), fatura.getId(), pedido(conta)));

        FaturaCartao preservada = faturaRepository.findById(fatura.getId()).orElseThrow();
        assertEquals(StatusFaturaCartao.ABERTA, preservada.getStatus());
        assertNull(preservada.getDataPagamento());
        assertEquals(List.of(StatusParcelaCartao.PENDENTE, StatusParcelaCartao.PENDENTE),
                statusParcelas(fatura));
        assertTrue(pagamentoRepository.findByUsuarioIdOrderByDataPagamentoDescIdDesc(
                titular.getId()).isEmpty());
        assertEquals(0, quantidadeLancamentos(titular));
        assertEquals(0, totalLancado(conta).compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("50.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(new BigDecimal("100.00"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));
    }

    @Test
    void pagamentoRecusaParcelaDeCartaoDeOutroTitularSemDebitarConta() {
        Usuario titular = usuario("fatura-cartao-divergente@email.test");
        ContaFinanceira conta = conta(titular, "50.00");
        CartaoCredito cartao = cartao(titular, conta);
        FaturaCartao fatura = faturaComParcelas(cartao);
        Usuario outro = usuario("fatura-outro-titular@email.test");
        ContaFinanceira contaOutro = conta(outro, "25.00");
        CartaoCredito cartaoOutro = cartao(outro, contaOutro);

        // Somente no H2: a fatura mantém o titular, mas uma parcela aponta
        // para o cartão de outro titular.
        ParcelaCartao divergente = parcelaRepository
                .findByFaturaIdAndStatusNotOrderByNumeroParcela(
                        fatura.getId(), StatusParcelaCartao.CANCELADA)
                .getFirst();
        divergente.setCartao(cartaoOutro);
        parcelaRepository.saveAndFlush(divergente);
        BigDecimal limiteAntes = cartaoService.calcularLimiteUtilizado(cartao.getId());

        assertThrows(PagamentoFaturaInconsistenteException.class,
                () -> pagamentoService.pagar(
                        titular.getEmail(), fatura.getId(), pedido(conta)));

        FaturaCartao preservada = faturaRepository.findById(fatura.getId()).orElseThrow();
        assertEquals(StatusFaturaCartao.ABERTA, preservada.getStatus());
        assertNull(preservada.getDataPagamento());
        assertEquals(List.of(StatusParcelaCartao.PENDENTE, StatusParcelaCartao.PENDENTE),
                statusParcelas(fatura));
        assertEquals(cartaoOutro.getId(), parcelaRepository.findById(divergente.getId())
                .orElseThrow().getCartao().getId());
        assertTrue(pagamentoRepository.findByUsuarioIdOrderByDataPagamentoDescIdDesc(
                titular.getId()).isEmpty());
        assertEquals(0, quantidadeLancamentos(titular));
        assertEquals(0, quantidadeLancamentos(outro));
        assertEquals(new BigDecimal("50.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(new BigDecimal("25.00"), contaService.calcularSaldoAtual(contaOutro));
        assertEquals(limiteAntes, cartaoService.calcularLimiteUtilizado(cartao.getId()));
    }

    @Test
    void estornoRecusaParcelaPagaDeCompraCanceladaSemAlterarDebito() {
        Usuario titular = usuario("estorno-compra-cancelada@email.test");
        ContaFinanceira conta = conta(titular, "50.00");
        CartaoCredito cartao = cartao(titular, conta);
        FaturaCartao fatura = faturaComParcelas(cartao);
        PagamentoFaturaResponseDTO confirmado = pagamentoService.pagar(
                titular.getEmail(), fatura.getId(), pedido(conta));
        Long debitoId = lancamentoRepository.findByPagamentoFaturaIdAndStatusNot(
                confirmado.id(), StatusLancamento.CANCELADO).orElseThrow().getId();

        // Apenas no H2: compra cancelada, mas sua parcela continua paga.
        CompraCartao compra = compraRepository
                .findByCartaoIdAndStatusNotOrderByDataCompraDesc(
                        cartao.getId(), StatusCompraCartao.CANCELADA)
                .getFirst();
        compra.cancelar();
        compraRepository.saveAndFlush(compra);
        assertEquals(List.of(StatusParcelaCartao.PAGA, StatusParcelaCartao.PAGA),
                statusParcelas(fatura));

        verificarEstornoRecusado(titular, conta, cartao, fatura,
                confirmado.id(), debitoId);
        assertEquals(StatusCompraCartao.CANCELADA,
                compraRepository.findById(compra.getId()).orElseThrow().getStatus());
    }

    @Test
    void estornoRecusaParcelaPagaDeCartaoDeOutroTitularSemAlterarLimite() {
        Usuario titular = usuario("estorno-cartao-divergente@email.test");
        ContaFinanceira conta = conta(titular, "50.00");
        CartaoCredito cartao = cartao(titular, conta);
        FaturaCartao fatura = faturaComParcelas(cartao);
        PagamentoFaturaResponseDTO confirmado = pagamentoService.pagar(
                titular.getEmail(), fatura.getId(), pedido(conta));
        Long debitoId = lancamentoRepository.findByPagamentoFaturaIdAndStatusNot(
                confirmado.id(), StatusLancamento.CANCELADO).orElseThrow().getId();
        Usuario outro = usuario("estorno-outro-titular@email.test");
        ContaFinanceira contaOutro = conta(outro, "25.00");
        CartaoCredito cartaoOutro = cartao(outro, contaOutro);

        // Apenas no H2: uma parcela paga da fatura aponta para outro cartão.
        ParcelaCartao divergente = parcelaRepository
                .findByFaturaIdAndStatusNotOrderByNumeroParcela(
                        fatura.getId(), StatusParcelaCartao.CANCELADA)
                .getFirst();
        divergente.setCartao(cartaoOutro);
        parcelaRepository.saveAndFlush(divergente);

        verificarEstornoRecusado(titular, conta, cartao, fatura,
                confirmado.id(), debitoId);
        assertEquals(cartaoOutro.getId(), parcelaRepository.findById(divergente.getId())
                .orElseThrow().getCartao().getId());
        assertEquals(0, cartaoService.calcularLimiteUtilizado(
                cartaoOutro.getId()).compareTo(BigDecimal.ZERO));
        assertEquals(0, quantidadeLancamentos(outro));
        assertEquals(new BigDecimal("25.00"), contaService.calcularSaldoAtual(contaOutro));
    }

    private void verificarEstornoRecusado(
            Usuario titular, ContaFinanceira conta, CartaoCredito cartao,
            FaturaCartao fatura, Long pagamentoId, Long debitoId
    ) {
        assertThrows(PagamentoFaturaInconsistenteException.class,
                () -> pagamentoService.cancelar(titular.getEmail(), pagamentoId));

        PagamentoFatura pagamento = pagamentoRepository.findByIdAndUsuarioId(
                pagamentoId, titular.getId()).orElseThrow();
        assertEquals(StatusPagamentoFatura.EFETIVADO, pagamento.getStatus());
        assertNull(pagamento.getDataCancelamento());
        FaturaCartao persistida = faturaRepository.findById(fatura.getId()).orElseThrow();
        assertEquals(StatusFaturaCartao.PAGA, persistida.getStatus());
        assertNotNull(persistida.getDataPagamento());
        assertEquals(List.of(StatusParcelaCartao.PAGA, StatusParcelaCartao.PAGA),
                statusParcelas(fatura));
        LancamentoFinanceiro debito = lancamentoRepository.findByIdAndUsuarioId(
                debitoId, titular.getId()).orElseThrow();
        assertEquals(StatusLancamento.EFETIVADO, debito.getStatus());
        assertNull(debito.getDataExclusao());
        assertEquals(1, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("100.00"), totalLancado(conta));
        assertEquals(new BigDecimal("-50.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(0, cartaoService.calcularLimiteUtilizado(
                cartao.getId()).compareTo(BigDecimal.ZERO));
    }

    private Usuario usuario(String email) {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail(email);
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private ContaFinanceira conta(Usuario titular, String saldoInicial) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(titular);
        conta.setNome("Conta pagamento sintética");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal(saldoInicial));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contaRepository.saveAndFlush(conta);
    }

    private CartaoCredito cartao(Usuario titular, ContaFinanceira conta) {
        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(titular);
        cartao.setNome("Cartão sintético");
        cartao.setLimiteTotal(new BigDecimal("500.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(17);
        cartao.setContaPagamentoPadrao(conta);
        return cartaoRepository.saveAndFlush(cartao);
    }

    private FaturaCartao fatura(CartaoCredito cartao) {
        FaturaCartao fatura = new FaturaCartao();
        fatura.setCartao(cartao);
        fatura.setAno(2026);
        fatura.setMes(1);
        fatura.setDataFechamento(LocalDate.of(2026, 1, 10));
        fatura.setDataVencimento(LocalDate.of(2026, 1, 17));
        return faturaRepository.saveAndFlush(fatura);
    }

    private FaturaCartao faturaComParcelas(CartaoCredito cartao) {
        FaturaCartao fatura = fatura(cartao);
        parcela(cartao, fatura, "60.00", "Compra A");
        parcela(cartao, fatura, "40.00", "Compra B");
        return fatura;
    }

    private PagamentoFaturaCadastroDTO pedido(ContaFinanceira conta) {
        PagamentoFaturaCadastroDTO dto = new PagamentoFaturaCadastroDTO();
        dto.setContaId(conta.getId());
        dto.setDataPagamento(LocalDate.of(2026, 1, 15));
        return dto;
    }

    private void parcela(
            CartaoCredito cartao, FaturaCartao fatura, String valor, String descricao
    ) {
        CompraCartao compra = new CompraCartao();
        compra.setCartao(cartao);
        compra.setDescricao(descricao);
        compra.setCategoria(CategoriaFinanceira.ALIMENTACAO);
        compra.setValorTotal(new BigDecimal(valor));
        compra.setDataCompra(LocalDate.of(2026, 1, 2));
        compra.setQuantidadeParcelas(1);
        compra = compraRepository.saveAndFlush(compra);

        ParcelaCartao parcela = new ParcelaCartao();
        parcela.setCompra(compra);
        parcela.setCartao(cartao);
        parcela.setFatura(fatura);
        parcela.setNumeroParcela(1);
        parcela.setTotalParcelas(1);
        parcela.setValor(new BigDecimal(valor));
        parcela.setDataVencimento(fatura.getDataVencimento());
        parcelaRepository.saveAndFlush(parcela);
    }

    private List<StatusParcelaCartao> statusParcelas(FaturaCartao fatura) {
        return parcelaRepository.findByFaturaIdAndStatusNotOrderByNumeroParcela(
                        fatura.getId(), StatusParcelaCartao.CANCELADA)
                .stream().map(ParcelaCartao::getStatus).toList();
    }

    private int quantidadeLancamentos(Usuario titular) {
        return lancamentoRepository
                .findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                        titular.getId(), StatusLancamento.CANCELADO,
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)
                ).size();
    }

    private BigDecimal totalLancado(ContaFinanceira conta) {
        return lancamentoRepository.somarPorContaETiposNoPeriodo(
                conta.getId(), StatusLancamento.EFETIVADO,
                List.of(TipoLancamento.PAGAMENTO_FATURA),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)
        );
    }
}
