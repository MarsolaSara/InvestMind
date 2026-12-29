package com.investmind.service;

import com.investmind.dto.LancamentoFinanceiroCadastroDTO;
import com.investmind.dto.OrcamentoMensalAtualizacaoDTO;
import com.investmind.dto.OrcamentoMensalCadastroDTO;
import com.investmind.dto.OrcamentoMensalResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.OrcamentoMensal;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.StatusOrcamentoMensal;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoNotificacao;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.OrcamentoMensalRepository;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// Consultas após cada falha não participam da transação do serviço.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-orcamento-atomicidade;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class OrcamentoMensalAtomicidadeIntegrationTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 1, 1);
    private static final LocalDate FIM = LocalDate.of(2026, 1, 31);

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private OrcamentoMensalRepository orcamentoRepository;
    @Autowired private ContaFinanceiraService contaService;
    @Autowired private LancamentoFinanceiroService lancamentoService;
    @Autowired private OrcamentoMensalService orcamentoService;

    @MockitoBean private NotificacaoService notificacaoService;

    @Test
    void avisoFalhoReverteNovoOrcamentoMasPreservaDespesaAnterior() {
        Usuario titular = usuario("orcamento-criacao-rollback@email.test");
        ContaFinanceira conta = conta(titular);
        lancamentoService.cadastrar(titular.getEmail(), despesa(conta));
        assertEquals(new BigDecimal("50.00"), saldo(conta));
        OrcamentoMensalCadastroDTO pedido = cadastro("40.00");

        doAnswer(invocation -> {
                    List<OrcamentoMensal> emCriacao = orcamentos(titular);
                    assertEquals(1, emCriacao.size());
                    assertEquals(new BigDecimal("40.00"),
                            emCriacao.getFirst().getValorLimite());
                    assertEquals(new BigDecimal("50.00"), consumo(titular));
                    throw new IllegalStateException("Falha sintética no alerta do novo orçamento");
                })
                .doNothing()
                .when(notificacaoService)
                .criarSeNaoExistir(any(Usuario.class), anyString(), anyString(),
                        eq(TipoNotificacao.RISCO), anyString());

        assertEquals("Falha sintética no alerta do novo orçamento",
                assertThrows(IllegalStateException.class,
                        () -> orcamentoService.cadastrar(titular.getEmail(), pedido))
                        .getMessage());

        assertTrue(orcamentos(titular).isEmpty());
        assertEquals(1, lancamentos(titular));
        assertEquals(new BigDecimal("50.00"), consumo(titular));
        assertEquals(new BigDecimal("50.00"), saldo(conta));

        // Apenas depois de conferir a ausência do orçamento no H2.
        OrcamentoMensalResponseDTO confirmado = orcamentoService.cadastrar(
                titular.getEmail(), pedido);
        assertEquals(StatusOrcamentoMensal.EXCEDIDO, confirmado.status());
        assertEquals(new BigDecimal("40.00"), confirmado.valorLimite());
        assertEquals(new BigDecimal("50.00"), confirmado.valorConsumido());
        assertEquals(1, orcamentos(titular).size());
        assertEquals(1, lancamentos(titular));
        assertEquals(new BigDecimal("50.00"), saldo(conta));
        verify(notificacaoService, times(2)).criarSeNaoExistir(
                any(Usuario.class), anyString(), anyString(),
                eq(TipoNotificacao.RISCO), anyString());
    }

    @Test
    void avisoFalhoReverteLimiteAnteriorSemPerderDespesa() {
        Usuario titular = usuario("orcamento-limite-rollback@email.test");
        ContaFinanceira conta = conta(titular);
        OrcamentoMensalResponseDTO anterior = orcamentoService.cadastrar(
                titular.getEmail(), cadastro("100.00"));
        lancamentoService.cadastrar(titular.getEmail(), despesa(conta));
        assertEquals(new BigDecimal("50.00"), saldo(conta));
        OrcamentoMensalAtualizacaoDTO pedido = new OrcamentoMensalAtualizacaoDTO();
        pedido.setValorLimite(new BigDecimal("40.00"));

        doAnswer(invocation -> {
                    OrcamentoMensal emAtualizacao = orcamentoRepository
                            .findByIdAndUsuarioId(anterior.id(), titular.getId())
                            .orElseThrow();
                    assertEquals(new BigDecimal("40.00"), emAtualizacao.getValorLimite());
                    assertEquals(new BigDecimal("50.00"), consumo(titular));
                    throw new IllegalStateException("Falha sintética no alerta do novo limite");
                })
                .doNothing()
                .when(notificacaoService)
                .criarSeNaoExistir(any(Usuario.class), anyString(), anyString(),
                        eq(TipoNotificacao.RISCO), anyString());

        assertEquals("Falha sintética no alerta do novo limite",
                assertThrows(IllegalStateException.class,
                        () -> orcamentoService.atualizar(
                                titular.getEmail(), anterior.id(), pedido))
                        .getMessage());

        OrcamentoMensalResponseDTO preservado = orcamentoService.buscar(
                titular.getEmail(), anterior.id());
        assertEquals(new BigDecimal("100.00"), preservado.valorLimite());
        assertEquals(new BigDecimal("50.00"), preservado.valorConsumido());
        assertEquals(StatusOrcamentoMensal.DENTRO_DO_LIMITE, preservado.status());
        assertEquals(1, orcamentos(titular).size());
        assertEquals(1, lancamentos(titular));
        assertEquals(new BigDecimal("50.00"), saldo(conta));

        // Alteração explícita só após conferir a preservação do limite antigo.
        OrcamentoMensalResponseDTO confirmado = orcamentoService.atualizar(
                titular.getEmail(), anterior.id(), pedido);
        assertEquals(anterior.id(), confirmado.id());
        assertEquals(new BigDecimal("40.00"), confirmado.valorLimite());
        assertEquals(StatusOrcamentoMensal.EXCEDIDO, confirmado.status());
        assertEquals(1, orcamentos(titular).size());
        assertEquals(1, lancamentos(titular));
        assertEquals(new BigDecimal("50.00"), saldo(conta));
        verify(notificacaoService, times(2)).criarSeNaoExistir(
                any(Usuario.class), anyString(), anyString(),
                eq(TipoNotificacao.RISCO), anyString());
    }

    private Usuario usuario(String email) {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail(email);
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private ContaFinanceira conta(Usuario titular) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(titular);
        conta.setNome("Conta sintética");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal("100.00"));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contaRepository.saveAndFlush(conta);
    }

    private LancamentoFinanceiroCadastroDTO despesa(ContaFinanceira conta) {
        LancamentoFinanceiroCadastroDTO dto = new LancamentoFinanceiroCadastroDTO();
        dto.setContaId(conta.getId());
        dto.setTipo(TipoLancamento.DESPESA);
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setDescricao("Despesa sintética");
        dto.setValor(new BigDecimal("50.00"));
        dto.setDataLancamento(LocalDate.of(2026, 1, 10));
        return dto;
    }

    private OrcamentoMensalCadastroDTO cadastro(String valorLimite) {
        OrcamentoMensalCadastroDTO dto = new OrcamentoMensalCadastroDTO();
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setAno(2026);
        dto.setMes(1);
        dto.setValorLimite(new BigDecimal(valorLimite));
        return dto;
    }

    private List<OrcamentoMensal> orcamentos(Usuario titular) {
        return orcamentoRepository
                .findByUsuarioIdAndAnoAndMesAndAtivoTrueOrderByCategoriaAsc(
                        titular.getId(), 2026, 1);
    }

    private int lancamentos(Usuario titular) {
        return lancamentoRepository
                .findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                        titular.getId(), StatusLancamento.CANCELADO, INICIO, FIM)
                .size();
    }

    private BigDecimal consumo(Usuario titular) {
        return lancamentoRepository.somarPorUsuarioCategoriaTipoEPeriodo(
                titular.getId(), CategoriaFinanceira.EDUCACAO, TipoLancamento.DESPESA,
                StatusLancamento.EFETIVADO, INICIO, FIM);
    }

    private BigDecimal saldo(ContaFinanceira conta) {
        return contaService.calcularSaldoAtual(conta);
    }
}
