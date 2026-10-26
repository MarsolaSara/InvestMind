package com.investmind.service;

import com.investmind.dto.LancamentoFinanceiroCadastroDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoLancamento;
import com.investmind.exception.CategoriaIncompativelException;
import com.investmind.exception.LancamentoGerenciadoNaoPodeSerExcluidoException;
import com.investmind.exception.TipoLancamentoManualInvalidoException;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    private MovimentacaoRepository movimentacaoRepository;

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
                movimentacaoRepository,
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

    @Test
    void deveCancelarLancamentoSemApagarHistorico() {
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setUsuario(usuario);
        lancamento.setConta(conta);
        lancamento.setStatus(StatusLancamento.EFETIVADO);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(lancamentoRepository.findByIdAndUsuarioId(20L, 1L))
                .thenReturn(Optional.of(lancamento));
        when(contaService.calcularSaldoAtual(conta))
                .thenReturn(BigDecimal.ZERO);

        service.excluir("sara@email.com", 20L);

        assertEquals(StatusLancamento.CANCELADO, lancamento.getStatus());
        verify(lancamentoRepository).save(lancamento);
        verify(lancamentoRepository, never()).delete(any());
    }

    @Test
    void deveImpedirExclusaoDiretaDeLancamentoAutomatico() {
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setUsuario(usuario);
        lancamento.setConta(conta);
        lancamento.setStatus(StatusLancamento.EFETIVADO);
        lancamento.setOrigem(OrigemLancamento.FATURA);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(lancamentoRepository.findByIdAndUsuarioId(20L, 1L))
                .thenReturn(Optional.of(lancamento));

        assertThrows(
                LancamentoGerenciadoNaoPodeSerExcluidoException.class,
                () -> service.excluir("sara@email.com", 20L)
        );

        verify(lancamentoRepository, never()).save(any());
        verifyNoInteractions(contaService);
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
