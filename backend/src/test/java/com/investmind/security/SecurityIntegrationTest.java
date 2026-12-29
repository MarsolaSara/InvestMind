package com.investmind.security;

import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.Investimento;
import com.investmind.entity.HistoricoLogin;
import com.investmind.entity.Usuario;
import com.investmind.enums.ResultadoLogin;
import com.investmind.enums.Role;
import com.investmind.enums.TipoAtivo;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.HistoricoLoginRepository;
import com.investmind.repository.SessaoAcessoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ContaFinanceiraRepository contaFinanceiraRepository;

    @Autowired
    private InvestimentoRepository investimentoRepository;

    @Autowired
    private HistoricoLoginRepository historicoLoginRepository;

    @Autowired
    private SessaoAcessoRepository sessaoAcessoRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CartaoCreditoRepository cartaoCreditoRepository;

    @Autowired
    private JwtService jwtService;

    private Usuario usuario;
    private Usuario outroUsuario;
    private Usuario administrador;

    @BeforeEach
    void setUp() {
        usuario = salvarUsuario("sara@email.com", Role.USER);
        outroUsuario = salvarUsuario("outro@email.com", Role.USER);
        administrador = salvarUsuario("admin@email.com", Role.ADMIN);
    }

    @Test
    void deveResponderJsonQuandoJwtNaoForInformado() throws Exception {
        mockMvc.perform(get("/api/usuarios/{id}", usuario.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.erro").value("Não autenticado"));
    }

    @Test
    void deveImpedirUsuarioDeConsultarDadosDeOutroUsuario() throws Exception {
        String token = jwtService.gerarToken(usuario);

        mockMvc.perform(
                        get("/api/usuarios/{id}", outroUsuario.getId())
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token
                                )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.erro").value("Usuário não encontrado"));
    }

    @Test
    void deveExibirSomenteHistoricoDeLoginDoTitular() throws Exception {
        HistoricoLogin proprio = new HistoricoLogin();
        proprio.setUsuario(usuario);
        proprio.setResultado(ResultadoLogin.SUCESSO);
        proprio.setIp("192.0.2.10");
        historicoLoginRepository.saveAndFlush(proprio);

        HistoricoLogin alheio = new HistoricoLogin();
        alheio.setUsuario(outroUsuario);
        alheio.setResultado(ResultadoLogin.BLOQUEADO);
        alheio.setIp("192.0.2.20");
        historicoLoginRepository.saveAndFlush(alheio);

        mockMvc.perform(get("/api/usuarios/me/historico-login")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtService.gerarToken(usuario)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].resultado").value("SUCESSO"))
                .andExpect(jsonPath("$[0].ip").value("192.0.2.10"))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("192.0.2.20")
                )));

        mockMvc.perform(get("/api/usuarios/me/historico-login"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void devePermitirAdministradorConsultarOutroUsuario() throws Exception {
        mockMvc.perform(
                        get("/api/usuarios/{id}", usuario.getId())
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + jwtService.gerarToken(
                                                administrador
                                        )
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("sara@email.com"));
    }

    @Test
    void deveOcultarContaFinanceiraPertencenteAOutroUsuario() throws Exception {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(outroUsuario);
        conta.setNome("Conta de outro usuário");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(BigDecimal.ZERO);
        conta.setDataSaldoInicial(LocalDate.now());
        conta = contaFinanceiraRepository.saveAndFlush(conta);

        mockMvc.perform(
                        get("/api/contas/{id}", conta.getId())
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + jwtService.gerarToken(usuario)
                                )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.erro").value(
                        "Conta financeira não encontrada"
                ));
    }

    @Test
    void deveOcultarInvestimentoEMovimentacoesDeOutroUsuario()
            throws Exception {
        Investimento investimento = new Investimento();
        investimento.setUsuario(outroUsuario);
        investimento.setTicker("CDB-TESTE");
        investimento.setNome("Renda fixa de outro usuário");
        investimento.setTipoAtivo(TipoAtivo.RENDA_FIXA);
        investimento.setQuantidade(BigDecimal.ONE);
        investimento.setPrecoMedio(new BigDecimal("100.00"));
        investimento.setDataCompra(LocalDate.now());
        investimento = investimentoRepository.saveAndFlush(investimento);

        String token = jwtService.gerarToken(usuario);

        mockMvc.perform(
                        get("/api/investimentos/{id}", investimento.getId())
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token
                                )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value(
                        "Investimento não encontrado"
                ));

        mockMvc.perform(
                        get(
                                "/api/investimentos/{id}/movimentacoes",
                                investimento.getId()
                        ).header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value(
                        "Investimento não encontrado"
                ));
    }

    @Test
    void deveOcultarCartaoEComprasDeOutroUsuario() throws Exception {
        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(outroUsuario);
        cartao.setNome("Cartão de outro usuário");
        cartao.setLimiteTotal(new BigDecimal("1000.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(17);
        cartao = cartaoCreditoRepository.saveAndFlush(cartao);

        String token = jwtService.gerarToken(usuario);

        mockMvc.perform(
                        get("/api/cartoes/{id}", cartao.getId())
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token
                                )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value(
                        "Recurso de cartão não encontrado"
                ));

        mockMvc.perform(
                        get("/api/compras-cartao")
                                .param("cartaoId", cartao.getId().toString())
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token
                                )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value(
                        "Recurso de cartão não encontrado"
                ));

        mockMvc.perform(
                        delete("/api/cartoes/{id}", cartao.getId())
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token
                                )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value(
                        "Recurso de cartão não encontrado"
                ));
    }

    @Test
    void deveResponder404AoMarcarNotificacaoInexistenteComoLida()
            throws Exception {
        mockMvc.perform(
                        patch("/api/notificacoes/{id}/lida", Long.MAX_VALUE)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + jwtService.gerarToken(usuario)
                                )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.erro").value(
                        "Notificação não encontrada"
                ));
    }

    @Test
    void deveResponder404AoExcluirNotificacaoInexistente() throws Exception {
        mockMvc.perform(
                        delete("/api/notificacoes/{id}", Long.MAX_VALUE)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + jwtService.gerarToken(usuario)
                                )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.erro").value(
                        "Notificação não encontrada"
                ));
    }

    @Test
    void deveAceitarJwtValidoDoProprioUsuario() throws Exception {
        String token = jwtService.gerarToken(usuario);

        mockMvc.perform(
                        get("/api/usuarios/{id}", usuario.getId())
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("sara@email.com"));
    }

    @Test
    void logoutRevogaApenasASessaoAtual() throws Exception {
        String tokenAtual = jwtService.gerarToken(usuario);
        String outraSessao = jwtService.gerarToken(usuario);

        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAtual))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/usuarios/{id}", usuario.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAtual))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/usuarios/{id}", usuario.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outraSessao))
                .andExpect(status().isOk());
    }

    @Test
    void somenteOTitularPodeEncerrarUmaSessaoIndividual() throws Exception {
        String tokenAtual = jwtService.gerarToken(usuario);
        String sessaoAlvo = jwtService.gerarToken(usuario);
        String tokenAlheio = jwtService.gerarToken(outroUsuario);
        String idAlvo = jwtService.validarEExtrair(sessaoAlvo).orElseThrow().sessaoId();

        mockMvc.perform(delete("/api/auth/sessoes/{id}", idAlvo)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAlheio))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/usuarios/{id}", usuario.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sessaoAlvo))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/sessoes")
                        .param("tamanho", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAtual))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessoes.length()").value(1))
                .andExpect(jsonPath("$.temProxima").value(true));

        mockMvc.perform(get("/api/auth/sessoes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAlheio))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessoes.length()").value(1))
                .andExpect(jsonPath("$.sessoes[0].atual").value(true))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(idAlvo)
                )));

        mockMvc.perform(delete("/api/auth/sessoes/{id}", idAlvo)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAtual))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/usuarios/{id}", usuario.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sessaoAlvo))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/usuarios/{id}", usuario.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAtual))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/auth/sessoes/{id}", idAlvo)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAtual))
                .andExpect(status().isNotFound());
    }

    @Test
    void sessaoExpiradaNoBancoNaoAutenticaMesmoComJwtAindaValido() throws Exception {
        String token = jwtService.gerarToken(usuario);
        String id = jwtService.validarEExtrair(token).orElseThrow().sessaoId();
        jdbcTemplate.update("""
                UPDATE sessoes_acesso
                SET data_criacao = ?, data_expiracao = ?
                WHERE id = ?
                """, LocalDateTime.now().minusHours(1),
                LocalDateTime.now().minusMinutes(1), id);

        mockMvc.perform(get("/api/auth/sessoes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listarSessoesRejeitaPaginacaoInvalida() throws Exception {
        String token = jwtService.gerarToken(usuario);

        mockMvc.perform(get("/api/auth/sessoes")
                        .param("tamanho", "51")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/auth/sessoes")
                        .param("pagina", "-1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void encerrarTodasRevogaTokensDoTitularSemAfetarOutroUsuario()
            throws Exception {
        String primeiro = jwtService.gerarToken(usuario);
        String segundo = jwtService.gerarToken(usuario);
        String alheio = jwtService.gerarToken(outroUsuario);

        mockMvc.perform(delete("/api/auth/sessoes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + primeiro))
                .andExpect(status().isNoContent());

        for (String token : new String[]{primeiro, segundo}) {
            mockMvc.perform(get("/api/usuarios/{id}", usuario.getId())
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(get("/api/usuarios/{id}", outroUsuario.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alheio))
                .andExpect(status().isOk());
        // Simula um 2FA que ainda tinha a versão anterior do usuário em memória.
        Usuario leituraAnterior = new Usuario();
        leituraAnterior.setId(usuario.getId());
        leituraAnterior.setEmail(usuario.getEmail());
        leituraAnterior.setRole(usuario.getRole());
        String tokenAtrasado = jwtService.gerarToken(leituraAnterior);
        mockMvc.perform(get("/api/usuarios/{id}", usuario.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAtrasado))
                .andExpect(status().isUnauthorized());
        assertFalse(sessaoAcessoRepository
                .existsByIdAndUsuarioIdAndDataRevogacaoIsNullAndDataExpiracaoAfter(
                        jwtService.validarEExtrair(primeiro).orElseThrow().sessaoId(),
                        usuario.getId(), LocalDateTime.now()
                ));
    }

    @Test
    void tokenAssinadoSemSessaoRegistradaNaoAutentica() throws Exception {
        String token = jwtService.gerarToken(usuario);
        String id = jwtService.validarEExtrair(token).orElseThrow().sessaoId();
        sessaoAcessoRepository.deleteById(id);
        sessaoAcessoRepository.flush();

        mockMvc.perform(get("/api/usuarios/{id}", usuario.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRevogarJwtQuandoVersaoDeCredenciaisMudar() throws Exception {
        String tokenAntigo = jwtService.gerarToken(usuario);
        usuario.atualizarCredenciais();
        usuarioRepository.saveAndFlush(usuario);

        mockMvc.perform(
                        get("/api/usuarios/{id}", usuario.getId())
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + tokenAntigo
                                )
                )
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void deveNegarRotaAdministrativaParaUsuarioComum() throws Exception {
        String token = jwtService.gerarToken(usuario);

        mockMvc.perform(
                        get("/api/usuarios")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token
                                )
                )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.erro").value("Acesso negado"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://localhost:5173",
            "http://127.0.0.1:5173"
    })
    void devePermitirPreflightApenasParaOrigemConfigurada(String origem)
            throws Exception {
        mockMvc.perform(
                        options("/api/usuarios/{id}", usuario.getId())
                                .header(
                                        HttpHeaders.ORIGIN,
                                        origem
                                )
                                .header(
                                        HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,
                                        "GET"
                                )
                                 .header(
                                         HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                         "X-Request-ID, Idempotency-Key"
                                 )
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                        origem
                ))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        org.hamcrest.Matchers.containsString(
                                 "X-Request-ID"
                         )
                ))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        org.hamcrest.Matchers.containsString(
                                "Idempotency-Key"
                        )
                ));
    }

    @Test
    void deveProcessarLoginOriginadoDoEnderecoLoopback() throws Exception {
        mockMvc.perform(
                        post("/api/auth/login")
                                .header(
                                        HttpHeaders.ORIGIN,
                                        "http://127.0.0.1:5173"
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "email": "inexistente@example.com",
                                          "senha": "senha-inexistente"
                                        }
                                        """)
                )
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                        "http://127.0.0.1:5173"
                ))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.erro").value("Credenciais inválidas"));
    }

    @Test
    void deveExporHeadersDePaginacaoParaOFrontend() throws Exception {
        mockMvc.perform(
                        get("/actuator/health")
                                .header(
                                        HttpHeaders.ORIGIN,
                                        "http://localhost:5173"
                                )
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString(
                                        "X-Page-Number"
                                ),
                                org.hamcrest.Matchers.containsString(
                                        "X-Page-Size"
                                ),
                                org.hamcrest.Matchers.containsString(
                                        "X-Has-Next"
                                )
                        )
                ));
    }

    @Test
    void deveRecusarPreflightDeOrigemNaoConfigurada() throws Exception {
        mockMvc.perform(
                        options("/api/usuarios/{id}", usuario.getId())
                                .header(
                                        HttpHeaders.ORIGIN,
                                        "https://origem-invalida.example"
                                )
                                .header(
                                        HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,
                                        "GET"
                                )
                )
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN
                ));
    }

    @Test
    void deveAceitarBearerSemCriarSessaoOuExigirCsrf() throws Exception {
        mockMvc.perform(
                        post("/api/carteira/analisar")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + jwtService.gerarToken(usuario)
                                )
                )
                .andExpect(status().isNoContent())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    void devePublicarDocumentacaoOpenApiESwagger() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.info.title").value("InvestMind API"))
                .andExpect(jsonPath(
                        "$.components.securitySchemes.bearerAuth.type"
                ).value("http"));

        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    void deveManterHealthEInfoPublicos() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "X-Content-Type-Options",
                        "nosniff"
                ))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string(
                        "Content-Security-Policy",
                        "default-src 'none'; frame-ancestors 'none'; "
                                + "base-uri 'none'"
                ))
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value(
                        "investmind-backend"
                ));
    }

    @Test
    void deveProtegerMetricasParaAdministradores() throws Exception {
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(
                        get("/actuator/metrics")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + jwtService.gerarToken(usuario)
                                )
                )
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        get("/actuator/metrics")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer "
                                                + jwtService.gerarToken(
                                                administrador
                                        )
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.names").isArray());
    }

    @Test
    void devePropagarIdentificadorDeRequisicaoValido() throws Exception {
        mockMvc.perform(
                        get("/actuator/health")
                                .header("X-Request-ID", "frontend-123")
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "X-Request-ID",
                        "frontend-123"
                ));
    }

    @Test
    void deveGerarIdentificadorQuandoRecebidoForInvalido() throws Exception {
        mockMvc.perform(
                        get("/actuator/health")
                                .header("X-Request-ID", "valor inválido")
                )
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Request-ID"))
                .andExpect(header().string(
                        "X-Request-ID",
                        org.hamcrest.Matchers.not("valor inválido")
                ));
    }

    @Test
    void deveExigirAutenticacaoParaRotaAuthNaoDeclarada() throws Exception {
        mockMvc.perform(get("/api/auth/recurso-inexistente"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(
                        get("/api/auth/recurso-inexistente")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + jwtService.gerarToken(usuario)
                                )
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.erro").value(
                        "Recurso não encontrado"
                ));
    }

    @Test
    void deveResponder405ParaMetodoNaoSuportado() throws Exception {
        mockMvc.perform(
                        get("/api/auth/login")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + jwtService.gerarToken(usuario)
                                )
                )
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.erro").value(
                        "Método não permitido"
                ));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/financeiro/lancamentos?ano=2026&mes=13",
            "/api/transferencias?ano=2026&mes=13",
            "/api/orcamentos?ano=2026&mes=13"
    })
    void deveResponder400ParaMesInvalido(String endpoint) throws Exception {
        mockMvc.perform(
                        get(endpoint)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer " + jwtService.gerarToken(usuario)
                                )
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.erro").value("Parâmetro inválido"));
    }

    private Usuario salvarUsuario(String email, Role role) {
        Usuario novoUsuario = new Usuario();
        novoUsuario.setNome(email);
        novoUsuario.setEmail(email);
        novoUsuario.setSenha("hash-nao-utilizado");
        novoUsuario.setAtivo(true);
        novoUsuario.setEmailVerificado(true);
        novoUsuario.setRole(role);
        return usuarioRepository.saveAndFlush(novoUsuario);
    }
}
