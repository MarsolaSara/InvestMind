package com.investmind.service;

import com.investmind.dto.TransferenciaCadastroDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.TransferenciaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.StatusTransferencia;
import com.investmind.enums.TipoLancamento;
import com.investmind.exception.ContasTransferenciaIguaisException;
import com.investmind.exception.TransferenciaInconsistenteException;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.TransferenciaFinanceiraRepository;
import com.investmind.repository.UsuarioRepository;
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
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferenciaFinanceiraServiceTest {

    @Mock
    private TransferenciaFinanceiraRepository transferenciaRepository;

    @Mock
    private LancamentoFinanceiroRepository lancamentoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ContaFinanceiraService contaService;

    private TransferenciaFinanceiraService service;
    private Usuario usuario;
    private ContaFinanceira origem;
    private ContaFinanceira destino;

    @BeforeEach
    void setUp() {
        service = new TransferenciaFinanceiraService(
                transferenciaRepository,
                lancamentoRepository,
                usuarioRepository,
                contaService
        );

        usuario = new Usuario();
        usuario.setId(1L);

        origem = criarConta(10L, "Conta corrente");
        destino = criarConta(20L, "Poupança");
    }

    @Test
    void deveCriarDebitoECreditoDeFormaAtomica() {
        TransferenciaCadastroDTO dto = criarDto(10L, 20L);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(contaService.buscarContaDoUsuario(1L, 10L))
                .thenReturn(origem);
        when(contaService.buscarContaDoUsuario(1L, 20L))
                .thenReturn(destino);
        when(transferenciaRepository.save(any(TransferenciaFinanceira.class)))
                .thenAnswer(invocation -> {
                    TransferenciaFinanceira transferencia = invocation.getArgument(0);
                    ReflectionTestUtils.setField(transferencia, "id", 30L);
                    return transferencia;
                });
        when(contaService.calcularSaldoAtual(origem))
                .thenReturn(new BigDecimal("700.00"));
        when(contaService.calcularSaldoAtual(destino))
                .thenReturn(new BigDecimal("300.00"));

        service.cadastrar("sara@email.com", dto);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<LancamentoFinanceiro>> captor =
                ArgumentCaptor.forClass(Iterable.class);
        verify(lancamentoRepository).saveAll(captor.capture());

        List<LancamentoFinanceiro> lancamentos = StreamSupport
                .stream(captor.getValue().spliterator(), false)
                .toList();

        assertEquals(2, lancamentos.size());

        LancamentoFinanceiro saida = encontrarPorTipo(
                lancamentos,
                TipoLancamento.TRANSFERENCIA_SAIDA
        );
        LancamentoFinanceiro entrada = encontrarPorTipo(
                lancamentos,
                TipoLancamento.TRANSFERENCIA_ENTRADA
        );

        assertEquals(origem, saida.getConta());
        assertEquals(destino, entrada.getConta());
        assertEquals(OrigemLancamento.TRANSFERENCIA, saida.getOrigem());
        assertEquals("TRANSFERENCIA:30:SAIDA", saida.getReferenciaExterna());
        assertEquals("TRANSFERENCIA:30:ENTRADA", entrada.getReferenciaExterna());
    }

    @Test
    void deveRejeitarTransferenciaParaMesmaConta() {
        TransferenciaCadastroDTO dto = criarDto(10L, 10L);

        assertThrows(
                ContasTransferenciaIguaisException.class,
                () -> service.cadastrar("sara@email.com", dto)
        );

        verifyNoInteractions(usuarioRepository);
        verifyNoInteractions(transferenciaRepository);
        verifyNoInteractions(lancamentoRepository);
    }

    @Test
    void deveCancelarTransferenciaEDoisLancamentos() {
        TransferenciaFinanceira transferencia = criarTransferencia(30L);
        LancamentoFinanceiro saida = criarLancamento(transferencia, origem);
        LancamentoFinanceiro entrada = criarLancamento(transferencia, destino);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(transferenciaRepository.findByIdAndUsuarioId(30L, 1L))
                .thenReturn(Optional.of(transferencia));
        when(lancamentoRepository.findByTransferenciaIdAndStatusNot(
                30L,
                StatusLancamento.CANCELADO
        )).thenReturn(List.of(saida, entrada));
        when(contaService.calcularSaldoAtual(any(ContaFinanceira.class)))
                .thenReturn(BigDecimal.ZERO);

        service.cancelar("sara@email.com", 30L);

        assertEquals(StatusTransferencia.CANCELADA, transferencia.getStatus());
        assertEquals(StatusLancamento.CANCELADO, saida.getStatus());
        assertEquals(StatusLancamento.CANCELADO, entrada.getStatus());
        verify(lancamentoRepository).saveAll(List.of(saida, entrada));
        verify(transferenciaRepository).save(transferencia);
    }

    @Test
    void deveImpedirCancelamentoComLedgerInconsistente() {
        TransferenciaFinanceira transferencia = criarTransferencia(30L);
        LancamentoFinanceiro apenasUmLancamento =
                criarLancamento(transferencia, origem);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(transferenciaRepository.findByIdAndUsuarioId(30L, 1L))
                .thenReturn(Optional.of(transferencia));
        when(lancamentoRepository.findByTransferenciaIdAndStatusNot(
                30L,
                StatusLancamento.CANCELADO
        )).thenReturn(List.of(apenasUmLancamento));

        assertThrows(
                TransferenciaInconsistenteException.class,
                () -> service.cancelar("sara@email.com", 30L)
        );

        assertEquals(StatusTransferencia.EFETIVADA, transferencia.getStatus());
        verify(transferenciaRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(DesvioLancamento.class)
    void deveImpedirEstornoComDuasPernasDivergentes(DesvioLancamento desvio) {
        TransferenciaFinanceira transferencia = criarTransferencia(30L);
        LancamentoFinanceiro saida = criarLancamento(transferencia, origem);
        LancamentoFinanceiro entrada = criarLancamento(transferencia, destino);

        switch (desvio) {
            case TIPO -> entrada.setTipo(TipoLancamento.DESPESA);
            case CONTA -> entrada.setConta(origem);
            case VALOR -> entrada.setValor(new BigDecimal("299.99"));
            case STATUS -> entrada.setStatus(StatusLancamento.PENDENTE);
            case ORIGEM -> entrada.setOrigem(OrigemLancamento.MANUAL);
            case TITULAR -> {
                Usuario outro = new Usuario();
                outro.setId(2L);
                entrada.setUsuario(outro);
            }
            case DATA -> entrada.setDataLancamento(LocalDate.of(2026, 1, 11));
            case DUPLICADO -> entrada.setTipo(TipoLancamento.TRANSFERENCIA_SAIDA);
        }

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(transferenciaRepository.findByIdAndUsuarioId(30L, 1L))
                .thenReturn(Optional.of(transferencia));
        when(lancamentoRepository.findByTransferenciaIdAndStatusNot(
                30L, StatusLancamento.CANCELADO
        )).thenReturn(List.of(saida, entrada));

        assertThrows(TransferenciaInconsistenteException.class,
                () -> service.cancelar("sara@email.com", 30L));

        assertEquals(StatusTransferencia.EFETIVADA, transferencia.getStatus());
        assertEquals(StatusLancamento.EFETIVADO, saida.getStatus());
        verify(lancamentoRepository, never()).saveAll(any());
        verify(transferenciaRepository, never()).save(any());
        verifyNoInteractions(contaService);
    }

    private ContaFinanceira criarConta(Long id, String nome) {
        ContaFinanceira conta = new ContaFinanceira();
        ReflectionTestUtils.setField(conta, "id", id);
        conta.setUsuario(usuario);
        conta.setNome(nome);
        conta.setDataSaldoInicial(LocalDate.of(2026, 1, 1));
        return conta;
    }

    private TransferenciaCadastroDTO criarDto(
            Long contaOrigemId,
            Long contaDestinoId
    ) {
        TransferenciaCadastroDTO dto = new TransferenciaCadastroDTO();
        dto.setContaOrigemId(contaOrigemId);
        dto.setContaDestinoId(contaDestinoId);
        dto.setValor(new BigDecimal("300.00"));
        dto.setDescricao("Reserva mensal");
        dto.setDataTransferencia(LocalDate.of(2026, 1, 10));
        return dto;
    }

    private TransferenciaFinanceira criarTransferencia(Long id) {
        TransferenciaFinanceira transferencia = new TransferenciaFinanceira();
        ReflectionTestUtils.setField(transferencia, "id", id);
        transferencia.setUsuario(usuario);
        transferencia.setContaOrigem(origem);
        transferencia.setContaDestino(destino);
        transferencia.setValor(new BigDecimal("300.00"));
        transferencia.setDescricao("Reserva mensal");
        transferencia.setDataTransferencia(LocalDate.of(2026, 1, 10));
        return transferencia;
    }

    private LancamentoFinanceiro criarLancamento(
            TransferenciaFinanceira transferencia,
            ContaFinanceira conta
    ) {
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setTransferencia(transferencia);
        lancamento.setUsuario(usuario);
        lancamento.setConta(conta);
        lancamento.setTipo(conta == origem
                ? TipoLancamento.TRANSFERENCIA_SAIDA
                : TipoLancamento.TRANSFERENCIA_ENTRADA);
        lancamento.setStatus(StatusLancamento.EFETIVADO);
        lancamento.setOrigem(OrigemLancamento.TRANSFERENCIA);
        lancamento.setValor(transferencia.getValor());
        lancamento.setDataLancamento(transferencia.getDataTransferencia());
        return lancamento;
    }

    private enum DesvioLancamento {
        TIPO, CONTA, VALOR, STATUS, ORIGEM, TITULAR, DATA, DUPLICADO
    }

    private LancamentoFinanceiro encontrarPorTipo(
            List<LancamentoFinanceiro> lancamentos,
            TipoLancamento tipo
    ) {
        return lancamentos.stream()
                .filter(item -> item.getTipo() == tipo)
                .findFirst()
                .orElseThrow();
    }
}
