package com.investmind.service;

import com.investmind.dto.PagamentoFaturaCadastroDTO;
import com.investmind.dto.PagamentoFaturaResponseDTO;
import com.investmind.entity.*;
import com.investmind.enums.*;
import com.investmind.exception.FaturaCartaoNaoEncontradaException;
import com.investmind.exception.FaturaJaPagaException;
import com.investmind.exception.PagamentoFaturaInconsistenteException;
import com.investmind.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PagamentoFaturaServiceTest {

    @Mock
    private PagamentoFaturaRepository pagamentoRepository;

    @Mock
    private FaturaCartaoRepository faturaRepository;

    @Mock
    private ParcelaCartaoRepository parcelaRepository;

    @Mock
    private LancamentoFinanceiroRepository lancamentoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ContaFinanceiraService contaService;

    @Mock
    private CartaoCreditoService cartaoService;

    private PagamentoFaturaService service;
    private Usuario usuario;
    private ContaFinanceira conta;
    private CartaoCredito cartao;
    private FaturaCartao fatura;
    private List<ParcelaCartao> parcelas;

    @BeforeEach
    void setUp() {
        service = new PagamentoFaturaService(
                pagamentoRepository,
                faturaRepository,
                parcelaRepository,
                lancamentoRepository,
                usuarioRepository,
                contaService,
                cartaoService
        );

        usuario = new Usuario();
        usuario.setId(1L);

        conta = new ContaFinanceira();
        ReflectionTestUtils.setField(conta, "id", 30L);
        conta.setUsuario(usuario);
        conta.setNome("Conta corrente");
        conta.setDataSaldoInicial(LocalDate.of(2025, 1, 1));

        cartao = new CartaoCredito();
        ReflectionTestUtils.setField(cartao, "id", 10L);
        cartao.setUsuario(usuario);
        cartao.setNome("Cartão principal");
        cartao.setContaPagamentoPadrao(conta);

        fatura = new FaturaCartao();
        ReflectionTestUtils.setField(fatura, "id", 20L);
        fatura.setCartao(cartao);
        fatura.setAno(2026);
        fatura.setMes(1);
        fatura.setDataFechamento(LocalDate.of(2026, 1, 10));
        fatura.setDataVencimento(LocalDate.of(2026, 1, 20));

        parcelas = List.of(
                criarParcela(40L, new BigDecimal("60.00")),
                criarParcela(41L, new BigDecimal("40.00"))
        );
    }

    @Test
    void devePagarFaturaEDebitarContaPadrao() {
        PagamentoFaturaCadastroDTO dto = criarDto(null);
        prepararFaturaParaPagamento();
        when(contaService.buscarContaDoUsuario(1L, 30L)).thenReturn(conta);
        when(pagamentoRepository.save(any(PagamentoFatura.class)))
                .thenAnswer(invocation -> {
                    PagamentoFatura pagamento = invocation.getArgument(0);
                    ReflectionTestUtils.setField(pagamento, "id", 50L);
                    return pagamento;
                });
        when(contaService.calcularSaldoAtual(conta))
                .thenReturn(new BigDecimal("-25.00"));

        PagamentoFaturaResponseDTO resposta = service.pagar(
                "sara@email.com",
                20L,
                dto
        );

        assertEquals(new BigDecimal("100.00"), resposta.valor());
        assertEquals(StatusFaturaCartao.PAGA, fatura.getStatus());
        var ordem = inOrder(faturaRepository, cartaoService);
        ordem.verify(faturaRepository).buscarCartaoIdDaFaturaDoUsuario(20L, 1L);
        ordem.verify(cartaoService).buscarDoUsuarioParaAtualizacao(1L, 10L);
        ordem.verify(faturaRepository).buscarPorIdEUsuarioParaAtualizacao(20L, 1L);
        verify(faturaRepository, never()).findByIdAndCartaoUsuarioId(anyLong(), anyLong());
        assertEquals(
                List.of(StatusParcelaCartao.PAGA, StatusParcelaCartao.PAGA),
                parcelas.stream().map(ParcelaCartao::getStatus).toList()
        );

        ArgumentCaptor<LancamentoFinanceiro> captor =
                ArgumentCaptor.forClass(LancamentoFinanceiro.class);
        verify(lancamentoRepository).save(captor.capture());

        LancamentoFinanceiro lancamento = captor.getValue();
        assertEquals(TipoLancamento.PAGAMENTO_FATURA, lancamento.getTipo());
        assertEquals(CategoriaFinanceira.CARTAO, lancamento.getCategoria());
        assertEquals(OrigemLancamento.FATURA, lancamento.getOrigem());
        assertEquals("FATURA:20:PAGAMENTO:50", lancamento.getReferenciaExterna());
        assertEquals(conta, lancamento.getConta());
        assertEquals(new BigDecimal("100.00"), lancamento.getValor());
        verify(contaService).notificarSaldoNegativoSeNecessario(
                conta,
                new BigDecimal("-25.00")
        );
    }

    @Test
    void naoBloqueiaCartaoDeFaturaAlheiaOuInexistente() {
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));

        assertThrows(FaturaCartaoNaoEncontradaException.class,
                () -> service.pagar("sara@email.com", 20L, criarDto(30L)));

        verify(faturaRepository).buscarCartaoIdDaFaturaDoUsuario(20L, 1L);
        verifyNoInteractions(cartaoService, pagamentoRepository, lancamentoRepository);
    }

    @Test
    void deveImpedirPagamentoDuplicado() {
        fatura.marcarPaga();
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(faturaRepository.buscarCartaoIdDaFaturaDoUsuario(20L, 1L))
                .thenReturn(Optional.of(10L));
        when(cartaoService.buscarDoUsuarioParaAtualizacao(1L, 10L))
                .thenReturn(cartao);
        when(faturaRepository.buscarPorIdEUsuarioParaAtualizacao(20L, 1L))
                .thenReturn(Optional.of(fatura));

        assertThrows(
                FaturaJaPagaException.class,
                () -> service.pagar(
                        "sara@email.com",
                        20L,
                        criarDto(30L)
                )
        );

        verifyNoInteractions(pagamentoRepository);
        verify(parcelaRepository, never())
                .buscarAtivasDaFaturaParaAtualizacao(anyLong(), any());
        verify(lancamentoRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(DesvioParcelaPagamento.class)
    void deveRecusarParcelaIncoerenteAntesDeDebitar(DesvioParcelaPagamento desvio) {
        ParcelaCartao parcela = parcelas.getFirst();
        CartaoCredito outroCartao = new CartaoCredito();
        ReflectionTestUtils.setField(outroCartao, "id", 11L);

        switch (desvio) {
            case COMPRA_AUSENTE -> parcela.setCompra(null);
            case COMPRA_CANCELADA -> parcela.getCompra().cancelar();
            case COMPRA_OUTRO_CARTAO -> parcela.getCompra().setCartao(outroCartao);
            case PARCELA_OUTRO_CARTAO -> parcela.setCartao(outroCartao);
            case OUTRA_FATURA -> {
                FaturaCartao outra = new FaturaCartao();
                ReflectionTestUtils.setField(outra, "id", 21L);
                outra.setCartao(cartao);
                parcela.setFatura(outra);
            }
            case FATURA_AUSENTE -> parcela.setFatura(null);
            case VALOR_NULO -> parcela.setValor(null);
            case VALOR_ZERO -> parcela.setValor(BigDecimal.ZERO);
            case PARCELA_PAGA -> parcela.marcarPaga();
        }
        prepararFaturaParaPagamento();

        assertThrows(PagamentoFaturaInconsistenteException.class,
                () -> service.pagar("sara@email.com", 20L, criarDto(30L)));

        assertEquals(StatusFaturaCartao.ABERTA, fatura.getStatus());
        verifyNoInteractions(pagamentoRepository, lancamentoRepository, contaService);
        verify(parcelaRepository, never()).saveAll(any());
        verify(faturaRepository, never()).save(any());
    }

    @Test
    void deveCancelarPagamentoERestaurarFaturaELimite() {
        fatura.marcarPaga();
        parcelas.forEach(ParcelaCartao::marcarPaga);

        PagamentoFatura pagamento = criarPagamento(50L);
        LancamentoFinanceiro lancamento = criarLancamento(pagamento);
        prepararEstorno(pagamento, lancamento);
        when(contaService.calcularSaldoAtual(conta))
                .thenReturn(new BigDecimal("75.00"));

        service.cancelar("sara@email.com", 50L);

        assertEquals(StatusPagamentoFatura.CANCELADO, pagamento.getStatus());
        assertEquals(StatusLancamento.CANCELADO, lancamento.getStatus());
        assertEquals(StatusFaturaCartao.FECHADA, fatura.getStatus());
        assertNull(fatura.getDataPagamento());
        assertEquals(
                List.of(
                        StatusParcelaCartao.PENDENTE,
                        StatusParcelaCartao.PENDENTE
                ),
                parcelas.stream().map(ParcelaCartao::getStatus).toList()
        );
        verify(lancamentoRepository).save(lancamento);
        verify(parcelaRepository).saveAll(parcelas);
        verify(faturaRepository).save(fatura);
        verify(pagamentoRepository).save(pagamento);
    }

    @ParameterizedTest
    @EnumSource(DesvioPagamento.class)
    void deveRecusarEstornoComLancamentoOuParcelasDivergentes(DesvioPagamento desvio) {
        fatura.marcarPaga();
        parcelas.forEach(ParcelaCartao::marcarPaga);
        PagamentoFatura pagamento = criarPagamento(50L);
        LancamentoFinanceiro lancamento = criarLancamento(pagamento);

        switch (desvio) {
            case TIPO -> lancamento.setTipo(TipoLancamento.DESPESA);
            case CONTA -> {
                ContaFinanceira outra = new ContaFinanceira();
                ReflectionTestUtils.setField(outra, "id", 31L);
                outra.setUsuario(usuario);
                lancamento.setConta(outra);
            }
            case VALOR -> lancamento.setValor(new BigDecimal("99.99"));
            case STATUS -> lancamento.setStatus(StatusLancamento.PENDENTE);
            case ORIGEM -> lancamento.setOrigem(OrigemLancamento.MANUAL);
            case CATEGORIA -> lancamento.setCategoria(CategoriaFinanceira.ALIMENTACAO);
            case TITULAR -> {
                Usuario outro = new Usuario();
                outro.setId(2L);
                lancamento.setUsuario(outro);
            }
            case DATA -> lancamento.setDataLancamento(LocalDate.of(2026, 1, 16));
            case PARCELAS -> parcelas.get(1).setValor(new BigDecimal("39.00"));
        }
        prepararEstorno(pagamento, lancamento);

        assertThrows(PagamentoFaturaInconsistenteException.class,
                () -> service.cancelar("sara@email.com", 50L));

        assertEquals(StatusPagamentoFatura.EFETIVADO, pagamento.getStatus());
        assertEquals(StatusFaturaCartao.PAGA, fatura.getStatus());
        assertEquals(List.of(StatusParcelaCartao.PAGA, StatusParcelaCartao.PAGA),
                parcelas.stream().map(ParcelaCartao::getStatus).toList());
        verify(lancamentoRepository, never()).save(any());
        verify(parcelaRepository, never()).saveAll(any());
        verify(faturaRepository, never()).save(any());
        verify(pagamentoRepository, never()).save(any());
        verifyNoInteractions(contaService);
    }

    @ParameterizedTest
    @EnumSource(DesvioParcelaEstorno.class)
    void deveRecusarEstornoComParcelaDeCompraOuCartaoDivergente(
            DesvioParcelaEstorno desvio
    ) {
        fatura.marcarPaga();
        parcelas.forEach(ParcelaCartao::marcarPaga);
        PagamentoFatura pagamento = criarPagamento(50L);
        LancamentoFinanceiro lancamento = criarLancamento(pagamento);
        ParcelaCartao parcela = parcelas.getFirst();
        CartaoCredito outroCartao = new CartaoCredito();
        ReflectionTestUtils.setField(outroCartao, "id", 11L);

        switch (desvio) {
            case COMPRA_AUSENTE -> parcela.setCompra(null);
            case COMPRA_CANCELADA -> parcela.getCompra().cancelar();
            case COMPRA_OUTRO_CARTAO -> parcela.getCompra().setCartao(outroCartao);
            case PARCELA_OUTRO_CARTAO -> parcela.setCartao(outroCartao);
            case OUTRA_FATURA -> {
                FaturaCartao outra = new FaturaCartao();
                ReflectionTestUtils.setField(outra, "id", 21L);
                outra.setCartao(cartao);
                parcela.setFatura(outra);
            }
            case FATURA_AUSENTE -> parcela.setFatura(null);
            case VALOR_NULO -> parcela.setValor(null);
            case VALOR_ZERO -> parcela.setValor(BigDecimal.ZERO);
        }
        prepararEstorno(pagamento, lancamento);

        assertThrows(PagamentoFaturaInconsistenteException.class,
                () -> service.cancelar("sara@email.com", 50L));

        assertEquals(StatusPagamentoFatura.EFETIVADO, pagamento.getStatus());
        assertEquals(StatusLancamento.EFETIVADO, lancamento.getStatus());
        assertEquals(StatusFaturaCartao.PAGA, fatura.getStatus());
        assertEquals(List.of(StatusParcelaCartao.PAGA, StatusParcelaCartao.PAGA),
                parcelas.stream().map(ParcelaCartao::getStatus).toList());
        verify(lancamentoRepository, never()).save(any());
        verify(parcelaRepository, never()).saveAll(any());
        verify(faturaRepository, never()).save(any());
        verify(pagamentoRepository, never()).save(any());
        verifyNoInteractions(contaService);
    }

    private void prepararFaturaParaPagamento() {
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(faturaRepository.buscarCartaoIdDaFaturaDoUsuario(20L, 1L))
                .thenReturn(Optional.of(10L));
        when(cartaoService.buscarDoUsuarioParaAtualizacao(1L, 10L))
                .thenReturn(cartao);
        when(faturaRepository.buscarPorIdEUsuarioParaAtualizacao(20L, 1L))
                .thenReturn(Optional.of(fatura));
        when(parcelaRepository.buscarAtivasDaFaturaParaAtualizacao(
                20L,
                StatusParcelaCartao.CANCELADA
        )).thenReturn(parcelas);
    }

    private PagamentoFaturaCadastroDTO criarDto(Long contaId) {
        PagamentoFaturaCadastroDTO dto = new PagamentoFaturaCadastroDTO();
        dto.setContaId(contaId);
        dto.setDataPagamento(LocalDate.of(2026, 1, 15));
        return dto;
    }

    private ParcelaCartao criarParcela(Long id, BigDecimal valor) {
        CompraCartao compra = new CompraCartao();
        ReflectionTestUtils.setField(compra, "id", id + 100);
        compra.setCartao(cartao);
        ParcelaCartao parcela = new ParcelaCartao();
        ReflectionTestUtils.setField(parcela, "id", id);
        parcela.setCompra(compra);
        parcela.setCartao(cartao);
        parcela.setFatura(fatura);
        parcela.setNumeroParcela(1);
        parcela.setTotalParcelas(1);
        parcela.setValor(valor);
        parcela.setDataVencimento(fatura.getDataVencimento());
        return parcela;
    }

    private PagamentoFatura criarPagamento(Long id) {
        PagamentoFatura pagamento = new PagamentoFatura();
        ReflectionTestUtils.setField(pagamento, "id", id);
        pagamento.setUsuario(usuario);
        pagamento.setFatura(fatura);
        pagamento.setConta(conta);
        pagamento.setValor(new BigDecimal("100.00"));
        pagamento.setDataPagamento(LocalDate.of(2026, 1, 15));
        return pagamento;
    }

    private LancamentoFinanceiro criarLancamento(PagamentoFatura pagamento) {
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setPagamentoFatura(pagamento);
        lancamento.setUsuario(usuario);
        lancamento.setConta(conta);
        lancamento.setTipo(TipoLancamento.PAGAMENTO_FATURA);
        lancamento.setStatus(StatusLancamento.EFETIVADO);
        lancamento.setOrigem(OrigemLancamento.FATURA);
        lancamento.setCategoria(CategoriaFinanceira.CARTAO);
        lancamento.setValor(pagamento.getValor());
        lancamento.setDataLancamento(pagamento.getDataPagamento());
        return lancamento;
    }

    private void prepararEstorno(
            PagamentoFatura pagamento, LancamentoFinanceiro lancamento
    ) {
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(pagamentoRepository.findByIdAndUsuarioId(50L, 1L))
                .thenReturn(Optional.of(pagamento));
        when(cartaoService.buscarDoUsuarioParaAtualizacao(1L, 10L))
                .thenReturn(cartao);
        when(faturaRepository.buscarPorIdEUsuarioParaAtualizacao(20L, 1L))
                .thenReturn(Optional.of(fatura));
        when(pagamentoRepository.buscarPorIdEUsuarioParaAtualizacao(50L, 1L))
                .thenReturn(Optional.of(pagamento));
        when(parcelaRepository.buscarAtivasDaFaturaParaAtualizacao(
                20L, StatusParcelaCartao.CANCELADA
        )).thenReturn(parcelas);
        when(lancamentoRepository.findByPagamentoFaturaIdAndStatusNot(
                50L, StatusLancamento.CANCELADO
        )).thenReturn(Optional.of(lancamento));
    }

    private enum DesvioPagamento {
        TIPO, CONTA, VALOR, STATUS, ORIGEM, CATEGORIA, TITULAR, DATA, PARCELAS
    }

    private enum DesvioParcelaPagamento {
        COMPRA_AUSENTE, COMPRA_CANCELADA, COMPRA_OUTRO_CARTAO,
        PARCELA_OUTRO_CARTAO, OUTRA_FATURA, FATURA_AUSENTE,
        VALOR_NULO, VALOR_ZERO, PARCELA_PAGA
    }

    private enum DesvioParcelaEstorno {
        COMPRA_AUSENTE, COMPRA_CANCELADA, COMPRA_OUTRO_CARTAO,
        PARCELA_OUTRO_CARTAO, OUTRA_FATURA, FATURA_AUSENTE,
        VALOR_NULO, VALOR_ZERO
    }
}
