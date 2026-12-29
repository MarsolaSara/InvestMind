package com.investmind.service;

import com.investmind.dto.TransferenciaCadastroDTO;
import com.investmind.dto.TransferenciaResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.TransferenciaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.StatusTransferencia;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoNotificacao;
import com.investmind.exception.LancamentoGerenciadoNaoPodeSerExcluidoException;
import com.investmind.exception.TransferenciaInconsistenteException;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.TransferenciaFinanceiraRepository;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// O mock de aviso cria outro contexto; o H2 exclusivo evita que create-drop
// apague tabelas de contextos que os demais testes ainda têm em cache.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-transferencia-atomicidade;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TransferenciaAtomicidadeIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private TransferenciaFinanceiraRepository transferenciaRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private ContaFinanceiraService contaService;
    @Autowired private LancamentoFinanceiroService lancamentoService;
    @Autowired private TransferenciaFinanceiraService transferenciaService;

    @MockitoBean private NotificacaoService notificacaoService;

    @Test
    void falhaNoAlertaReverteTransferenciaEDoisLancamentosSemAfetarAnterior() {
        Usuario titular = usuario("transferencia-rollback@email.test");

        ContaFinanceira origem = conta(titular, "Origem", "10.00");
        ContaFinanceira destino = conta(titular, "Destino", "5.00");
        String email = titular.getEmail();
        TransferenciaResponseDTO anterior = transferenciaService.cadastrar(
                email, pedido(origem, destino, "2.00", 10)
        );
        assertEquals(new BigDecimal("8.00"), contaService.calcularSaldoAtual(origem));
        assertEquals(new BigDecimal("7.00"), contaService.calcularSaldoAtual(destino));

        TransferenciaCadastroDTO tentativa = pedido(origem, destino, "10.00", 11);
        doThrow(new IllegalStateException("Falha sintética após débito e crédito"))
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));

        assertThrows(IllegalStateException.class,
                () -> transferenciaService.cadastrar(email, tentativa));

        assertEquals(1, quantidadeTransferencias(titular));
        assertEquals(anterior.getId(), transferenciaService.buscarPorId(
                email, anterior.getId()).getId());
        assertEquals(2, lancamentoRepository.findByTransferenciaIdAndStatusNot(
                anterior.getId(), StatusLancamento.CANCELADO).size());
        assertEquals(2, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("2.00"), total(origem,
                TipoLancamento.TRANSFERENCIA_SAIDA));
        assertEquals(new BigDecimal("2.00"), total(destino,
                TipoLancamento.TRANSFERENCIA_ENTRADA));
        assertEquals(new BigDecimal("8.00"), contaService.calcularSaldoAtual(origem));
        assertEquals(new BigDecimal("7.00"), contaService.calcularSaldoAtual(destino));

        // Apenas após conferir a ausência da tentativa no banco de teste.
        TransferenciaResponseDTO confirmada = transferenciaService.cadastrar(
                email, tentativa
        );

        assertEquals(StatusTransferencia.EFETIVADA, confirmada.getStatus());
        assertEquals(2, quantidadeTransferencias(titular));
        assertEquals(2, lancamentoRepository.findByTransferenciaIdAndStatusNot(
                confirmada.getId(), StatusLancamento.CANCELADO).size());
        assertEquals(4, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("12.00"), total(origem,
                TipoLancamento.TRANSFERENCIA_SAIDA));
        assertEquals(new BigDecimal("12.00"), total(destino,
                TipoLancamento.TRANSFERENCIA_ENTRADA));
        assertEquals(new BigDecimal("-2.00"), contaService.calcularSaldoAtual(origem));
        assertEquals(new BigDecimal("17.00"), contaService.calcularSaldoAtual(destino));
        verify(notificacaoService, times(2)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA)
        );
    }

    @Test
    void falhaNoAlertaDoEstornoReverteStatusDosDoisLadosEDaTransferencia() {
        Usuario titular = usuario("estorno-rollback@email.test");
        ContaFinanceira origem = conta(titular, "Origem estorno", "2.00");
        ContaFinanceira destino = conta(titular, "Destino estorno", "-1.00");
        String email = titular.getEmail();
        TransferenciaResponseDTO confirmada = transferenciaService.cadastrar(
                email, pedido(origem, destino, "1.00", 10)
        );
        Long id = confirmada.getId();
        List<Long> lancamentoIds = lancamentoRepository
                .findByTransferenciaIdAndStatusNot(id, StatusLancamento.CANCELADO)
                .stream().map(LancamentoFinanceiro::getId).toList();
        assertEquals(2, lancamentoIds.size());
        assertEquals(new BigDecimal("1.00"), contaService.calcularSaldoAtual(origem));
        assertEquals(new BigDecimal("0.00"), contaService.calcularSaldoAtual(destino));

        doThrow(new IllegalStateException("Falha sintética após estorno"))
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));

        assertThrows(IllegalStateException.class,
                () -> transferenciaService.cancelar(email, id));

        TransferenciaFinanceira gravada = transferenciaRepository
                .findByIdAndUsuarioId(id, titular.getId()).orElseThrow();
        assertEquals(StatusTransferencia.EFETIVADA, gravada.getStatus());
        assertNull(gravada.getDataCancelamento());
        for (Long lancamentoId : lancamentoIds) {
            LancamentoFinanceiro lancamento = lancamentoRepository
                    .findByIdAndUsuarioId(lancamentoId, titular.getId()).orElseThrow();
            assertEquals(StatusLancamento.EFETIVADO, lancamento.getStatus());
            assertNull(lancamento.getDataExclusao());
        }
        assertEquals(2, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("1.00"), total(origem,
                TipoLancamento.TRANSFERENCIA_SAIDA));
        assertEquals(new BigDecimal("1.00"), total(destino,
                TipoLancamento.TRANSFERENCIA_ENTRADA));
        assertEquals(new BigDecimal("1.00"), contaService.calcularSaldoAtual(origem));
        assertEquals(new BigDecimal("0.00"), contaService.calcularSaldoAtual(destino));

        // Só repetimos após confirmar que o estorno não foi gravado no H2.
        transferenciaService.cancelar(email, id);

        gravada = transferenciaRepository.findByIdAndUsuarioId(
                id, titular.getId()).orElseThrow();
        assertEquals(StatusTransferencia.CANCELADA, gravada.getStatus());
        assertNotNull(gravada.getDataCancelamento());
        for (Long lancamentoId : lancamentoIds) {
            LancamentoFinanceiro lancamento = lancamentoRepository
                    .findByIdAndUsuarioId(lancamentoId, titular.getId()).orElseThrow();
            assertEquals(StatusLancamento.CANCELADO, lancamento.getStatus());
            assertNotNull(lancamento.getDataExclusao());
        }
        assertTrue(lancamentoRepository.findByTransferenciaIdAndStatusNot(
                id, StatusLancamento.CANCELADO).isEmpty());
        assertEquals(0, quantidadeTransferencias(titular));
        assertEquals(0, quantidadeLancamentos(titular));
        assertEquals(0, total(origem,
                TipoLancamento.TRANSFERENCIA_SAIDA).compareTo(BigDecimal.ZERO));
        assertEquals(0, total(destino,
                TipoLancamento.TRANSFERENCIA_ENTRADA).compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("2.00"), contaService.calcularSaldoAtual(origem));
        assertEquals(new BigDecimal("-1.00"), contaService.calcularSaldoAtual(destino));
        verify(notificacaoService, times(2)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA)
        );
    }

    @Test
    void estornoRecusaParDeMesmoTitularComValorDivergenteNoH2() {
        Usuario titular = usuario("transferencia-inconsistente@email.test");
        ContaFinanceira origem = conta(titular, "Origem divergente", "10.00");
        ContaFinanceira destino = conta(titular, "Destino divergente", "5.00");
        TransferenciaResponseDTO confirmada = transferenciaService.cadastrar(
                titular.getEmail(), pedido(origem, destino, "2.00", 10)
        );
        List<LancamentoFinanceiro> lancamentos = lancamentoRepository
                .findByTransferenciaIdAndStatusNot(
                        confirmada.getId(), StatusLancamento.CANCELADO
                );
        assertEquals(2, lancamentos.size());
        LancamentoFinanceiro entrada = lancamentos.stream()
                .filter(lancamento -> lancamento.getTipo()
                        == TipoLancamento.TRANSFERENCIA_ENTRADA)
                .findFirst().orElseThrow();
        // Apenas dados sintéticos do H2 exclusivo: simula ledger legado incoerente.
        entrada.setValor(new BigDecimal("3.00"));
        lancamentoRepository.saveAndFlush(entrada);
        BigDecimal saldoOrigem = contaService.calcularSaldoAtual(origem);
        BigDecimal saldoDestino = contaService.calcularSaldoAtual(destino);

        assertThrows(TransferenciaInconsistenteException.class,
                () -> transferenciaService.cancelar(
                        titular.getEmail(), confirmada.getId()
                ));

        TransferenciaFinanceira gravada = transferenciaRepository
                .findByIdAndUsuarioId(confirmada.getId(), titular.getId()).orElseThrow();
        assertEquals(StatusTransferencia.EFETIVADA, gravada.getStatus());
        assertNull(gravada.getDataCancelamento());
        for (LancamentoFinanceiro lancamento : lancamentos) {
            LancamentoFinanceiro persistido = lancamentoRepository.findByIdAndUsuarioId(
                    lancamento.getId(), titular.getId()).orElseThrow();
            assertEquals(StatusLancamento.EFETIVADO, persistido.getStatus());
            assertNull(persistido.getDataExclusao());
        }
        assertEquals(2, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("2.00"), total(origem,
                TipoLancamento.TRANSFERENCIA_SAIDA));
        assertEquals(new BigDecimal("3.00"), total(destino,
                TipoLancamento.TRANSFERENCIA_ENTRADA));
        assertEquals(saldoOrigem, contaService.calcularSaldoAtual(origem));
        assertEquals(saldoDestino, contaService.calcularSaldoAtual(destino));
    }

    @Test
    void exclusaoManualRecusaLinhaVinculadaATransferenciaSemAlterarSaldosNoH2() {
        Usuario titular = usuario("transferencia-manual-inconsistente@email.test");
        ContaFinanceira origem = conta(titular, "Origem manual", "10.00");
        ContaFinanceira destino = conta(titular, "Destino manual", "5.00");
        TransferenciaResponseDTO confirmada = transferenciaService.cadastrar(
                titular.getEmail(), pedido(origem, destino, "2.00", 10)
        );
        List<LancamentoFinanceiro> lancamentos = lancamentoRepository
                .findByTransferenciaIdAndStatusNot(
                        confirmada.getId(), StatusLancamento.CANCELADO
                );
        assertEquals(2, lancamentos.size());
        LancamentoFinanceiro entrada = lancamentos.stream()
                .filter(item -> item.getTipo() == TipoLancamento.TRANSFERENCIA_ENTRADA)
                .findFirst().orElseThrow();
        // Somente no H2 isolado: origem e tipo manuais com vínculo de transferência.
        entrada.setOrigem(OrigemLancamento.MANUAL);
        entrada.setTipo(TipoLancamento.RECEITA);
        lancamentoRepository.saveAndFlush(entrada);
        BigDecimal saldoOrigem = contaService.calcularSaldoAtual(origem);
        BigDecimal saldoDestino = contaService.calcularSaldoAtual(destino);
        assertEquals(new BigDecimal("8.00"), saldoOrigem);
        assertEquals(new BigDecimal("7.00"), saldoDestino);

        assertThrows(LancamentoGerenciadoNaoPodeSerExcluidoException.class,
                () -> lancamentoService.excluir(titular.getEmail(), entrada.getId()));

        TransferenciaFinanceira gravada = transferenciaRepository
                .findByIdAndUsuarioId(confirmada.getId(), titular.getId()).orElseThrow();
        assertEquals(StatusTransferencia.EFETIVADA, gravada.getStatus());
        assertNull(gravada.getDataCancelamento());
        LancamentoFinanceiro saida = lancamentos.stream()
                .filter(item -> item.getTipo() == TipoLancamento.TRANSFERENCIA_SAIDA)
                .findFirst().orElseThrow();
        LancamentoFinanceiro saidaPersistida = lancamentoRepository.findByIdAndUsuarioId(
                saida.getId(), titular.getId()).orElseThrow();
        assertEquals(OrigemLancamento.TRANSFERENCIA, saidaPersistida.getOrigem());
        assertEquals(TipoLancamento.TRANSFERENCIA_SAIDA, saidaPersistida.getTipo());
        assertEquals(StatusLancamento.EFETIVADO, saidaPersistida.getStatus());
        assertEquals(new BigDecimal("2.00"), saidaPersistida.getValor());
        assertNull(saidaPersistida.getDataExclusao());
        LancamentoFinanceiro entradaPersistida = lancamentoRepository.findByIdAndUsuarioId(
                entrada.getId(), titular.getId()).orElseThrow();
        assertEquals(OrigemLancamento.MANUAL, entradaPersistida.getOrigem());
        assertEquals(TipoLancamento.RECEITA, entradaPersistida.getTipo());
        assertEquals(StatusLancamento.EFETIVADO, entradaPersistida.getStatus());
        assertEquals(new BigDecimal("2.00"), entradaPersistida.getValor());
        assertNull(entradaPersistida.getDataExclusao());
        assertEquals(2, lancamentoRepository.findByTransferenciaIdAndStatusNot(
                confirmada.getId(), StatusLancamento.CANCELADO).size());
        assertEquals(1, quantidadeTransferencias(titular));
        assertEquals(2, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("2.00"), total(origem,
                TipoLancamento.TRANSFERENCIA_SAIDA));
        assertEquals(new BigDecimal("2.00"), total(destino,
                TipoLancamento.RECEITA));
        assertEquals(saldoOrigem, contaService.calcularSaldoAtual(origem));
        assertEquals(saldoDestino, contaService.calcularSaldoAtual(destino));
    }

    private Usuario usuario(String email) {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail(email);
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private ContaFinanceira conta(Usuario titular, String nome, String saldoInicial) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(titular);
        conta.setNome(nome);
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal(saldoInicial));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contaRepository.saveAndFlush(conta);
    }

    private TransferenciaCadastroDTO pedido(
            ContaFinanceira origem, ContaFinanceira destino,
            String valor, int dia
    ) {
        TransferenciaCadastroDTO dto = new TransferenciaCadastroDTO();
        dto.setContaOrigemId(origem.getId());
        dto.setContaDestinoId(destino.getId());
        dto.setValor(new BigDecimal(valor));
        dto.setDescricao("Transferência sintética");
        dto.setDataTransferencia(LocalDate.of(2026, 1, dia));
        return dto;
    }

    private int quantidadeTransferencias(Usuario titular) {
        return transferenciaRepository
                .findByUsuarioIdAndStatusNotAndDataTransferenciaBetweenOrderByDataTransferenciaDesc(
                        titular.getId(), StatusTransferencia.CANCELADA,
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)
                ).size();
    }

    private int quantidadeLancamentos(Usuario titular) {
        return lancamentoRepository
                .findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                        titular.getId(), StatusLancamento.CANCELADO,
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)
                ).size();
    }

    private BigDecimal total(ContaFinanceira conta, TipoLancamento tipo) {
        return lancamentoRepository.somarPorContaETiposNoPeriodo(
                conta.getId(), StatusLancamento.EFETIVADO, List.of(tipo),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)
        );
    }
}
