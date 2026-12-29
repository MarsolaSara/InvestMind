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
import java.util.ArrayList;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ComprasCartaoPaginadasIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CartaoCreditoRepository cartaoRepository;
    @Autowired private CompraCartaoRepository compraRepository;
    @Autowired private FaturaCartaoRepository faturaRepository;
    @Autowired private ParcelaCartaoRepository parcelaRepository;

    @Test
    void paginaPorTitularEntreCartoesComDesempateEExcluiCanceladas()
            throws Exception {
        Usuario titular = usuario("titular-compras@email.test");
        Usuario outro = usuario("alheio-compras@email.test");
        CartaoCredito principal = cartao(titular, "Principal");
        CartaoCredito antigo = cartao(titular, "Antigo");
        CartaoCredito alheio = cartao(outro, "Alheio");
        List<CompraCartao> ativas = new ArrayList<>();
        for (int i = 0; i < 27; i++) {
            ativas.add(compra(i % 2 == 0 ? principal : antigo, "Compra " + i,
                    LocalDate.of(2026, 5, i == 25 ? 2 : 3)));
        }
        CompraCartao cancelada = compra(principal, "Cancelada",
                LocalDate.of(2026, 6, 1));
        cancelada.cancelar();
        compraRepository.saveAndFlush(cancelada);
        CompraCartao estrangeira = compra(alheio, "De outro usuário",
                LocalDate.of(2026, 7, 1));
        parcela(principal, ativas.get(26));
        antigo.desativar();
        cartaoRepository.saveAndFlush(antigo);

        String bearer = "Bearer " + jwtService.gerarToken(titular);
        mockMvc.perform(get("/api/compras-cartao")
                        .param("pagina", "0").param("tamanho", "25")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Page-Number", "0"))
                .andExpect(header().string("X-Page-Size", "25"))
                .andExpect(header().string("X-Has-Next", "true"))
                .andExpect(header().doesNotExist("X-Total-Count"))
                .andExpect(jsonPath("$.length()").value(25))
                .andExpect(jsonPath("$[0].id").value(ativas.get(26).getId()))
                .andExpect(jsonPath("$[0].cartaoId").value(principal.getId()))
                .andExpect(jsonPath("$[0].parcelas.length()").value(1))
                .andExpect(jsonPath("$[1].id").value(ativas.get(24).getId()))
                .andExpect(jsonPath("$[2].cartaoId").value(antigo.getId()))
                .andExpect(jsonPath("$[24].id").value(ativas.get(1).getId()));

        mockMvc.perform(get("/api/compras-cartao")
                        .param("pagina", "1").param("tamanho", "25")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Page-Number", "1"))
                .andExpect(header().string("X-Page-Size", "25"))
                .andExpect(header().string("X-Has-Next", "false"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(ativas.get(0).getId()))
                .andExpect(jsonPath("$[1].id").value(ativas.get(25).getId()))
                .andExpect(jsonPath("$[1].dataCompra").value("2026-05-02"));

        mockMvc.perform(get("/api/compras-cartao")
                        .param("pagina", "2").param("tamanho", "25")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Has-Next", "false"))
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/compras-cartao")
                        .param("pagina", "0").param("tamanho", "25")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtService.gerarToken(outro)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(estrangeira.getId()));
    }

    @Test
    void contratoLegadoPorCartaoEValidacaoPermanecem() throws Exception {
        Usuario titular = usuario("legado-compras@email.test");
        CartaoCredito cartao = cartao(titular, "Único");
        CompraCartao compra = compra(cartao, "Compra ativa",
                LocalDate.of(2026, 5, 2));
        CompraCartao cancelada = compra(cartao, "Compra cancelada",
                LocalDate.of(2026, 5, 3));
        cancelada.cancelar();
        compraRepository.saveAndFlush(cancelada);
        String bearer = "Bearer " + jwtService.gerarToken(titular);

        mockMvc.perform(get("/api/compras-cartao")
                        .param("cartaoId", cartao.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("X-Page-Number"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(compra.getId()));
        mockMvc.perform(get("/api/compras-cartao")
                        .param("cartaoId", cartao.getId().toString())
                        .param("pagina", "0").param("tamanho", "1")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Page-Number", "0"))
                .andExpect(header().string("X-Page-Size", "1"))
                .andExpect(header().string("X-Has-Next", "false"))
                .andExpect(jsonPath("$[0].id").value(compra.getId()));
        Usuario outro = usuario("outro-legado-compras@email.test");
        mockMvc.perform(get("/api/compras-cartao")
                        .param("cartaoId", cartao.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtService.gerarToken(outro)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/compras-cartao")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/compras-cartao")
                        .param("pagina", "-1")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/compras-cartao")
                        .param("pagina", "0").param("tamanho", "101")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/compras-cartao")
                        .param("pagina", "0").param("tamanho", "25"))
                .andExpect(status().isUnauthorized());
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

    private CartaoCredito cartao(Usuario usuario, String nome) {
        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(usuario);
        cartao.setNome(nome);
        cartao.setLimiteTotal(new BigDecimal("1000.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(17);
        return cartaoRepository.saveAndFlush(cartao);
    }

    private CompraCartao compra(
            CartaoCredito cartao,
            String descricao,
            LocalDate data
    ) {
        CompraCartao compra = new CompraCartao();
        compra.setCartao(cartao);
        compra.setDescricao(descricao);
        compra.setCategoria(CategoriaFinanceira.ALIMENTACAO);
        compra.setValorTotal(new BigDecimal("10.00"));
        compra.setDataCompra(data);
        compra.setQuantidadeParcelas(1);
        return compraRepository.saveAndFlush(compra);
    }

    private void parcela(CartaoCredito cartao, CompraCartao compra) {
        FaturaCartao fatura = new FaturaCartao();
        fatura.setCartao(cartao);
        fatura.setAno(2026);
        fatura.setMes(5);
        fatura.setDataFechamento(LocalDate.of(2026, 5, 10));
        fatura.setDataVencimento(LocalDate.of(2026, 5, 17));
        fatura = faturaRepository.saveAndFlush(fatura);

        ParcelaCartao parcela = new ParcelaCartao();
        parcela.setCartao(cartao);
        parcela.setCompra(compra);
        parcela.setFatura(fatura);
        parcela.setNumeroParcela(1);
        parcela.setTotalParcelas(1);
        parcela.setValor(compra.getValorTotal());
        parcela.setDataVencimento(fatura.getDataVencimento());
        parcelaRepository.saveAndFlush(parcela);
    }
}
