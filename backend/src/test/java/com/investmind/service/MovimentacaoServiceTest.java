package com.investmind.service;

import com.investmind.dto.MovimentacaoCadastroDTO;
import com.investmind.dto.MovimentacaoResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Investimento;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.Movimentacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.exception.MovimentacaoRetroativaNaoPermitidaException;
import com.investmind.exception.OperacaoIdempotenteInconsistenteException;
import com.investmind.exception.QuantidadePosicaoExcedidaException;
import com.investmind.exception.SaldoInsuficienteException;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MovimentacaoServiceTest {

    @Mock
    private MovimentacaoRepository movimentacaoRepository;

    @Mock
    private InvestimentoRepository investimentoRepository;

    @Mock
    private LancamentoFinanceiroRepository lancamentoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ContaFinanceiraService contaService;

    private MovimentacaoService service;
    private Usuario usuario;
    private ContaFinanceira conta;
    private Investimento investimento;

    @BeforeEach
    void setUp() {
        service = new MovimentacaoService(
                movimentacaoRepository,
                investimentoRepository,
                lancamentoRepository,
                usuarioRepository,
                contaService
        );

        usuario = new Usuario();
        usuario.setId(1L);

        conta = new ContaFinanceira();
        ReflectionTestUtils.setField(conta, "id", 30L);
        conta.setUsuario(usuario);
        conta.setNome("Conta corrente");
        conta.setDataSaldoInicial(LocalDate.of(2026, 1, 1));

        investimento = new Investimento();
        ReflectionTestUtils.setField(investimento, "id", 10L);
        investimento.setUsuario(usuario);
        investimento.setTicker("PETR4");
        investimento.setNome("Petrobras");
        investimento.setQuantidade(new BigDecimal("10.00000000"));
        investimento.setPrecoMedio(new BigDecimal("10.0000"));
    }

    @Test
    void deveComprarAtualizarPrecoMedioEDebitarConta() {
        MovimentacaoCadastroDTO dto = criarDto(
                TipoMovimentacao.COMPRA,
                "2.00000000",
                "15.0000",
                LocalDateTime.of(2026, 1, 10, 12, 0)
        );
        prepararMovimentacaoSemHistorico();
        when(contaService.calcularSaldoAtual(conta))
                .thenReturn(new BigDecimal("-30.00"));

        MovimentacaoResponseDTO resposta = service.registrar(
                "sara@email.com",
                10L,
                dto
        );

        assertEquals(
                new BigDecimal("12.00000000"),
                investimento.getQuantidade()
        );
        assertEquals(new BigDecimal("10.8333"), investimento.getPrecoMedio());
        assertEquals(30L, resposta.getContaId());
        assertEquals("Conta corrente", resposta.getContaNome());

        ArgumentCaptor<LancamentoFinanceiro> captor =
                ArgumentCaptor.forClass(LancamentoFinanceiro.class);
        verify(lancamentoRepository).save(captor.capture());
        LancamentoFinanceiro lancamento = captor.getValue();

        assertEquals(TipoLancamento.INVESTIMENTO, lancamento.getTipo());
        assertEquals(OrigemLancamento.INVESTIMENTO, lancamento.getOrigem());
        assertEquals(new BigDecimal("30.00"), lancamento.getValor());
        assertEquals("INVESTIMENTO:20:COMPRA", lancamento.getReferenciaExterna());
        assertEquals(conta, lancamento.getConta());
        verify(investimentoRepository).buscarAtivoParaAtualizacao(10L, 1L);
        verify(contaService).notificarSaldoNegativoSeNecessario(
                conta,
                new BigDecimal("-30.00")
        );
    }

    @Test
    void deveRejeitarCompraQueExcedeCapacidadeDaPosicaoSemAlterarCustoNemLedger() {
        investimento.setQuantidade(new BigDecimal("99999999999.99999999"));
        investimento.setPrecoMedio(new BigDecimal("1.0000"));
        MovimentacaoCadastroDTO dto = criarDto(
                TipoMovimentacao.COMPRA, "0.00000001", "1000000.0000",
                LocalDateTime.of(2026, 1, 10, 12, 0)
        );
        prepararConsultaBaseSemPersistencia();

        assertThrows(QuantidadePosicaoExcedidaException.class,
                () -> service.registrar("sara@email.com", 10L, dto));

        assertEquals(new BigDecimal("99999999999.99999999"),
                investimento.getQuantidade());
        assertEquals(new BigDecimal("1.0000"), investimento.getPrecoMedio());
        verify(investimentoRepository, never()).save(any());
        verify(movimentacaoRepository, never()).save(any());
        verify(lancamentoRepository, never()).save(any());
        verify(contaService, never()).calcularSaldoAtual(any());
    }

    @Test
    void deveAceitarExatamenteOMaximoDeOnzeDigitosDeQuantidade() {
        investimento.setQuantidade(new BigDecimal("99999999999.00000000"));
        investimento.setPrecoMedio(new BigDecimal("1.0000"));
        MovimentacaoCadastroDTO dto = criarDto(
                TipoMovimentacao.COMPRA, "0.99999999", "1.0000",
                LocalDateTime.of(2026, 1, 10, 12, 0)
        );
        prepararMovimentacaoSemHistorico();

        service.registrar("sara@email.com", 10L, dto);

        assertEquals(new BigDecimal("99999999999.99999999"),
                investimento.getQuantidade());
        assertEquals(new BigDecimal("1.0000"), investimento.getPrecoMedio());
        verify(lancamentoRepository).save(any());
    }

    @Test
    void deveArredondarCadaCompraAntesDeLancáLaNaConta() {
        MovimentacaoCadastroDTO dto = criarDto(
                TipoMovimentacao.COMPRA,
                "1.00000000",
                "1.0050",
                LocalDateTime.of(2026, 1, 10, 12, 0)
        );
        prepararMovimentacaoSemHistorico();

        service.registrar("sara@email.com", 10L, dto);
        service.registrar("sara@email.com", 10L, dto);

        ArgumentCaptor<LancamentoFinanceiro> captor =
                ArgumentCaptor.forClass(LancamentoFinanceiro.class);
        verify(lancamentoRepository, times(2)).save(captor.capture());
        assertEquals(new BigDecimal("1.01"), captor.getAllValues().get(0).getValor());
        assertEquals(new BigDecimal("1.01"), captor.getAllValues().get(1).getValor());
        assertEquals(new BigDecimal("2.02"), captor.getAllValues().stream()
                .map(LancamentoFinanceiro::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test
    void deveVenderCalcularLucroECreditarConta() {
        MovimentacaoCadastroDTO dto = criarDto(
                TipoMovimentacao.VENDA,
                "4.00000000",
                "15.0000",
                LocalDateTime.of(2026, 1, 10, 12, 0)
        );
        prepararMovimentacaoSemHistorico();
        when(contaService.calcularSaldoAtual(conta))
                .thenReturn(new BigDecimal("60.00"));

        MovimentacaoResponseDTO resposta = service.registrar(
                "sara@email.com",
                10L,
                dto
        );

        assertEquals(
                new BigDecimal("6.00000000"),
                investimento.getQuantidade()
        );
        assertEquals(new BigDecimal("10.0000"), investimento.getPrecoMedio());
        assertEquals(new BigDecimal("20.00"), resposta.getLucroRealizado());

        ArgumentCaptor<LancamentoFinanceiro> captor =
                ArgumentCaptor.forClass(LancamentoFinanceiro.class);
        verify(lancamentoRepository).save(captor.capture());
        assertEquals(TipoLancamento.RESGATE, captor.getValue().getTipo());
        assertEquals(new BigDecimal("60.00"), captor.getValue().getValor());
        assertEquals("INVESTIMENTO:20:VENDA", captor.getValue().getReferenciaExterna());
    }

    @Test
    void deveMostrarLucroDaVendaEmCentavosSemAlterarPrecisaoDoCustoMedio() {
        investimento.setQuantidade(new BigDecimal("2.00000000"));
        investimento.setPrecoMedio(new BigDecimal("1.0000"));
        MovimentacaoCadastroDTO dto = criarDto(
                TipoMovimentacao.VENDA,
                "1.00000000",
                "1.0050",
                LocalDateTime.of(2026, 1, 10, 12, 0)
        );
        prepararMovimentacaoSemHistorico();

        MovimentacaoResponseDTO resposta = service.registrar(
                "sara@email.com", 10L, dto
        );

        ArgumentCaptor<Movimentacao> movimento =
                ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(movimento.capture());
        assertEquals(new BigDecimal("0.0050"),
                movimento.getValue().getLucroRealizado());
        assertEquals(new BigDecimal("0.01"), resposta.getLucroRealizado());
        assertEquals(new BigDecimal("1.0000"), investimento.getPrecoMedio());
        ArgumentCaptor<LancamentoFinanceiro> lancamento =
                ArgumentCaptor.forClass(LancamentoFinanceiro.class);
        verify(lancamentoRepository).save(lancamento.capture());
        assertEquals(new BigDecimal("1.01"), lancamento.getValue().getValor());
    }

    @Test
    void deveBloquearMovimentacaoAnteriorAUltima() {
        MovimentacaoCadastroDTO dto = criarDto(
                TipoMovimentacao.COMPRA,
                "1.00000000",
                "10.0000",
                LocalDateTime.of(2026, 1, 14, 10, 0)
        );
        Movimentacao ultima = new Movimentacao();
        ultima.setDataMovimentacao(LocalDateTime.of(2026, 1, 15, 10, 0));

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.buscarAtivoParaAtualizacao(10L, 1L))
                .thenReturn(Optional.of(investimento));
        when(movimentacaoRepository
                .findTopByInvestimentoIdOrderByDataMovimentacaoDescIdDesc(10L))
                .thenReturn(Optional.of(ultima));

        assertThrows(
                MovimentacaoRetroativaNaoPermitidaException.class,
                () -> service.registrar("sara@email.com", 10L, dto)
        );

        assertEquals(
                new BigDecimal("10.00000000"),
                investimento.getQuantidade()
        );
        verifyNoInteractions(contaService);
        verify(movimentacaoRepository, never()).save(any());
        verify(lancamentoRepository, never()).save(any());
    }

    @Test
    void deveBloquearVendaAcimaDaPosicao() {
        MovimentacaoCadastroDTO dto = criarDto(
                TipoMovimentacao.VENDA,
                "11.00000000",
                "15.0000",
                LocalDateTime.of(2026, 1, 10, 12, 0)
        );
        prepararConsultaBaseSemPersistencia();

        assertThrows(
                SaldoInsuficienteException.class,
                () -> service.registrar("sara@email.com", 10L, dto)
        );

        verify(investimentoRepository, never()).save(any());
        verify(movimentacaoRepository, never()).save(any());
        verify(lancamentoRepository, never()).save(any());
    }

    @Test
    void deveReutilizarMovimentacaoComMesmaChaveIdempotente() {
        MovimentacaoCadastroDTO dto = criarDto(
                TipoMovimentacao.COMPRA,
                "2.00000000",
                "15.0000",
                LocalDateTime.of(2026, 1, 10, 12, 0)
        );
        Movimentacao existente = criarMovimentacaoExistente(dto);
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.buscarAtivoParaAtualizacao(10L, 1L))
                .thenReturn(Optional.of(investimento));
        when(movimentacaoRepository.findByInvestimentoIdAndChaveIdempotencia(
                10L,
                "operacao-123"
        )).thenReturn(Optional.of(existente));

        MovimentacaoResponseDTO resposta = service.registrar(
                "sara@email.com",
                10L,
                dto,
                "operacao-123"
        );

        assertEquals(20L, resposta.getId());
        assertEquals(new BigDecimal("30.00"), resposta.getValorTotal());
        verify(movimentacaoRepository, never()).save(any());
        verify(lancamentoRepository, never()).save(any());
        verifyNoInteractions(contaService);
    }

    @Test
    void deveRejeitarReusoDaChaveComDadosDiferentes() {
        MovimentacaoCadastroDTO original = criarDto(
                TipoMovimentacao.COMPRA,
                "2.00000000",
                "15.0000",
                LocalDateTime.of(2026, 1, 10, 12, 0)
        );
        Movimentacao existente = criarMovimentacaoExistente(original);
        MovimentacaoCadastroDTO repetida = criarDto(
                TipoMovimentacao.COMPRA,
                "3.00000000",
                "15.0000",
                LocalDateTime.of(2026, 1, 10, 12, 0)
        );
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.buscarAtivoParaAtualizacao(10L, 1L))
                .thenReturn(Optional.of(investimento));
        when(movimentacaoRepository.findByInvestimentoIdAndChaveIdempotencia(
                10L,
                "operacao-123"
        )).thenReturn(Optional.of(existente));

        assertThrows(
                OperacaoIdempotenteInconsistenteException.class,
                () -> service.registrar(
                        "sara@email.com",
                        10L,
                        repetida,
                        "operacao-123"
                )
        );

        verify(movimentacaoRepository, never()).save(any());
        verify(lancamentoRepository, never()).save(any());
    }

    private void prepararMovimentacaoSemHistorico() {
        prepararConsultaBaseSemPersistencia();
        when(movimentacaoRepository.save(any(Movimentacao.class)))
                .thenAnswer(invocation -> {
                    Movimentacao movimentacao = invocation.getArgument(0);
                    ReflectionTestUtils.setField(movimentacao, "id", 20L);
                    return movimentacao;
                });
    }

    private void prepararConsultaBaseSemPersistencia() {
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.buscarAtivoParaAtualizacao(10L, 1L))
                .thenReturn(Optional.of(investimento));
        when(movimentacaoRepository
                .findTopByInvestimentoIdOrderByDataMovimentacaoDescIdDesc(10L))
                .thenReturn(Optional.empty());
        when(contaService.buscarContaDoUsuario(1L, 30L)).thenReturn(conta);
    }

    private MovimentacaoCadastroDTO criarDto(
            TipoMovimentacao tipo,
            String quantidade,
            String preco,
            LocalDateTime data
    ) {
        MovimentacaoCadastroDTO dto = new MovimentacaoCadastroDTO();
        dto.setTipo(tipo);
        dto.setQuantidade(new BigDecimal(quantidade));
        dto.setPrecoUnitario(new BigDecimal(preco));
        dto.setDataMovimentacao(data);
        dto.setContaId(30L);
        return dto;
    }

    private Movimentacao criarMovimentacaoExistente(
            MovimentacaoCadastroDTO dto
    ) {
        Movimentacao movimentacao = new Movimentacao();
        ReflectionTestUtils.setField(movimentacao, "id", 20L);
        movimentacao.setInvestimento(investimento);
        movimentacao.setConta(conta);
        movimentacao.setTipo(dto.getTipo());
        movimentacao.setQuantidade(dto.getQuantidade());
        movimentacao.setPrecoUnitario(dto.getPrecoUnitario());
        movimentacao.setLucroRealizado(BigDecimal.ZERO);
        movimentacao.setDataMovimentacao(dto.getDataMovimentacao());
        movimentacao.setChaveIdempotencia("operacao-123");
        return movimentacao;
    }
}
