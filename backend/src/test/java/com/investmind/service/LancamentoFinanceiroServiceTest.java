package com.investmind.service;

import com.investmind.dto.LancamentoFinanceiroCadastroDTO;
import com.investmind.dto.ResumoFinanceiroMensalDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.Movimentacao;
import com.investmind.entity.PagamentoFatura;
import com.investmind.entity.RecorrenciaFinanceira;
import com.investmind.entity.TransferenciaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoLancamento;
import com.investmind.exception.CategoriaIncompativelException;
import com.investmind.exception.LancamentoGerenciadoNaoPodeSerExcluidoException;
import com.investmind.exception.TipoLancamentoManualInvalidoException;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.repository.projection.ValorTipoLancamentoProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LancamentoFinanceiroServiceTest {

    @Mock
    private LancamentoFinanceiroRepository lancamentoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ParcelaCartaoRepository parcelaRepository;

    @Mock
    private ContaFinanceiraService contaService;

    @Mock
    private OrcamentoMensalService orcamentoService;

    private LancamentoFinanceiroService service;
    private Usuario usuario;
    private ContaFinanceira conta;

    @BeforeEach
    void setUp() {
        service = new LancamentoFinanceiroService(
                lancamentoRepository,
                usuarioRepository,
                parcelaRepository,
                contaService,
                orcamentoService
        );

        usuario = new Usuario();
        usuario.setId(1L);

        conta = new ContaFinanceira();
        conta.setUsuario(usuario);
        conta.setNome("Conta principal");
        conta.setDataSaldoInicial(LocalDate.of(2026, 1, 1));
    }

    @Test
    void deveCadastrarDespesaManualVinculadaAConta() {
        LancamentoFinanceiroCadastroDTO dto = criarDto(
                TipoLancamento.DESPESA,
                CategoriaFinanceira.MORADIA
        );

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(contaService.buscarContaDoUsuario(1L, 10L))
                .thenReturn(conta);
        when(lancamentoRepository.save(any(LancamentoFinanceiro.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(contaService.calcularSaldoAtual(conta))
                .thenReturn(new BigDecimal("-50.00"));

        service.cadastrar("sara@email.com", dto);

        ArgumentCaptor<LancamentoFinanceiro> captor =
                ArgumentCaptor.forClass(LancamentoFinanceiro.class);
        verify(lancamentoRepository).save(captor.capture());

        LancamentoFinanceiro salvo = captor.getValue();
        assertEquals(conta, salvo.getConta());
        assertEquals(StatusLancamento.EFETIVADO, salvo.getStatus());
        assertEquals(OrigemLancamento.MANUAL, salvo.getOrigem());
        assertEquals("Aluguel", salvo.getDescricao());

        verify(contaService).notificarSaldoNegativoSeNecessario(
                conta,
                new BigDecimal("-50.00")
        );
        verify(orcamentoService).avaliar(
                1L,
                CategoriaFinanceira.MORADIA,
                YearMonth.of(2026, 1)
        );
    }

    @Test
    void deveRejeitarTipoAutomaticoNoEndpointManual() {
        LancamentoFinanceiroCadastroDTO dto = criarDto(
                TipoLancamento.INVESTIMENTO,
                CategoriaFinanceira.OUTRA_DESPESA
        );

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));

        assertThrows(
                TipoLancamentoManualInvalidoException.class,
                () -> service.cadastrar("sara@email.com", dto)
        );

        verifyNoInteractions(contaService);
        verify(lancamentoRepository, never()).save(any());
    }

    @Test
    void deveRejeitarCategoriaDeReceitaEmDespesa() {
        LancamentoFinanceiroCadastroDTO dto = criarDto(
                TipoLancamento.DESPESA,
                CategoriaFinanceira.SALARIO
        );

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));

        assertThrows(
                CategoriaIncompativelException.class,
                () -> service.cadastrar("sara@email.com", dto)
        );

        verifyNoInteractions(contaService);
        verify(lancamentoRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = TipoLancamento.class, names = {"RECEITA", "DESPESA"})
    void deveCancelarLancamentoSemApagarHistorico(TipoLancamento tipo) {
        LancamentoFinanceiro lancamento = criarLancamentoManual();
        lancamento.setTipo(tipo);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(lancamentoRepository.findByIdAndUsuarioId(20L, 1L))
                .thenReturn(Optional.of(lancamento));
        when(contaService.calcularSaldoAtual(conta))
                .thenReturn(BigDecimal.ZERO);

        service.excluir("sara@email.com", 20L);

        assertEquals(StatusLancamento.CANCELADO, lancamento.getStatus());
        assertNotNull(lancamento.getDataExclusao());
        verify(lancamentoRepository).save(lancamento);
        verify(lancamentoRepository, never()).delete(any());
    }

    @Test
    void deveImpedirExclusaoDiretaDeLancamentoAutomatico() {
        LancamentoFinanceiro lancamento = criarLancamentoManual();
        lancamento.setOrigem(OrigemLancamento.FATURA);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(lancamentoRepository.findByIdAndUsuarioId(20L, 1L))
                .thenReturn(Optional.of(lancamento));

        assertThrows(
                LancamentoGerenciadoNaoPodeSerExcluidoException.class,
                () -> service.excluir("sara@email.com", 20L)
        );

        assertEquals(StatusLancamento.EFETIVADO, lancamento.getStatus());
        assertNull(lancamento.getDataExclusao());
        verify(lancamentoRepository, never()).save(any());
        verifyNoInteractions(contaService);
    }

    @ParameterizedTest
    @EnumSource(VinculoGerenciado.class)
    void deveRecusarExclusaoManualComVinculoGerenciado(VinculoGerenciado vinculo) {
        LancamentoFinanceiro lancamento = criarLancamentoManual();
        switch (vinculo) {
            case TRANSFERENCIA -> lancamento.setTransferencia(new TransferenciaFinanceira());
            case RECORRENCIA -> lancamento.setRecorrencia(new RecorrenciaFinanceira());
            case PAGAMENTO_FATURA -> lancamento.setPagamentoFatura(new PagamentoFatura());
            case MOVIMENTACAO -> lancamento.setMovimentacao(new Movimentacao());
        }
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(lancamentoRepository.findByIdAndUsuarioId(20L, 1L))
                .thenReturn(Optional.of(lancamento));

        assertThrows(LancamentoGerenciadoNaoPodeSerExcluidoException.class,
                () -> service.excluir("sara@email.com", 20L));

        assertEquals(StatusLancamento.EFETIVADO, lancamento.getStatus());
        assertNull(lancamento.getDataExclusao());
        verify(lancamentoRepository, never()).save(any());
        verify(lancamentoRepository, never()).delete(any());
        verifyNoInteractions(contaService);
    }

    @ParameterizedTest
    @EnumSource(value = TipoLancamento.class, mode = EnumSource.Mode.EXCLUDE,
            names = {"RECEITA", "DESPESA"})
    void deveRecusarExclusaoManualComTipoAutomatico(TipoLancamento tipo) {
        LancamentoFinanceiro lancamento = criarLancamentoManual();
        lancamento.setTipo(tipo);
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(lancamentoRepository.findByIdAndUsuarioId(20L, 1L))
                .thenReturn(Optional.of(lancamento));

        assertThrows(LancamentoGerenciadoNaoPodeSerExcluidoException.class,
                () -> service.excluir("sara@email.com", 20L));

        assertEquals(StatusLancamento.EFETIVADO, lancamento.getStatus());
        assertNull(lancamento.getDataExclusao());
        verify(lancamentoRepository, never()).save(any());
        verify(lancamentoRepository, never()).delete(any());
        verifyNoInteractions(contaService);
    }

    @Test
    void deveConsolidarParcelasDoCartaoSemDuplicarPagamentoDaFatura() {
        ValorTipoLancamentoProjection receita = resumoTipo(
                TipoLancamento.RECEITA,
                "2000.00"
        );
        ValorTipoLancamentoProjection despesa = resumoTipo(
                TipoLancamento.DESPESA,
                "300.00"
        );
        ValorTipoLancamentoProjection aporte = resumoTipo(
                TipoLancamento.INVESTIMENTO,
                "500.00"
        );
        ValorTipoLancamentoProjection resgate = resumoTipo(
                TipoLancamento.RESGATE,
                "100.00"
        );

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(lancamentoRepository.resumirPorTiposNoPeriodo(
                        1L,
                        StatusLancamento.EFETIVADO,
                        List.of(
                                TipoLancamento.RECEITA,
                                TipoLancamento.DESPESA,
                                TipoLancamento.INVESTIMENTO,
                                TipoLancamento.RESGATE
                        ),
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2026, 1, 31)
                )).thenReturn(List.of(receita, despesa, aporte, resgate));
        when(parcelaRepository.somarPorUsuarioEVencimento(
                1L,
                com.investmind.enums.StatusParcelaCartao.CANCELADA,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31)
        )).thenReturn(new BigDecimal("250.00"));
        ResumoFinanceiroMensalDTO resumo = service.resumoMensal(
                "sara@email.com",
                2026,
                1
        );

        assertEquals(new BigDecimal("2000.00"), resumo.getReceitas());
        assertEquals(new BigDecimal("550.00"), resumo.getDespesas());
        assertEquals(new BigDecimal("500.00"), resumo.getAportes());
        assertEquals(new BigDecimal("100.00"), resumo.getResgates());
        assertEquals(new BigDecimal("1050.00"), resumo.getSaldoLivre());
    }

    @Test
    void deveUsarCentavosDoLedgerEmVezDeSomarProdutosComMeiosCentavos() {
        // Duas compras 1 x 1,005 debitam R$ 1,01 cada; o produto bruto
        // agregado seria R$ 2,010, divergindo dos R$ 2,02 lançados na conta.
        ValorTipoLancamentoProjection receita = resumoTipo(
                TipoLancamento.RECEITA, "4.00"
        );
        ValorTipoLancamentoProjection aporte = resumoTipo(
                TipoLancamento.INVESTIMENTO, "2.02"
        );
        ValorTipoLancamentoProjection resgate = resumoTipo(
                TipoLancamento.RESGATE, "1.01"
        );
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(lancamentoRepository.resumirPorTiposNoPeriodo(
                eq(1L),
                eq(StatusLancamento.EFETIVADO),
                eq(List.of(
                        TipoLancamento.RECEITA,
                        TipoLancamento.DESPESA,
                        TipoLancamento.INVESTIMENTO,
                        TipoLancamento.RESGATE
                )),
                eq(LocalDate.of(2026, 1, 1)),
                eq(LocalDate.of(2026, 1, 31))
        )).thenReturn(List.of(receita, aporte, resgate));

        ResumoFinanceiroMensalDTO resumo = service.resumoMensal(
                "sara@email.com", 2026, 1
        );

        assertEquals(new BigDecimal("2.02"), resumo.getAportes());
        assertEquals(new BigDecimal("1.01"), resumo.getResgates());
        assertEquals(new BigDecimal("1.01"), resumo.getInvestimentoLiquido());
        assertEquals(new BigDecimal("2.99"), resumo.getSaldoLivre());
        assertEquals(BigDecimal.ZERO, resumo.getDespesas());
    }

    @Test
    void deveRetornarZeroRealParaInvestimentosSemLancamentoNoMes() {
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));

        ResumoFinanceiroMensalDTO resumo = service.resumoMensal(
                "sara@email.com", 2026, 1
        );

        assertEquals(BigDecimal.ZERO, resumo.getAportes());
        assertEquals(BigDecimal.ZERO, resumo.getResgates());
        assertEquals(BigDecimal.ZERO, resumo.getInvestimentoLiquido());
    }

    private LancamentoFinanceiro criarLancamentoManual() {
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setUsuario(usuario);
        lancamento.setConta(conta);
        lancamento.setStatus(StatusLancamento.EFETIVADO);
        lancamento.setOrigem(OrigemLancamento.MANUAL);
        lancamento.setTipo(TipoLancamento.RECEITA);
        return lancamento;
    }

    private enum VinculoGerenciado {
        TRANSFERENCIA, RECORRENCIA, PAGAMENTO_FATURA, MOVIMENTACAO
    }

    private ValorTipoLancamentoProjection resumoTipo(
            TipoLancamento tipo,
            String valor
    ) {
        ValorTipoLancamentoProjection resumo =
                mock(ValorTipoLancamentoProjection.class);
        when(resumo.getTipo()).thenReturn(tipo);
        when(resumo.getValor()).thenReturn(new BigDecimal(valor));
        return resumo;
    }

    private LancamentoFinanceiroCadastroDTO criarDto(
            TipoLancamento tipo,
            CategoriaFinanceira categoria
    ) {
        LancamentoFinanceiroCadastroDTO dto =
                new LancamentoFinanceiroCadastroDTO();
        dto.setContaId(10L);
        dto.setTipo(tipo);
        dto.setCategoria(categoria);
        dto.setDescricao(" Aluguel ");
        dto.setValor(new BigDecimal("1500.00"));
        dto.setDataLancamento(LocalDate.of(2026, 1, 10));
        return dto;
    }
}
