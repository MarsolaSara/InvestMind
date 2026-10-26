package com.investmind.service;

import com.investmind.dto.PagamentoFaturaCadastroDTO;
import com.investmind.dto.PagamentoFaturaResponseDTO;
import com.investmind.entity.*;
import com.investmind.enums.*;
import com.investmind.exception.FaturaJaPagaException;
import com.investmind.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
    void deveImpedirPagamentoDuplicado() {
        fatura.marcarPaga();
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(faturaRepository.findByIdAndCartaoUsuarioId(20L, 1L))
                .thenReturn(Optional.of(fatura));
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

    @Test
    void deveCancelarPagamentoERestaurarFaturaELimite() {
        fatura.marcarPaga();
        parcelas.forEach(ParcelaCartao::marcarPaga);

        PagamentoFatura pagamento = criarPagamento(50L);
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setPagamentoFatura(pagamento);
        lancamento.setStatus(StatusLancamento.EFETIVADO);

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
                20L,
                StatusParcelaCartao.CANCELADA
        )).thenReturn(parcelas);
        when(lancamentoRepository.findByPagamentoFaturaIdAndStatusNot(
                50L,
                StatusLancamento.CANCELADO
        )).thenReturn(Optional.of(lancamento));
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

    private void prepararFaturaParaPagamento() {
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(faturaRepository.findByIdAndCartaoUsuarioId(20L, 1L))
                .thenReturn(Optional.of(fatura));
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
        ParcelaCartao parcela = new ParcelaCartao();
        ReflectionTestUtils.setField(parcela, "id", id);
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
}
