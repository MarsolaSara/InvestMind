package com.investmind.service;

import com.investmind.dto.CompraCartaoCadastroDTO;
import com.investmind.dto.CompraCartaoResponseDTO;
import com.investmind.dto.OrcamentoMensalCadastroDTO;
import com.investmind.dto.OrcamentoMensalResponseDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.CompraCartao;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusCompraCartao;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.enums.TipoNotificacao;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.CompraCartaoRepository;
import com.investmind.repository.FaturaCartaoRepository;
import com.investmind.repository.OrcamentoMensalRepository;
import com.investmind.repository.ParcelaCartaoRepository;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// O alerta mockado exige outro contexto; o H2 exclusivo evita create-drop cruzado.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-compra-atomicidade;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CompraCartaoAtomicidadeIntegrationTest {

    private static final LocalDate COMPRA = LocalDate.of(2026, 1, 8);
    private static final LocalDate INICIO_JANEIRO = LocalDate.of(2026, 1, 1);
    private static final LocalDate FIM_JANEIRO = LocalDate.of(2026, 1, 31);

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CartaoCreditoRepository cartaoRepository;
    @Autowired private CompraCartaoRepository compraRepository;
    @Autowired private ParcelaCartaoRepository parcelaRepository;
    @Autowired private FaturaCartaoRepository faturaRepository;
    @Autowired private OrcamentoMensalRepository orcamentoRepository;
    @Autowired private CartaoCreditoService cartaoService;
    @Autowired private CompraCartaoService compraService;
    @Autowired private OrcamentoMensalService orcamentoService;

    @MockitoBean private NotificacaoService notificacaoService;

    @Test
    void alertaOrcamentoFalhoReverteCompraParcelasEFaturaNova() {
        Usuario titular = usuario();
        CartaoCredito cartao = cartao(titular);
        CompraCartaoResponseDTO anterior = compraService.cadastrar(
                titular.getEmail(), pedido(cartao, CategoriaFinanceira.LAZER, "10.00", 1));
        Long faturaAnteriorId = anterior.parcelas().getFirst().faturaId();
        assertEquals(1L, compraRepository.count());
        assertEquals(1L, parcelaRepository.count());
        assertEquals(1L, faturaRepository.count());
        assertEquals(new BigDecimal("10.00"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));

        OrcamentoMensalCadastroDTO limite = new OrcamentoMensalCadastroDTO();
        limite.setCategoria(CategoriaFinanceira.EDUCACAO);
        limite.setAno(2026);
        limite.setMes(1);
        limite.setValorLimite(new BigDecimal("40.00"));
        OrcamentoMensalResponseDTO orcamento = orcamentoService.cadastrar(
                titular.getEmail(), limite);
        assertEquals(0, orcamento.valorConsumido().compareTo(BigDecimal.ZERO));

        CompraCartaoCadastroDTO nova = pedido(
                cartao, CategoriaFinanceira.EDUCACAO, "100.00", 2);
        doAnswer(invocation -> {
                    assertEquals(2L, compraRepository.count());
                    assertEquals(3L, parcelaRepository.count());
                    assertEquals(2L, faturaRepository.count());
                    assertEquals(new BigDecimal("110.00"),
                            cartaoService.calcularLimiteUtilizado(cartao.getId()));
                    assertEquals(new BigDecimal("50.00"), consumoEducacao(titular));
                    throw new IllegalStateException("Falha sintética após as parcelas");
                })
                .doNothing()
                .when(notificacaoService)
                .criarSeNaoExistir(any(Usuario.class), anyString(), anyString(),
                        eq(TipoNotificacao.RISCO), anyString());

        assertThrows(IllegalStateException.class,
                () -> compraService.cadastrar(titular.getEmail(), nova));

        // Leituras após o rollback da transação do serviço, sem @Transactional no teste.
        assertEquals(1L, compraRepository.count());
        assertEquals(1L, parcelaRepository.count());
        assertEquals(1L, faturaRepository.count());
        assertTrue(orcamentoRepository.findByIdAndUsuarioId(
                orcamento.id(), titular.getId()).orElseThrow().getAtivo());
        assertEquals(0, consumoEducacao(titular).compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("10.00"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));
        CompraCartao preservada = compraRepository.findByIdAndCartaoUsuarioId(
                anterior.id(), titular.getId()).orElseThrow();
        assertEquals(StatusCompraCartao.ATIVA, preservada.getStatus());
        assertEquals(StatusParcelaCartao.PENDENTE, parcelaRepository
                .findByCompraIdOrderByNumeroParcela(anterior.id())
                .getFirst().getStatus());
        assertEquals(StatusFaturaCartao.FECHADA,
                faturaRepository.findById(faturaAnteriorId).orElseThrow().getStatus());

        // Repetição apenas após comprovar que nenhuma compra nova foi confirmada.
        CompraCartaoResponseDTO confirmada = compraService.cadastrar(
                titular.getEmail(), nova);

        assertEquals(StatusCompraCartao.ATIVA, confirmada.status());
        assertEquals(List.of(LocalDate.of(2026, 1, 20), LocalDate.of(2026, 2, 20)),
                confirmada.parcelas().stream()
                        .map(item -> item.dataVencimento()).toList());
        assertEquals(faturaAnteriorId, confirmada.parcelas().getFirst().faturaId());
        assertEquals(2L, compraRepository.count());
        assertEquals(3L, parcelaRepository.count());
        assertEquals(2L, faturaRepository.count());
        assertEquals(2, parcelaRepository
                .findByCompraIdOrderByNumeroParcela(confirmada.id()).size());
        assertEquals(new BigDecimal("50.00"), consumoEducacao(titular));
        assertEquals(new BigDecimal("110.00"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));
        verify(notificacaoService, times(2)).criarSeNaoExistir(
                any(Usuario.class), anyString(), anyString(),
                eq(TipoNotificacao.RISCO), anyString());
    }

    private Usuario usuario() {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail("compra-rollback@email.test");
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private CartaoCredito cartao(Usuario titular) {
        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(titular);
        cartao.setNome("Cartão sintético");
        cartao.setLimiteTotal(new BigDecimal("1000.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(20);
        return cartaoRepository.saveAndFlush(cartao);
    }

    private CompraCartaoCadastroDTO pedido(
            CartaoCredito cartao, CategoriaFinanceira categoria,
            String valor, int parcelas
    ) {
        CompraCartaoCadastroDTO dto = new CompraCartaoCadastroDTO();
        dto.setCartaoId(cartao.getId());
        dto.setDescricao("Compra sintética");
        dto.setCategoria(categoria);
        dto.setValorTotal(new BigDecimal(valor));
        dto.setDataCompra(COMPRA);
        dto.setQuantidadeParcelas(parcelas);
        return dto;
    }

    private BigDecimal consumoEducacao(Usuario titular) {
        return parcelaRepository.somarPorUsuarioCategoriaEVencimento(
                titular.getId(), CategoriaFinanceira.EDUCACAO,
                StatusParcelaCartao.CANCELADA, INICIO_JANEIRO, FIM_JANEIRO);
    }
}
