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
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// O mock de aviso usa contexto próprio; H2 exclusivo evita colisão de create-drop.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-recorrencia-atomicidade;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RecorrenciaAtomicidadeIntegrationTest {

    private static final LocalDate DEZEMBRO = LocalDate.of(2025, 12, 15);
    private static final LocalDate JANEIRO = LocalDate.of(2026, 1, 15);
    private static final LocalDate FEVEREIRO = LocalDate.of(2026, 2, 15);

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private RecorrenciaFinanceiraRepository recorrenciaRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private ContaFinanceiraService contaService;
    @Autowired private RecorrenciaFinanceiraService recorrenciaService;

    @MockitoBean private NotificacaoService notificacaoService;

    @Test
    void alertaFalhoReverteDuasOcorrenciasECursorSemAfetarAnterior() {
        Usuario titular = usuario();
        ContaFinanceira conta = conta(titular);
        RecorrenciaFinanceira recorrencia = recorrencia(titular, conta);
        LancamentoFinanceiro anterior = ocorrenciaAnterior(titular, conta, recorrencia);
        assertEquals(new BigDecimal("4.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(1, ocorrenciasAtivas(titular).size());

        doAnswer(invocation -> {
                    assertEquals(3L, lancamentoRepository.count());
                    RecorrenciaFinanceira emProcessamento = recorrenciaRepository
                            .findByIdAndUsuarioId(
                                    recorrencia.getId(), titular.getId()).orElseThrow();
                    assertEquals(LocalDate.of(2026, 3, 15),
                            emProcessamento.getProximaDataGeracao());
                    assertEquals(new BigDecimal("-2.00"),
                            contaService.calcularSaldoAtual(conta));
                    throw new IllegalStateException("Falha sintética após geração e cursor");
                })
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(),
                        eq(TipoNotificacao.ALERTA));

        assertThrows(IllegalStateException.class,
                () -> recorrenciaService.gerarLotePendenteAte(FEVEREIRO, 0L, 10));

        // Consultas após o rollback da transação do serviço, sem @Transactional no teste.
        RecorrenciaFinanceira aposFalha = recorrenciaRepository.findByIdAndUsuarioId(
                recorrencia.getId(), titular.getId()).orElseThrow();
        assertEquals(JANEIRO, aposFalha.getProximaDataGeracao());
        assertTrue(aposFalha.getAtiva());
        assertNull(aposFalha.getDataDesativacao());
        List<LancamentoFinanceiro> preservadas = ocorrenciasAtivas(titular);
        assertEquals(1, preservadas.size());
        assertEquals(anterior.getId(), preservadas.getFirst().getId());
        assertEquals(StatusLancamento.EFETIVADO, preservadas.getFirst().getStatus());
        assertEquals(DEZEMBRO, preservadas.getFirst().getDataLancamento());
        assertEquals(1L, lancamentoRepository.count());
        assertEquals(0, totalNovas(conta).compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("4.00"), contaService.calcularSaldoAtual(conta));

        // Só executa de novo após comprovar que não houve gravação parcial no H2.
        ResultadoLoteProcessamento confirmada = recorrenciaService
                .gerarLotePendenteAte(FEVEREIRO, 0L, 10);

        assertEquals(1, confirmada.itensProcessados());
        assertEquals(2, confirmada.resultados());
        assertEquals(recorrencia.getId().longValue(), confirmada.ultimoId());
        RecorrenciaFinanceira aposSucesso = recorrenciaRepository.findByIdAndUsuarioId(
                recorrencia.getId(), titular.getId()).orElseThrow();
        assertEquals(LocalDate.of(2026, 3, 15), aposSucesso.getProximaDataGeracao());
        assertTrue(aposSucesso.getAtiva());
        assertNull(aposSucesso.getDataDesativacao());
        List<LancamentoFinanceiro> lancamentos = ocorrenciasAtivas(titular);
        assertEquals(List.of(FEVEREIRO, JANEIRO, DEZEMBRO), lancamentos.stream()
                .map(LancamentoFinanceiro::getDataLancamento).toList());
        assertEquals(anterior.getId(), lancamentos.get(2).getId());
        assertTrue(lancamentos.stream().allMatch(
                item -> item.getStatus() == StatusLancamento.EFETIVADO
                        && item.getOrigem() == OrigemLancamento.RECORRENCIA));
        assertEquals(3L, lancamentoRepository.count());
        assertEquals(new BigDecimal("6.00"), totalNovas(conta));
        assertEquals(new BigDecimal("-2.00"), contaService.calcularSaldoAtual(conta));

        assertEquals(0, recorrenciaService.gerarLotePendenteAte(
                FEVEREIRO, 0L, 10).itensProcessados());
        assertEquals(3L, lancamentoRepository.count());
        verify(notificacaoService, times(2)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));
    }

    private Usuario usuario() {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail("recorrencia-rollback@email.test");
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private ContaFinanceira conta(Usuario titular) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(titular);
        conta.setNome("Conta sintética");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal("5.00"));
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
        recorrencia.setDescricao("Despesa sintética");
        recorrencia.setValor(new BigDecimal("3.00"));
        recorrencia.setDiaDoMes(15);
        recorrencia.setDataInicio(LocalDate.of(2025, 12, 1));
        recorrencia.setProximaDataGeracao(JANEIRO);
        return recorrenciaRepository.saveAndFlush(recorrencia);
    }

    private LancamentoFinanceiro ocorrenciaAnterior(
            Usuario titular, ContaFinanceira conta, RecorrenciaFinanceira recorrencia
    ) {
        LancamentoFinanceiro anterior = new LancamentoFinanceiro();
        anterior.setUsuario(titular);
        anterior.setConta(conta);
        anterior.setRecorrencia(recorrencia);
        anterior.setTipo(TipoLancamento.DESPESA);
        anterior.setCategoria(CategoriaFinanceira.ASSINATURAS);
        anterior.setDescricao("Ocorrência já confirmada");
        anterior.setValor(new BigDecimal("1.00"));
        anterior.setDataLancamento(DEZEMBRO);
        anterior.setOrigem(OrigemLancamento.RECORRENCIA);
        anterior.setReferenciaExterna("RECORRENCIA:" + recorrencia.getId() + ":" + DEZEMBRO);
        return lancamentoRepository.saveAndFlush(anterior);
    }

    private List<LancamentoFinanceiro> ocorrenciasAtivas(Usuario titular) {
        return lancamentoRepository
                .findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                        titular.getId(), StatusLancamento.CANCELADO,
                        LocalDate.of(2025, 12, 1), LocalDate.of(2026, 2, 28));
    }

    private BigDecimal totalNovas(ContaFinanceira conta) {
        return lancamentoRepository.somarPorContaETiposNoPeriodo(
                conta.getId(), StatusLancamento.EFETIVADO,
                List.of(TipoLancamento.DESPESA),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28));
    }
}
