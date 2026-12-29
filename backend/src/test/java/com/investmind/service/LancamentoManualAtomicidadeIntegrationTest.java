package com.investmind.service;

import com.investmind.dto.LancamentoFinanceiroCadastroDTO;
import com.investmind.dto.LancamentoFinanceiroResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoNotificacao;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// O mock de alerta usa contexto próprio; H2 exclusivo evita create-drop cruzado.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-lancamento-manual-atomicidade;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LancamentoManualAtomicidadeIntegrationTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 1, 1);
    private static final LocalDate FIM = LocalDate.of(2026, 1, 31);

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private ContaFinanceiraService contaService;
    @Autowired private LancamentoFinanceiroService lancamentoService;

    @MockitoBean private NotificacaoService notificacaoService;

    @Test
    void alertaFalhoNaDespesaReverteLancamentoNovoEPreservaAnterior() {
        Usuario titular = usuario("despesa-rollback@email.test");
        ContaFinanceira conta = conta(titular, "10.00");
        LancamentoFinanceiroResponseDTO anterior = lancamentoService.cadastrar(
                titular.getEmail(), pedido(conta, TipoLancamento.DESPESA,
                        CategoriaFinanceira.MORADIA, "2.00", 10));
        assertEquals(new BigDecimal("8.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(1, ativos(titular).size());
        LancamentoFinanceiroCadastroDTO tentativa = pedido(
                conta, TipoLancamento.DESPESA,
                CategoriaFinanceira.MORADIA, "10.00", 11);

        doAnswer(invocation -> {
                    assertEquals(2, ativos(titular).size());
                    assertEquals(new BigDecimal("12.00"),
                            total(conta, TipoLancamento.DESPESA));
                    assertEquals(new BigDecimal("-2.00"),
                            contaService.calcularSaldoAtual(conta));
                    throw new IllegalStateException("Falha sintética após despesa");
                })
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(),
                        eq(TipoNotificacao.ALERTA));

        assertThrows(IllegalStateException.class,
                () -> lancamentoService.cadastrar(titular.getEmail(), tentativa));

        // Leituras após o rollback do serviço: o teste não possui transação externa.
        LancamentoFinanceiro preservado = lancamentoRepository.findByIdAndUsuarioId(
                anterior.getId(), titular.getId()).orElseThrow();
        assertEquals(StatusLancamento.EFETIVADO, preservado.getStatus());
        assertNull(preservado.getDataExclusao());
        assertEquals(1, ativos(titular).size());
        assertEquals(anterior.getId(), ativos(titular).getFirst().getId());
        assertEquals(new BigDecimal("2.00"), total(conta, TipoLancamento.DESPESA));
        assertEquals(new BigDecimal("8.00"), contaService.calcularSaldoAtual(conta));

        // Nova tentativa explícita só após conferir a ausência da despesa incerta no H2.
        LancamentoFinanceiroResponseDTO confirmada = lancamentoService.cadastrar(
                titular.getEmail(), tentativa);
        assertNotNull(confirmada.getId());
        assertEquals(StatusLancamento.EFETIVADO, confirmada.getStatus());
        assertEquals(OrigemLancamento.MANUAL, confirmada.getOrigem());
        assertEquals(2, ativos(titular).size());
        assertEquals(new BigDecimal("12.00"), total(conta, TipoLancamento.DESPESA));
        assertEquals(new BigDecimal("-2.00"), contaService.calcularSaldoAtual(conta));
        verify(notificacaoService, times(2)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));
    }

    @Test
    void alertaFalhoNoCancelamentoReverteStatusESaldoDaReceita() {
        Usuario titular = usuario("receita-estorno-rollback@email.test");
        ContaFinanceira conta = conta(titular, "-1.00");
        LancamentoFinanceiroResponseDTO receita = lancamentoService.cadastrar(
                titular.getEmail(), pedido(conta, TipoLancamento.RECEITA,
                        CategoriaFinanceira.SALARIO, "2.00", 10));
        assertEquals(new BigDecimal("1.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(1, ativos(titular).size());

        doAnswer(invocation -> {
                    LancamentoFinanceiro emCancelamento = lancamentoRepository
                            .findByIdAndUsuarioId(receita.getId(), titular.getId())
                            .orElseThrow();
                    assertEquals(StatusLancamento.CANCELADO,
                            emCancelamento.getStatus());
                    assertNotNull(emCancelamento.getDataExclusao());
                    assertEquals(0, ativos(titular).size());
                    assertEquals(new BigDecimal("-1.00"),
                            contaService.calcularSaldoAtual(conta));
                    throw new IllegalStateException("Falha sintética após cancelamento");
                })
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(),
                        eq(TipoNotificacao.ALERTA));

        assertThrows(IllegalStateException.class,
                () -> lancamentoService.excluir(titular.getEmail(), receita.getId()));

        LancamentoFinanceiro preservada = lancamentoRepository.findByIdAndUsuarioId(
                receita.getId(), titular.getId()).orElseThrow();
        assertEquals(StatusLancamento.EFETIVADO, preservada.getStatus());
        assertNull(preservada.getDataExclusao());
        assertEquals(1, ativos(titular).size());
        assertEquals(new BigDecimal("2.00"), total(conta, TipoLancamento.RECEITA));
        assertEquals(new BigDecimal("1.00"), contaService.calcularSaldoAtual(conta));

        // Estorno explícito somente depois da conferência do registro efetivado.
        lancamentoService.excluir(titular.getEmail(), receita.getId());

        LancamentoFinanceiro cancelada = lancamentoRepository.findByIdAndUsuarioId(
                receita.getId(), titular.getId()).orElseThrow();
        assertEquals(StatusLancamento.CANCELADO, cancelada.getStatus());
        assertNotNull(cancelada.getDataExclusao());
        assertEquals(0, ativos(titular).size());
        assertEquals(0, total(conta, TipoLancamento.RECEITA).compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("-1.00"), contaService.calcularSaldoAtual(conta));
        verify(notificacaoService, times(2)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));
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
        conta.setNome("Conta sintética");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal(saldoInicial));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contaRepository.saveAndFlush(conta);
    }

    private LancamentoFinanceiroCadastroDTO pedido(
            ContaFinanceira conta, TipoLancamento tipo,
            CategoriaFinanceira categoria, String valor, int dia
    ) {
        LancamentoFinanceiroCadastroDTO dto = new LancamentoFinanceiroCadastroDTO();
        dto.setContaId(conta.getId());
        dto.setTipo(tipo);
        dto.setCategoria(categoria);
        dto.setDescricao("Lançamento sintético");
        dto.setValor(new BigDecimal(valor));
        dto.setDataLancamento(LocalDate.of(2026, 1, dia));
        return dto;
    }

    private List<LancamentoFinanceiro> ativos(Usuario titular) {
        return lancamentoRepository
                .findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                        titular.getId(), StatusLancamento.CANCELADO, INICIO, FIM);
    }

    private BigDecimal total(ContaFinanceira conta, TipoLancamento tipo) {
        return lancamentoRepository.somarPorContaETiposNoPeriodo(
                conta.getId(), StatusLancamento.EFETIVADO,
                List.of(tipo), INICIO, FIM);
    }
}
