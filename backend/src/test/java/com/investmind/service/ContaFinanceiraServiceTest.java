package com.investmind.service;

import com.investmind.dto.ContaFinanceiraCadastroDTO;
import com.investmind.dto.ContaFinanceiraResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.exception.ContaFinanceiraJaExisteException;
import com.investmind.exception.ContaFinanceiraComSaldoException;
import com.investmind.exception.DataLancamentoInvalidaException;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.repository.projection.SaldoContaProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContaFinanceiraServiceTest {

    @Mock
    private ContaFinanceiraRepository contaRepository;

    @Mock
    private LancamentoFinanceiroRepository lancamentoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private NotificacaoService notificacaoService;

    private ContaFinanceiraService service;

    @BeforeEach
    void setUp() {
        service = new ContaFinanceiraService(
                contaRepository,
                lancamentoRepository,
                usuarioRepository,
                notificacaoService
        );
    }

    @Test
    void deveCalcularSaldoComCreditosEDebitos() {
        ContaFinanceira conta = criarConta(
                new BigDecimal("1000.00"),
                LocalDate.of(2026, 1, 1)
        );

        SaldoContaProjection resumo = mock(SaldoContaProjection.class);
        when(resumo.getContaId()).thenReturn(10L);
        when(resumo.getSaldoMovimentacoes())
                .thenReturn(new BigDecimal("300.00"));
        when(lancamentoRepository.resumirSaldosPorContas(
                eq(List.of(10L)),
                eq(StatusLancamento.EFETIVADO),
                argThat(this::contemReceita),
                argThat(this::contemDespesa),
                eq(LocalDate.of(2026, 1, 31))
        )).thenReturn(List.of(resumo));

        BigDecimal saldo = service.calcularSaldo(
                conta,
                LocalDate.of(2026, 1, 31)
        );

        assertEquals(new BigDecimal("1300.00"), saldo);
    }

    @Test
    void deveRejeitarConsultaAnteriorAoSaldoInicial() {
        ContaFinanceira conta = criarConta(
                BigDecimal.ZERO,
                LocalDate.of(2026, 1, 10)
        );

        assertThrows(
                DataLancamentoInvalidaException.class,
                () -> service.calcularSaldo(
                        conta,
                        LocalDate.of(2026, 1, 9)
                )
        );

        verifyNoInteractions(lancamentoRepository);
    }

    @Test
    void deveRejeitarNomeDuplicadoParaMesmoUsuario() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);

        ContaFinanceiraCadastroDTO dto = new ContaFinanceiraCadastroDTO();
        dto.setNome("Conta principal");
        dto.setTipo(TipoContaFinanceira.CORRENTE);
        dto.setSaldoInicial(BigDecimal.ZERO);
        dto.setDataSaldoInicial(LocalDate.now());

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(contaRepository.existsByUsuarioIdAndNomeIgnoreCase(
                1L,
                "Conta principal"
        )).thenReturn(true);

        assertThrows(
                ContaFinanceiraJaExisteException.class,
                () -> service.cadastrar("sara@email.com", dto)
        );

        verify(contaRepository, never()).save(any());
    }

    @Test
    void deveImpedirDesativacaoDeContaComSaldo() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        ContaFinanceira conta = criarConta(
                new BigDecimal("125.50"),
                LocalDate.now().minusDays(1)
        );
        conta.setUsuario(usuario);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(contaRepository.findByIdAndUsuarioId(10L, 1L))
                .thenReturn(Optional.of(conta));
        assertThrows(
                ContaFinanceiraComSaldoException.class,
                () -> service.desativar("sara@email.com", 10L)
        );

        verify(contaRepository, never()).save(any());
    }

    @Test
    void deveCalcularSaldosDeTodasAsContasEmUmaConsulta() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        ContaFinanceira primeira = criarConta(
                new BigDecimal("100.00"),
                LocalDate.of(2026, 1, 1)
        );
        primeira.setNome("Conta corrente");
        primeira.setTipo(TipoContaFinanceira.CORRENTE);
        primeira.setUsuario(usuario);

        ContaFinanceira segunda = criarConta(
                new BigDecimal("50.00"),
                LocalDate.of(2026, 1, 1)
        );
        ReflectionTestUtils.setField(segunda, "id", 11L);
        segunda.setNome("Poupança");
        segunda.setTipo(TipoContaFinanceira.POUPANCA);
        segunda.setUsuario(usuario);

        SaldoContaProjection primeiroResumo = mock(SaldoContaProjection.class);
        when(primeiroResumo.getContaId()).thenReturn(10L);
        when(primeiroResumo.getSaldoMovimentacoes())
                .thenReturn(new BigDecimal("25.00"));

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(contaRepository.findByUsuarioIdAndAtivaTrueOrderByNomeAsc(1L))
                .thenReturn(List.of(primeira, segunda));
        when(lancamentoRepository.resumirSaldosPorContas(
                eq(List.of(10L, 11L)),
                eq(StatusLancamento.EFETIVADO),
                anyCollection(),
                anyCollection(),
                any(LocalDate.class)
        )).thenReturn(List.of(primeiroResumo));

        List<ContaFinanceiraResponseDTO> resposta = service.listar(
                "sara@email.com"
        );

        assertEquals(new BigDecimal("125.00"), resposta.get(0).getSaldoAtual());
        assertEquals(new BigDecimal("50.00"), resposta.get(1).getSaldoAtual());
        verify(lancamentoRepository, times(1)).resumirSaldosPorContas(
                eq(List.of(10L, 11L)),
                eq(StatusLancamento.EFETIVADO),
                anyCollection(),
                anyCollection(),
                any(LocalDate.class)
        );
        verify(lancamentoRepository, never())
                .somarPorContaETiposNoPeriodo(
                        anyLong(),
                        any(),
                        anyCollection(),
                        any(),
                        any()
                );
    }

    private ContaFinanceira criarConta(
            BigDecimal saldoInicial,
            LocalDate dataSaldoInicial
    ) {
        ContaFinanceira conta = new ContaFinanceira();
        ReflectionTestUtils.setField(conta, "id", 10L);
        conta.setSaldoInicial(saldoInicial);
        conta.setDataSaldoInicial(dataSaldoInicial);
        return conta;
    }

    private boolean contemReceita(Collection<TipoLancamento> tipos) {
        return tipos.contains(TipoLancamento.RECEITA);
    }

    private boolean contemDespesa(Collection<TipoLancamento> tipos) {
        return tipos.contains(TipoLancamento.DESPESA);
    }
}
