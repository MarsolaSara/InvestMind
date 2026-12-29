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
import com.investmind.exception.CompraCartaoInconsistenteException;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

// H2 isolado: somente a fixture sintética tem uma parcela removida.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-compra-consistencia;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CompraCartaoConsistenciaIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CartaoCreditoRepository cartaoRepository;
    @Autowired private CompraCartaoRepository compraRepository;
    @Autowired private ParcelaCartaoRepository parcelaRepository;
    @Autowired private FaturaCartaoRepository faturaRepository;
    @Autowired private CartaoCreditoService cartaoService;
    @Autowired private CompraCartaoService compraService;

    @Test
    void recusaCancelarCompraAtivaComParcelaAusenteSemAlterarLimite() {
        Usuario novoTitular = new Usuario();
        novoTitular.setNome("Titular sintético");
        novoTitular.setEmail("compra-inconsistente@email.test");
        novoTitular.setSenha("hash-de-teste");
        novoTitular.setEmailVerificado(true);
        Usuario titular = usuarioRepository.saveAndFlush(novoTitular);

        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(titular);
        cartao.setNome("Cartão sintético");
        cartao.setLimiteTotal(new BigDecimal("1000.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(20);
        cartao = cartaoRepository.saveAndFlush(cartao);

        CompraCartaoCadastroDTO pedido = new CompraCartaoCadastroDTO();
        pedido.setCartaoId(cartao.getId());
        pedido.setDescricao("Compra sintética");
        pedido.setCategoria(CategoriaFinanceira.EDUCACAO);
        pedido.setValorTotal(new BigDecimal("100.00"));
        pedido.setQuantidadeParcelas(2);
        pedido.setDataCompra(LocalDate.of(2026, 1, 8));
        CompraCartaoResponseDTO confirmada = compraService.cadastrar(
                titular.getEmail(), pedido);
        List<ParcelaCartao> parcelas = parcelaRepository
                .findByCompraIdOrderByNumeroParcela(confirmada.id());
        assertEquals(2, parcelas.size());
        assertEquals(new BigDecimal("100.00"),
                cartaoService.calcularLimiteUtilizado(cartao.getId()));

        // Simula um registro incompleto somente neste H2 descartável.
        parcelaRepository.deleteById(parcelas.get(1).getId());
        assertFalse(parcelaRepository.existsById(parcelas.get(1).getId()));
        Long faturaId = confirmada.parcelas().getFirst().faturaId();
        StatusFaturaCartao statusFatura = faturaRepository.findById(
                faturaId).orElseThrow().getStatus();
        BigDecimal limiteAntes = cartaoService.calcularLimiteUtilizado(cartao.getId());
        assertEquals(new BigDecimal("50.00"), limiteAntes);

        assertThrows(CompraCartaoInconsistenteException.class,
                () -> compraService.cancelar(titular.getEmail(), confirmada.id()));

        CompraCartao persistida = compraRepository.findByIdAndCartaoUsuarioId(
                confirmada.id(), titular.getId()).orElseThrow();
        assertEquals(StatusCompraCartao.ATIVA, persistida.getStatus());
        assertNull(persistida.getDataCancelamento());
        List<ParcelaCartao> restantes = parcelaRepository
                .findByCompraIdOrderByNumeroParcela(confirmada.id());
        assertEquals(1, restantes.size());
        assertEquals(parcelas.get(0).getId(), restantes.getFirst().getId());
        assertEquals(StatusParcelaCartao.PENDENTE, restantes.getFirst().getStatus());
        assertEquals(new BigDecimal("50.00"), restantes.getFirst().getValor());
        assertEquals(statusFatura, faturaRepository.findById(
                faturaId).orElseThrow().getStatus());
        assertEquals(limiteAntes, cartaoService.calcularLimiteUtilizado(cartao.getId()));
        assertEquals(new BigDecimal("50.00"), parcelaRepository
                .somarPorUsuarioEVencimento(
                        titular.getId(), StatusParcelaCartao.CANCELADA,
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)));
    }
}
