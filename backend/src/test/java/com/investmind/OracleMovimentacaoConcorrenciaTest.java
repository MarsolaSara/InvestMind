package com.investmind;

import com.investmind.dto.MovimentacaoCadastroDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Investimento;
import com.investmind.entity.Usuario;
import com.investmind.enums.Role;
import com.investmind.enums.TipoAtivo;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.exception.SaldoInsuficienteException;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.service.MovimentacaoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Teste opt-in: as transações concorrentes fazem commit somente em schema descartável. */
@SpringBootTest
@ActiveProfiles("oracle-test")
@EnabledIfEnvironmentVariable(named = "RUN_ORACLE_CONCURRENCY_TESTS", matches = "true")
class OracleMovimentacaoConcorrenciaTest {

    @DynamicPropertySource
    static void exigirSchemaLocalDescartavel(DynamicPropertyRegistry registry) {
        OracleTestSchemaGuard.configurar(registry, "INV_RACE_");
    }

    @Autowired private UsuarioRepository usuarios;
    @Autowired private ContaFinanceiraRepository contas;
    @Autowired private InvestimentoRepository investimentos;
    @Autowired private MovimentacaoService movimentacaoService;
    @Autowired private TransactionTemplate transacoes;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @Timeout(90)
    void mesmaChaveConcorrenteCriaUmaMovimentacaoEUmLancamento() throws Exception {
        Fixture fixture = criarFixture();
        String chave = "compra-" + UUID.randomUUID();

        List<Long> ids = executarSobBloqueio(fixture.investimentoId(), () ->
                movimentacaoService.registrar(fixture.email(), fixture.investimentoId(),
                        operacao(fixture.contaId(), TipoMovimentacao.COMPRA), chave).getId());

        assertNotNull(ids.get(0));
        assertEquals(ids.get(0), ids.get(1));
        assertEquals(1L, contarMovimentacoes(fixture.investimentoId()));
        assertEquals(1L, contarLancamentos(fixture.investimentoId()));
        assertEquals(0, quantidade(fixture.investimentoId()).compareTo(new BigDecimal("2")));
    }

    @Test
    @Timeout(90)
    void duasVendasConcorrentesNaoPermitemPosicaoNegativaNemLancamentoExtra() throws Exception {
        Fixture fixture = criarFixture();

        List<ResultadoVenda> resultados = executarSobBloqueio(fixture.investimentoId(), () -> {
            try {
                return new ResultadoVenda(movimentacaoService.registrar(
                        fixture.email(), fixture.investimentoId(),
                        operacao(fixture.contaId(), TipoMovimentacao.VENDA),
                        "venda-" + UUID.randomUUID()).getId(), null);
            } catch (SaldoInsuficienteException erro) {
                return new ResultadoVenda(null, erro);
            }
        });

        assertEquals(1, resultados.stream().filter(item -> item.id() != null).count());
        assertEquals(1, resultados.stream().filter(item -> item.erro() != null).count());
        assertEquals(1L, contarMovimentacoes(fixture.investimentoId()));
        assertEquals(1L, contarLancamentos(fixture.investimentoId()));
        assertEquals(0, quantidade(fixture.investimentoId()).compareTo(BigDecimal.ZERO));
    }

    private Fixture criarFixture() {
        return transacoes.execute(status -> {
            Usuario usuario = new Usuario();
            usuario.setNome("Teste Oracle de concorrência");
            usuario.setEmail("race-" + UUID.randomUUID() + "@example.test");
            usuario.setSenha("hash-sintetico-sem-login");
            usuario.setAtivo(true);
            usuario.setEmailVerificado(true);
            usuario.setRole(Role.USER);
            usuario = usuarios.saveAndFlush(usuario);

            ContaFinanceira conta = new ContaFinanceira();
            conta.setUsuario(usuario);
            conta.setNome("Conta sintética");
            conta.setTipo(TipoContaFinanceira.CORRENTE);
            conta.setSaldoInicial(new BigDecimal("1000.00"));
            conta.setDataSaldoInicial(LocalDate.of(2026, 1, 1));
            conta = contas.saveAndFlush(conta);

            Investimento investimento = new Investimento();
            investimento.setUsuario(usuario);
            investimento.setTicker("RACE1");
            investimento.setNome("Posição sintética");
            investimento.setTipoAtivo(TipoAtivo.RENDA_FIXA);
            investimento.setQuantidade(BigDecimal.ONE);
            investimento.setPrecoMedio(new BigDecimal("10.00"));
            investimento.setDataCompra(LocalDate.of(2026, 1, 1));
            investimento = investimentos.saveAndFlush(investimento);
            return new Fixture(usuario.getEmail(), conta.getId(), investimento.getId());
        });
    }

    private MovimentacaoCadastroDTO operacao(Long contaId, TipoMovimentacao tipo) {
        MovimentacaoCadastroDTO dto = new MovimentacaoCadastroDTO();
        dto.setContaId(contaId);
        dto.setTipo(tipo);
        dto.setQuantidade(BigDecimal.ONE);
        dto.setPrecoUnitario(new BigDecimal("12.00"));
        return dto;
    }

    private <T> List<T> executarSobBloqueio(Long investimentoId, Callable<T> operacao)
            throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch iniciaram = new CountDownLatch(2);
        List<Future<T>> tarefas = new ArrayList<>(2);
        try {
            transacoes.executeWithoutResult(status -> {
                // A linha fica travada nesta conexão até o commit. As chamadas do serviço
                // começam em outras duas transações e devem esperar pelo lock real do Oracle.
                assertEquals(investimentoId, jdbc.queryForObject(
                        "SELECT id FROM investimentos WHERE id = ? FOR UPDATE",
                        Long.class, investimentoId));
                for (int indice = 0; indice < 2; indice++) {
                    tarefas.add(executor.submit(() -> {
                        iniciaram.countDown();
                        return operacao.call();
                    }));
                }
                try {
                    assertTrue(iniciaram.await(10, TimeUnit.SECONDS));
                    for (Future<T> tarefa : tarefas) {
                        assertThrows(TimeoutException.class,
                                () -> tarefa.get(300, TimeUnit.MILLISECONDS));
                    }
                } catch (InterruptedException erro) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("Teste de concorrência interrompido", erro);
                }
            });
            return List.of(tarefas.get(0).get(30, TimeUnit.SECONDS),
                    tarefas.get(1).get(30, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    private long contarMovimentacoes(Long investimentoId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM movimentacoes WHERE investimento_id = ?",
                Long.class, investimentoId);
    }

    private long contarLancamentos(Long investimentoId) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM lancamentos_financeiros
                WHERE movimentacao_id IN
                      (SELECT id FROM movimentacoes WHERE investimento_id = ?)
                """, Long.class, investimentoId);
    }

    private BigDecimal quantidade(Long investimentoId) {
        return jdbc.queryForObject("SELECT quantidade FROM investimentos WHERE id = ?",
                BigDecimal.class, investimentoId);
    }

    private record Fixture(String email, Long contaId, Long investimentoId) {
    }

    private record ResultadoVenda(Long id, SaldoInsuficienteException erro) {
    }
}
