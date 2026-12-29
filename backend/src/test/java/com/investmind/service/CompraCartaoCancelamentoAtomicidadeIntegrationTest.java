package com.investmind.service;

import com.investmind.dto.CompraCartaoCadastroDTO;
import com.investmind.dto.CompraCartaoResponseDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.CompraCartao;
import com.investmind.entity.FaturaCartao;
import com.investmind.entity.ParcelaCartao;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusCompraCartao;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;

// Spy só neste contexto H2 isolado; nenhuma falha é injetada no Oracle.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-compra-cancelamento-atomicidade;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CompraCartaoCancelamentoAtomicidadeIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CartaoCreditoRepository cartaoRepository;
    @Autowired private ParcelaCartaoRepository parcelaRepository;
    @Autowired private FaturaCartaoRepository faturaRepository;
    @Autowired private CartaoCreditoService cartaoService;
    @Autowired private CompraCartaoService compraService;

    @MockitoSpyBean private CompraCartaoRepository compraRepository;

    @Test
    void falhaAposCancelarParcelasReverteCompraELimiteUtilizado() {
        Usuario titular = usuario();
        CartaoCredito cartao = cartao(titular);
        CompraCartaoCadastroDTO pedido = pedido(cartao);
        CompraCartaoResponseDTO confirmada = compraService.cadastrar(
                titular.getEmail(), pedido);
        Long compraId = confirmada.id();
        List<Long> faturaIds = confirmada.parcelas().stream()
                .map(item -> item.faturaId()).toList();
        assertEquals(2, faturaIds.size());
        assertEquals(2, parcelas(compraId).size());
        assertEquals(new BigDecimal("100.00"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));

        doAnswer(invocation -> {
                    assertEquals(StatusCompraCartao.CANCELADA,
                            compraRepository.findByIdAndCartaoUsuarioId(
                                    compraId, titular.getId()).orElseThrow().getStatus());
                    assertTrue(parcelas(compraId).stream().allMatch(
                            item -> item.getStatus() == StatusParcelaCartao.CANCELADA));
                    assertEquals(0, cartaoService.calcularLimiteUtilizado(
                            cartao.getId()).compareTo(BigDecimal.ZERO));
                    throw new IllegalStateException("Falha sintética após cancelar parcelas");
                })
                .when(compraRepository)
                .save(argThat(compra -> compra.getId().equals(compraId)
                        && compra.getStatus() == StatusCompraCartao.CANCELADA));

        assertEquals("Falha sintética após cancelar parcelas",
                assertThrows(IllegalStateException.class,
                        () -> compraService.cancelar(titular.getEmail(), compraId))
                        .getMessage());

        // Consultas posteriores ao rollback, sem transação aberta pelo teste.
        CompraCartao preservada = compraRepository.findByIdAndCartaoUsuarioId(
                compraId, titular.getId()).orElseThrow();
        assertEquals(StatusCompraCartao.ATIVA, preservada.getStatus());
        assertNull(preservada.getDataCancelamento());
        assertEquals(List.of(StatusParcelaCartao.PENDENTE,
                        StatusParcelaCartao.PENDENTE),
                parcelas(compraId).stream().map(ParcelaCartao::getStatus).toList());
        assertEquals(new BigDecimal("100.00"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));
        assertEquals(2L, parcelaRepository.count());
        for (Long faturaId : faturaIds) {
            FaturaCartao fatura = faturaRepository.findById(faturaId).orElseThrow();
            assertEquals(StatusFaturaCartao.FECHADA, fatura.getStatus());
            assertEquals(new BigDecimal("50.00"), parcelaRepository.somarTotalFatura(
                    faturaId, StatusParcelaCartao.CANCELADA));
        }

        // Só estorna explicitamente após confirmar o rollback e retirar a falha do spy.
        reset(compraRepository);
        compraService.cancelar(titular.getEmail(), compraId);

        CompraCartao cancelada = compraRepository.findByIdAndCartaoUsuarioId(
                compraId, titular.getId()).orElseThrow();
        assertEquals(StatusCompraCartao.CANCELADA, cancelada.getStatus());
        assertNotNull(cancelada.getDataCancelamento());
        assertEquals(List.of(StatusParcelaCartao.CANCELADA,
                        StatusParcelaCartao.CANCELADA),
                parcelas(compraId).stream().map(ParcelaCartao::getStatus).toList());
        assertEquals(2L, parcelaRepository.count());
        assertEquals(0, cartaoService.calcularLimiteUtilizado(
                cartao.getId()).compareTo(BigDecimal.ZERO));
        for (Long faturaId : faturaIds) {
            assertEquals(StatusFaturaCartao.FECHADA,
                    faturaRepository.findById(faturaId).orElseThrow().getStatus());
            assertEquals(0, parcelaRepository.somarTotalFatura(
                    faturaId, StatusParcelaCartao.CANCELADA)
                    .compareTo(BigDecimal.ZERO));
        }
    }

    private Usuario usuario() {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail("compra-cancelamento-rollback@email.test");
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

    private CompraCartaoCadastroDTO pedido(CartaoCredito cartao) {
        CompraCartaoCadastroDTO dto = new CompraCartaoCadastroDTO();
        dto.setCartaoId(cartao.getId());
        dto.setDescricao("Compra sintética");
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setValorTotal(new BigDecimal("100.00"));
        dto.setDataCompra(LocalDate.of(2026, 1, 8));
        dto.setQuantidadeParcelas(2);
        return dto;
    }

    private List<ParcelaCartao> parcelas(Long compraId) {
        return parcelaRepository.findByCompraIdOrderByNumeroParcela(compraId);
    }
}
