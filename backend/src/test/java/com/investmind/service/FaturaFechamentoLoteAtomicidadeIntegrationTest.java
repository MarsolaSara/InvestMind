package com.investmind.service;

import com.investmind.entity.CartaoCredito;
import com.investmind.entity.CompraCartao;
import com.investmind.entity.FaturaCartao;
import com.investmind.entity.ParcelaCartao;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.CompraCartaoRepository;
import com.investmind.repository.FaturaCartaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;

// Sem transação no teste: consultas após a falha veem somente o estado confirmado.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-fatura-fechamento-lote;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class FaturaFechamentoLoteAtomicidadeIntegrationTest {

    private static final LocalDate REFERENCIA = LocalDate.of(2026, 1, 11);

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CartaoCreditoRepository cartaoRepository;
    @Autowired private CompraCartaoRepository compraRepository;
    @Autowired private ParcelaCartaoRepository parcelaRepository;
    @Autowired private FaturaCartaoService faturaService;
    @Autowired private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean private FaturaCartaoRepository faturaRepository;

    @Test
    void falhaAposFlushReverteDoisFechamentosEPreservaDivida() {
        Usuario titular = usuario();
        FaturaCartao primeira = faturaComParcela(titular, "Primeiro cartão", 10,
                "10.00");
        FaturaCartao segunda = faturaComParcela(titular, "Segundo cartão", 10,
                "20.00");
        FaturaCartao aindaNaoVencidaParaFechamento = faturaComParcela(
                titular, "Terceiro cartão", 11, "30.00");
        assertEquals(3L, faturaRepository.count());
        assertEquals(3L, parcelaRepository.count());
        assertResumoEmAberto(titular, 3L, "60.00");

        doAnswer(invocation -> {
                    // Entidades selecionadas pelo serviço estão gerenciadas:
                    // o flush grava seus novos status no H2 antes da falha.
                    faturaRepository.flush();
                    // Consulta SQL, depois do flush e ainda na transação do serviço.
                    assertEquals(StatusFaturaCartao.FECHADA.name(),
                            statusNoBanco(primeira.getId()));
                    assertEquals(StatusFaturaCartao.FECHADA.name(),
                            statusNoBanco(segunda.getId()));
                    assertEquals(StatusFaturaCartao.ABERTA.name(),
                            statusNoBanco(aindaNaoVencidaParaFechamento.getId()));
                    throw new IllegalStateException("Falha sintética após flush do lote");
                })
                .when(faturaRepository)
                .saveAll(any());

        assertEquals("Falha sintética após flush do lote",
                assertThrows(IllegalStateException.class,
                        () -> faturaService.fecharLotePendente(REFERENCIA, 0L, 2))
                        .getMessage());

        // Sem transação externa: fechamento e versões devem voltar ao banco.
        for (FaturaCartao anterior : List.of(
                primeira, segunda, aindaNaoVencidaParaFechamento)) {
            FaturaCartao gravada = faturaRepository.findById(anterior.getId())
                    .orElseThrow();
            assertEquals(StatusFaturaCartao.ABERTA, gravada.getStatus());
            assertEquals(anterior.getVersion(), gravada.getVersion());
            assertEquals(StatusFaturaCartao.ABERTA.name(),
                    statusNoBanco(anterior.getId()));
            assertEquals(StatusParcelaCartao.PENDENTE, parcelaRepository
                    .findByFaturaIdAndStatusNotOrderByNumeroParcela(
                            anterior.getId(), StatusParcelaCartao.CANCELADA)
                    .getFirst().getStatus());
        }
        assertEquals(3L, faturaRepository.count());
        assertEquals(3L, parcelaRepository.count());
        assertResumoEmAberto(titular, 3L, "60.00");

        // Apenas após a conferência do rollback: nova execução explícita.
        reset(faturaRepository);
        ResultadoLoteProcessamento resultado = faturaService.fecharLotePendente(
                REFERENCIA, 0L, 2);
        assertEquals(2, resultado.itensProcessados());
        assertEquals(2, resultado.resultados());
        assertEquals(segunda.getId(), resultado.ultimoId());
        assertEquals(StatusFaturaCartao.FECHADA,
                faturaRepository.findById(primeira.getId()).orElseThrow().getStatus());
        assertEquals(StatusFaturaCartao.FECHADA,
                faturaRepository.findById(segunda.getId()).orElseThrow().getStatus());
        assertEquals(StatusFaturaCartao.ABERTA, faturaRepository
                .findById(aindaNaoVencidaParaFechamento.getId())
                .orElseThrow().getStatus());
        assertEquals(0, faturaService.fecharLotePendente(
                REFERENCIA, resultado.ultimoId(), 2).itensProcessados());
        assertEquals(0, faturaService.fecharLotePendente(
                REFERENCIA, 0L, 2).itensProcessados());
        assertResumoEmAberto(titular, 3L, "60.00");
    }

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setNome("Titular sintético");
        usuario.setEmail("fechamento-lote@email.test");
        usuario.setSenha("hash-de-teste");
        usuario.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(usuario);
    }

    private FaturaCartao faturaComParcela(
            Usuario usuario, String nomeCartao, int diaFechamento, String valor
    ) {
        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(usuario);
        cartao.setNome(nomeCartao);
        cartao.setLimiteTotal(new BigDecimal("100.00"));
        cartao.setDiaFechamento(diaFechamento);
        cartao.setDiaVencimento(20);
        cartao = cartaoRepository.saveAndFlush(cartao);

        FaturaCartao fatura = new FaturaCartao();
        fatura.setCartao(cartao);
        fatura.setAno(2026);
        fatura.setMes(1);
        fatura.setDataFechamento(LocalDate.of(2026, 1, diaFechamento));
        fatura.setDataVencimento(LocalDate.of(2026, 1, 20));
        fatura = faturaRepository.saveAndFlush(fatura);

        CompraCartao compra = new CompraCartao();
        compra.setCartao(cartao);
        compra.setDescricao("Compra sintética");
        compra.setCategoria(CategoriaFinanceira.EDUCACAO);
        compra.setValorTotal(new BigDecimal(valor));
        compra.setDataCompra(LocalDate.of(2026, 1, 8));
        compra.setQuantidadeParcelas(1);
        compra = compraRepository.saveAndFlush(compra);

        ParcelaCartao parcela = new ParcelaCartao();
        parcela.setCompra(compra);
        parcela.setCartao(cartao);
        parcela.setFatura(fatura);
        parcela.setNumeroParcela(1);
        parcela.setTotalParcelas(1);
        parcela.setValor(new BigDecimal(valor));
        parcela.setDataVencimento(fatura.getDataVencimento());
        parcelaRepository.saveAndFlush(parcela);
        return fatura;
    }

    private String statusNoBanco(Long faturaId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM faturas_cartao WHERE id = ?",
                String.class, faturaId);
    }

    private void assertResumoEmAberto(
            Usuario usuario, long quantidade, String valorTotal
    ) {
        var resumo = faturaService.resumirEmAberto(usuario.getEmail());
        assertEquals(quantidade, resumo.quantidade());
        assertEquals(new BigDecimal(valorTotal), resumo.valorTotal());
    }
}
