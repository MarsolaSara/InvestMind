package com.investmind.security;

import com.investmind.entity.CartaoCredito;
import com.investmind.entity.CompraCartao;
import com.investmind.entity.FaturaCartao;
import com.investmind.entity.ParcelaCartao;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.CompraCartaoRepository;
import com.investmind.repository.FaturaCartaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FaturasEmAbertoIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CartaoCreditoRepository cartaoRepository;
    @Autowired private FaturaCartaoRepository faturaRepository;
    @Autowired private CompraCartaoRepository compraRepository;
    @Autowired private ParcelaCartaoRepository parcelaRepository;

    @Test
    void somaParcelasNaoCanceladasDeTodasAsFaturasNaoPagasSomenteDoTitular()
            throws Exception {
        Usuario titular = usuario("titular-faturas@email.test");
        Usuario outro = usuario("outro-faturas@email.test");
        CartaoCredito cartao = cartao(titular);
        CartaoCredito alheio = cartao(outro);

        FaturaCartao aberta = fatura(cartao, 1, false, false);
        FaturaCartao fechada = fatura(cartao, 2, true, false);
        FaturaCartao paga = fatura(cartao, 3, true, true);
        FaturaCartao deOutroUsuario = fatura(alheio, 1, false, false);
        parcela(cartao, aberta, "100.00", false);
        parcela(cartao, aberta, "50.00", true);
        parcela(cartao, fechada, "25.50", false);
        parcela(cartao, paga, "300.00", false);
        parcela(alheio, deOutroUsuario, "700.00", false);

        mockMvc.perform(get("/api/faturas-cartao/resumo")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtService.gerarToken(titular)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidade").value(2))
                .andExpect(jsonPath("$.valorTotal").value(125.50));

        mockMvc.perform(get("/api/faturas-cartao/resumo")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtService.gerarToken(outro)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidade").value(1))
                .andExpect(jsonPath("$.valorTotal").value(700.00));

        mockMvc.perform(get("/api/faturas-cartao/resumo"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/faturas-cartao")
                        .param("pagina", "0")
                        .param("tamanho", "1")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtService.gerarToken(titular)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Page-Number", "0"))
                .andExpect(header().string("X-Page-Size", "1"))
                .andExpect(header().string("X-Has-Next", "true"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void distingueNenhumaFaturaDeRespostaIndisponivel() throws Exception {
        Usuario semFatura = usuario("sem-fatura@email.test");
        mockMvc.perform(get("/api/faturas-cartao/resumo")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtService.gerarToken(semFatura)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidade").value(0))
                .andExpect(jsonPath("$.valorTotal").value(0));
    }

    private Usuario usuario(String email) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário de teste");
        usuario.setEmail(email);
        usuario.setSenha("hash-de-teste");
        usuario.setAtivo(true);
        usuario.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(usuario);
    }

    private CartaoCredito cartao(Usuario usuario) {
        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(usuario);
        cartao.setNome("Cartão de teste");
        cartao.setLimiteTotal(new BigDecimal("1000.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(17);
        return cartaoRepository.saveAndFlush(cartao);
    }

    private FaturaCartao fatura(
            CartaoCredito cartao,
            int mes,
            boolean fechada,
            boolean paga
    ) {
        FaturaCartao fatura = new FaturaCartao();
        fatura.setCartao(cartao);
        fatura.setAno(2026);
        fatura.setMes(mes);
        fatura.setDataFechamento(LocalDate.of(2026, mes, 10));
        fatura.setDataVencimento(LocalDate.of(2026, mes, 17));
        if (fechada) fatura.fechar();
        if (paga) fatura.marcarPaga();
        return faturaRepository.saveAndFlush(fatura);
    }

    private void parcela(
            CartaoCredito cartao,
            FaturaCartao fatura,
            String valor,
            boolean cancelada
    ) {
        CompraCartao compra = new CompraCartao();
        compra.setCartao(cartao);
        compra.setDescricao("Compra de teste");
        compra.setCategoria(CategoriaFinanceira.ALIMENTACAO);
        compra.setValorTotal(new BigDecimal(valor));
        compra.setDataCompra(LocalDate.of(2026, 1, 2));
        compra.setQuantidadeParcelas(1);
        compra = compraRepository.saveAndFlush(compra);

        ParcelaCartao parcela = new ParcelaCartao();
        parcela.setCartao(cartao);
        parcela.setCompra(compra);
        parcela.setFatura(fatura);
        parcela.setNumeroParcela(1);
        parcela.setTotalParcelas(1);
        parcela.setValor(new BigDecimal(valor));
        parcela.setDataVencimento(fatura.getDataVencimento());
        if (cancelada) parcela.cancelar();
        parcelaRepository.saveAndFlush(parcela);
    }
}
