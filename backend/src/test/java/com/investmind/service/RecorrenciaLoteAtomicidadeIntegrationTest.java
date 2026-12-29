package com.investmind.service;

import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.RecorrenciaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoNotificacao;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.RecorrenciaFinanceiraRepository;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// Contexto com mock de alerta e banco H2 próprio; nenhum teste envolve o Oracle.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-recorrencia-lote-atomicidade;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RecorrenciaLoteAtomicidadeIntegrationTest {

    private static final LocalDate VENCIMENTO = LocalDate.of(2026, 1, 15);
    private static final LocalDate PROXIMO = LocalDate.of(2026, 2, 15);

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private RecorrenciaFinanceiraRepository recorrenciaRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private ContaFinanceiraService contaService;
    @Autowired private RecorrenciaFinanceiraService recorrenciaService;

    @MockitoBean private NotificacaoService notificacaoService;

    @Test
    void falhaNaSegundaRecorrenciaReverteTodoOLote() {
        Usuario titular = usuario();
        ContaFinanceira primeiraConta = conta(titular, "Primeira conta");
        ContaFinanceira segundaConta = conta(titular, "Segunda conta");
        RecorrenciaFinanceira primeira = recorrencia(titular, primeiraConta);
        RecorrenciaFinanceira segunda = recorrencia(titular, segundaConta);
        assertEquals(0L, lancamentoRepository.count());
        assertEquals(new BigDecimal("1.00"),
                contaService.calcularSaldoAtual(primeiraConta));
        assertEquals(new BigDecimal("1.00"),
                contaService.calcularSaldoAtual(segundaConta));

        doNothing().doAnswer(invocation -> {
                    assertEquals(2L, lancamentoRepository.count());
                    assertEquals(PROXIMO, buscar(primeira, titular).getProximaDataGeracao());
                    assertEquals(PROXIMO, buscar(segunda, titular).getProximaDataGeracao());
                    assertEquals(new BigDecimal("-1.00"),
                            contaService.calcularSaldoAtual(primeiraConta));
                    assertEquals(new BigDecimal("-1.00"),
                            contaService.calcularSaldoAtual(segundaConta));
                    throw new IllegalStateException("Falha sintética na segunda recorrência");
                })
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(),
                        eq(TipoNotificacao.ALERTA));

        assertThrows(IllegalStateException.class,
                () -> recorrenciaService.gerarLotePendenteAte(VENCIMENTO, 0L, 2));

        // Sem transação externa: os métodos abaixo consultam após o rollback.
        assertPendente(primeira, titular);
        assertPendente(segunda, titular);
        assertEquals(0L, lancamentoRepository.count());
        assertTrue(ocorrenciasAtivas(titular).isEmpty());
        assertEquals(0, total(primeiraConta).compareTo(BigDecimal.ZERO));
        assertEquals(0, total(segundaConta).compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("1.00"),
                contaService.calcularSaldoAtual(primeiraConta));
        assertEquals(new BigDecimal("1.00"),
                contaService.calcularSaldoAtual(segundaConta));

        // Reexecução explícita só depois da conferência das duas contas e agendas.
        ResultadoLoteProcessamento confirmada = recorrenciaService
                .gerarLotePendenteAte(VENCIMENTO, 0L, 2);

        assertEquals(2, confirmada.itensProcessados());
        assertEquals(2, confirmada.resultados());
        assertEquals(segunda.getId().longValue(), confirmada.ultimoId());
        assertAvancada(primeira, titular);
        assertAvancada(segunda, titular);
        List<LancamentoFinanceiro> lancamentos = ocorrenciasAtivas(titular);
        assertEquals(2, lancamentos.size());
        assertTrue(lancamentos.stream().allMatch(
                item -> item.getStatus() == StatusLancamento.EFETIVADO
                        && item.getOrigem() == OrigemLancamento.RECORRENCIA
                        && item.getDataLancamento().equals(VENCIMENTO)
                        && item.getValor().compareTo(new BigDecimal("2.00")) == 0));
        assertTrue(lancamentoRepository.existsByRecorrenciaIdAndDataLancamento(
                primeira.getId(), VENCIMENTO));
        assertTrue(lancamentoRepository.existsByRecorrenciaIdAndDataLancamento(
                segunda.getId(), VENCIMENTO));
        assertEquals(2L, lancamentoRepository.count());
        assertEquals(new BigDecimal("2.00"), total(primeiraConta));
        assertEquals(new BigDecimal("2.00"), total(segundaConta));
        assertEquals(new BigDecimal("-1.00"),
                contaService.calcularSaldoAtual(primeiraConta));
        assertEquals(new BigDecimal("-1.00"),
                contaService.calcularSaldoAtual(segundaConta));
        assertEquals(0, recorrenciaService.gerarLotePendenteAte(
                VENCIMENTO, 0L, 2).itensProcessados());
        assertEquals(2L, lancamentoRepository.count());
        verify(notificacaoService, times(4)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));
    }

    private Usuario usuario() {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail("recorrencia-lote-rollback@email.test");
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private ContaFinanceira conta(Usuario titular, String nome) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(titular);
        conta.setNome(nome);
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal("1.00"));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contaRepository.saveAndFlush(conta);
    }

    private RecorrenciaFinanceira recorrencia(
            Usuario titular, ContaFinanceira conta
    ) {
        RecorrenciaFinanceira recorrencia = new RecorrenciaFinanceira();
        recorrencia.setUsuario(titular);
        recorrencia.setConta(conta);
        recorrencia.setTipo(TipoLancamento.DESPESA);
        recorrencia.setCategoria(CategoriaFinanceira.ASSINATURAS);
        recorrencia.setDescricao("Despesa sintética " + conta.getNome());
        recorrencia.setValor(new BigDecimal("2.00"));
        recorrencia.setDiaDoMes(15);
        recorrencia.setDataInicio(LocalDate.of(2026, 1, 1));
        recorrencia.setProximaDataGeracao(VENCIMENTO);
        return recorrenciaRepository.saveAndFlush(recorrencia);
    }

    private RecorrenciaFinanceira buscar(
            RecorrenciaFinanceira recorrencia, Usuario titular
    ) {
        return recorrenciaRepository.findByIdAndUsuarioId(
                recorrencia.getId(), titular.getId()).orElseThrow();
    }

    private void assertPendente(RecorrenciaFinanceira recorrencia, Usuario titular) {
        RecorrenciaFinanceira persistida = buscar(recorrencia, titular);
        assertEquals(VENCIMENTO, persistida.getProximaDataGeracao());
        assertTrue(persistida.getAtiva());
        assertNull(persistida.getDataDesativacao());
    }

    private void assertAvancada(RecorrenciaFinanceira recorrencia, Usuario titular) {
        RecorrenciaFinanceira persistida = buscar(recorrencia, titular);
        assertEquals(PROXIMO, persistida.getProximaDataGeracao());
        assertTrue(persistida.getAtiva());
        assertNull(persistida.getDataDesativacao());
    }

    private List<LancamentoFinanceiro> ocorrenciasAtivas(Usuario titular) {
        return lancamentoRepository
                .findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                        titular.getId(), StatusLancamento.CANCELADO,
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));
    }

    private BigDecimal total(ContaFinanceira conta) {
        return lancamentoRepository.somarPorContaETiposNoPeriodo(
                conta.getId(), StatusLancamento.EFETIVADO,
                List.of(TipoLancamento.DESPESA),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));
    }
}
