package com.investmind;

import com.investmind.dto.CompraCartaoCadastroDTO;
import com.investmind.dto.PagamentoFaturaCadastroDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.exception.FaturaJaPagaException;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.service.CartaoCreditoService;
import com.investmind.service.CarteiraService;
import com.investmind.service.CompraCartaoService;
import com.investmind.service.ContaFinanceiraService;
import com.investmind.service.PagamentoFaturaService;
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

/** Transações concorrentes com commits apenas em um schema Oracle descartável. */
@SpringBootTest
@ActiveProfiles("oracle-test")
@EnabledIfEnvironmentVariable(named = "RUN_ORACLE_CONCURRENCY_TESTS", matches = "true")
class OraclePagamentoFaturaConcorrenciaTest {

    @DynamicPropertySource
    static void exigirSchemaLocalDescartavel(DynamicPropertyRegistry registry) {
        OracleTestSchemaGuard.configurar(registry, "INV_RACE_");
    }

    @Autowired private UsuarioRepository usuarios;
    @Autowired private ContaFinanceiraRepository contas;
    @Autowired private CartaoCreditoRepository cartoes;
    @Autowired private CompraCartaoService compras;
    @Autowired private PagamentoFaturaService pagamentos;
    @Autowired private ContaFinanceiraService saldos;
    @Autowired private CartaoCreditoService limites;
    @Autowired private CarteiraService carteira;
    @Autowired private TransactionTemplate transacoes;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @Timeout(90)
    void duasTentativasNaMesmaFaturaGeramUmPagamentoEUmDebito() throws Exception {
        Fixture fixture = criarFixture();
        assertTrue(List.of("ABERTA", "FECHADA").contains(jdbc.queryForObject(
                "SELECT status FROM faturas_cartao WHERE id = ?",
                String.class, fixture.faturaId())));
        assertEquals("PENDENTE", jdbc.queryForObject(
                "SELECT status FROM parcelas_cartao WHERE compra_id = ?",
                String.class, fixture.compraId()));
        assertEquals(0, new BigDecimal("50.01")
                .compareTo(limites.calcularLimiteUtilizado(fixture.cartaoId())));

        List<ResultadoPagamento> resultados = executarSobBloqueio(fixture.faturaId(), () -> {
            PagamentoFaturaCadastroDTO pedido = new PagamentoFaturaCadastroDTO();
            pedido.setContaId(fixture.contaId());
            pedido.setDataPagamento(LocalDate.of(2026, 1, 21));
            try {
                return new ResultadoPagamento(pagamentos.pagar(
                        fixture.email(), fixture.faturaId(), pedido).id(), null);
            } catch (FaturaJaPagaException erro) {
                return new ResultadoPagamento(null, erro);
            }
        });

        assertEquals(1, resultados.stream().filter(item -> item.id() != null).count());
        assertEquals(1, resultados.stream().filter(item -> item.erro() != null).count());
        Long pagamentoId = resultados.stream().map(ResultadoPagamento::id)
                .filter(id -> id != null).findFirst().orElseThrow();
        assertNotNull(pagamentoId);
        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM pagamentos_fatura WHERE fatura_id = ?",
                Long.class, fixture.faturaId()));
        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM pagamentos_fatura WHERE fatura_id = ? AND status = 'EFETIVADO'",
                Long.class, fixture.faturaId()));
        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamentos_financeiros WHERE pagamento_fatura_id = ?",
                Long.class, pagamentoId));
        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamentos_financeiros "
                        + "WHERE pagamento_fatura_id = ? AND status = 'EFETIVADO'",
                Long.class, pagamentoId));
        assertEquals("PAGA", jdbc.queryForObject(
                "SELECT status FROM faturas_cartao WHERE id = ?",
                String.class, fixture.faturaId()));
        assertEquals("PAGA", jdbc.queryForObject(
                "SELECT status FROM parcelas_cartao WHERE compra_id = ?",
                String.class, fixture.compraId()));
        assertEquals(0, new BigDecimal("949.99")
                .compareTo(saldos.calcularSaldoAtual(contas.findById(fixture.contaId())
                        .orElseThrow())));
        assertEquals(0, BigDecimal.ZERO
                .compareTo(limites.calcularLimiteUtilizado(fixture.cartaoId())));
        assertEquals(0, new BigDecimal("949.99")
                .compareTo(carteira.calcularResumo(fixture.email()).getPatrimonioTotal()));
    }

    private Fixture criarFixture() {
        Fixture base = transacoes.execute(status -> {
            Usuario usuario = new Usuario();
            usuario.setNome("Teste Oracle de pagamento concorrente");
            usuario.setEmail("race-fatura-" + UUID.randomUUID() + "@example.test");
            usuario.setSenha("hash-sintetico-sem-login");
            usuario.setAtivo(true);
            usuario.setEmailVerificado(true);
            usuario = usuarios.saveAndFlush(usuario);

            ContaFinanceira conta = new ContaFinanceira();
            conta.setUsuario(usuario);
            conta.setNome("Conta sintética");
            conta.setTipo(TipoContaFinanceira.CORRENTE);
            conta.setSaldoInicial(new BigDecimal("1000.00"));
            conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
            conta = contas.saveAndFlush(conta);

            CartaoCredito cartao = new CartaoCredito();
            cartao.setUsuario(usuario);
            cartao.setNome("Cartão sintético");
            cartao.setLimiteTotal(new BigDecimal("500.00"));
            cartao.setDiaFechamento(10);
            cartao.setDiaVencimento(20);
            cartao.setContaPagamentoPadrao(conta);
            cartao = cartoes.saveAndFlush(cartao);
            return new Fixture(usuario.getEmail(), conta.getId(), cartao.getId(), null, null);
        });

        CompraCartaoCadastroDTO dto = new CompraCartaoCadastroDTO();
        dto.setCartaoId(base.cartaoId());
        dto.setDescricao("Compra sintética concorrente");
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setValorTotal(new BigDecimal("50.01"));
        dto.setQuantidadeParcelas(1);
        dto.setDataCompra(LocalDate.of(2026, 1, 8));
        var compra = compras.cadastrar(base.email(), dto);
        return new Fixture(base.email(), base.contaId(), base.cartaoId(),
                compra.parcelas().getFirst().faturaId(), compra.id());
    }

    private List<ResultadoPagamento> executarSobBloqueio(
            Long faturaId, Callable<ResultadoPagamento> operacao) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch iniciaram = new CountDownLatch(2);
        List<Future<ResultadoPagamento>> tarefas = new ArrayList<>(2);
        try {
            transacoes.executeWithoutResult(status -> {
                assertEquals(faturaId, jdbc.queryForObject(
                        "SELECT id FROM faturas_cartao WHERE id = ? FOR UPDATE",
                        Long.class, faturaId));
                for (int indice = 0; indice < 2; indice++) {
                    tarefas.add(executor.submit(() -> {
                        iniciaram.countDown();
                        return operacao.call();
                    }));
                }
                try {
                    assertTrue(iniciaram.await(10, TimeUnit.SECONDS));
                    for (Future<ResultadoPagamento> tarefa : tarefas) {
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

    private record Fixture(String email, Long contaId, Long cartaoId,
                           Long faturaId, Long compraId) {
    }

    private record ResultadoPagamento(Long id, FaturaJaPagaException erro) {
    }
}
