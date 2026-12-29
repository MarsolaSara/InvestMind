package com.investmind.security;

import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.FaturaCartao;
import com.investmind.entity.HistoricoLogin;
import com.investmind.entity.Investimento;
import com.investmind.entity.Movimentacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.ResultadoLogin;
import com.investmind.enums.Role;
import com.investmind.enums.TipoAtivo;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.FaturaCartaoRepository;
import com.investmind.repository.HistoricoLoginRepository;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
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
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ExportacaoPessoalIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private ContaFinanceiraRepository contas;
    @Autowired private CartaoCreditoRepository cartoes;
    @Autowired private FaturaCartaoRepository faturas;
    @Autowired private InvestimentoRepository investimentos;
    @Autowired private MovimentacaoRepository movimentacoes;
    @Autowired private HistoricoLoginRepository historico;
    @Autowired private JwtService jwtService;

    private Usuario titular;
    private Usuario outraPessoa;

    @BeforeEach
    void preparar() {
        titular = usuario("titular-exportacao@example.test");
        outraPessoa = usuario("alheio-exportacao@example.test");
    }

    @Test
    void exportaSomenteDadosDoTitularSemSegredosEIncluiRelacionamentos() throws Exception {
        ContaFinanceira minhaConta = conta(titular, "Conta própria");
        ContaFinanceira contaAlheia = conta(outraPessoa, "CONTA_ALHEIA_NAO_EXPORTAR");

        Investimento proprio = investimento(titular, "PROPRIO");
        Investimento alheio = investimento(outraPessoa, "ALHEIO_NAO_EXPORTAR");
        movimentacao(alheio, contaAlheia);
        movimentacao(proprio, minhaConta);
        fatura(cartao(titular, "Cartão próprio"));
        fatura(cartao(outraPessoa, "CARTAO_ALHEIO_NAO_EXPORTAR"));

        HistoricoLogin evento = new HistoricoLogin();
        evento.setUsuario(titular);
        evento.setResultado(ResultadoLogin.SUCESSO);
        evento.setIp("192.0.2.10");
        historico.saveAndFlush(evento);
        HistoricoLogin eventoAlheio = new HistoricoLogin();
        eventoAlheio.setUsuario(outraPessoa);
        eventoAlheio.setResultado(ResultadoLogin.BLOQUEADO);
        eventoAlheio.setIp("192.0.2.99");
        historico.saveAndFlush(eventoAlheio);

        String token = jwtService.gerarToken(titular);
        mockMvc.perform(get("/api/usuarios/me/exportacao")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().string("X-Accel-Buffering", "no"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.startsWith("attachment; filename=\"investmind-dados-pessoais-")))
                .andExpect(jsonPath("$.formato").value("investmind-exportacao-pessoal"))
                .andExpect(jsonPath("$.versao").value(1))
                .andExpect(jsonPath("$.exportacaoConcluida").value(true))
                .andExpect(jsonPath("$.usuario[0].email").value(titular.getEmail()))
                .andExpect(jsonPath("$.contasFinanceiras[0].nome").value("Conta própria"))
                .andExpect(jsonPath("$.investimentos[0].ticker").value("PROPRIO"))
                .andExpect(jsonPath("$.investimentos[0].precoMedio").value("10.00"))
                .andExpect(jsonPath("$.movimentacoes.length()").value(1))
                .andExpect(jsonPath("$.cartoesCredito.length()").value(1))
                .andExpect(jsonPath("$.faturasCartao.length()").value(1))
                .andExpect(jsonPath("$.historicoLogin[0].ip").value("192.0.2.10"))
                .andExpect(jsonPath("$.sessoesAcesso.length()").value(1))
                .andExpect(content().string(not(containsString("SENHA_NAO_EXPORTAR"))))
                .andExpect(content().string(not(containsString(token))))
                .andExpect(content().string(not(containsString("CONTA_ALHEIA_NAO_EXPORTAR"))))
                .andExpect(content().string(not(containsString("CARTAO_ALHEIO_NAO_EXPORTAR"))))
                .andExpect(content().string(not(containsString("ALHEIO_NAO_EXPORTAR"))))
                .andExpect(content().string(not(containsString("192.0.2.99"))))
                .andExpect(content().string(org.hamcrest.Matchers.endsWith(
                        ",\"exportacaoConcluida\":true}")));
    }

    @Test
    void exigeBearerERevogacaoImpedeNovaExportacao() throws Exception {
        mockMvc.perform(get("/api/usuarios/me/exportacao"))
                .andExpect(status().isUnauthorized());

        String token = jwtService.gerarToken(titular);
        mockMvc.perform(get("/api/usuarios/me/exportacao")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/usuarios/me/exportacao")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private Usuario usuario(String email) {
        Usuario usuario = new Usuario();
        usuario.setNome(email);
        usuario.setEmail(email);
        usuario.setSenha("SENHA_NAO_EXPORTAR");
        usuario.setAtivo(true);
        usuario.setEmailVerificado(true);
        usuario.setRole(Role.USER);
        return usuarios.saveAndFlush(usuario);
    }

    private ContaFinanceira conta(Usuario usuario, String nome) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(usuario);
        conta.setNome(nome);
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(BigDecimal.ZERO);
        conta.setDataSaldoInicial(LocalDate.of(2026, 12, 1));
        return contas.saveAndFlush(conta);
    }

    private Investimento investimento(Usuario usuario, String ticker) {
        Investimento investimento = new Investimento();
        investimento.setUsuario(usuario);
        investimento.setTicker(ticker);
        investimento.setNome(ticker);
        investimento.setTipoAtivo(TipoAtivo.RENDA_FIXA);
        investimento.setQuantidade(BigDecimal.ONE);
        investimento.setPrecoMedio(new BigDecimal("10.00"));
        investimento.setDataCompra(LocalDate.of(2026, 12, 1));
        return investimentos.saveAndFlush(investimento);
    }

    private void movimentacao(Investimento investimento, ContaFinanceira conta) {
        Movimentacao movimento = new Movimentacao();
        movimento.setInvestimento(investimento);
        movimento.setConta(conta);
        movimento.setTipo(TipoMovimentacao.COMPRA);
        movimento.setQuantidade(BigDecimal.ONE);
        movimento.setPrecoUnitario(new BigDecimal("10.00"));
        movimento.setDataMovimentacao(LocalDateTime.of(2026, 12, 1, 12, 0));
        movimentacoes.saveAndFlush(movimento);
    }

    private CartaoCredito cartao(Usuario usuario, String nome) {
        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(usuario);
        cartao.setNome(nome);
        cartao.setLimiteTotal(new BigDecimal("1000.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(17);
        return cartoes.saveAndFlush(cartao);
    }

    private void fatura(CartaoCredito cartao) {
        FaturaCartao fatura = new FaturaCartao();
        fatura.setCartao(cartao);
        fatura.setAno(2026);
        fatura.setMes(12);
        fatura.setDataFechamento(LocalDate.of(2026, 12, 10));
        fatura.setDataVencimento(LocalDate.of(2026, 12, 17));
        faturas.saveAndFlush(fatura);
    }
}
