package com.investmind.security;

import com.investmind.entity.Usuario;
import com.investmind.enums.Role;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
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
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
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

    @Test
    void devePermitirPreflightApenasParaOrigemConfigurada() throws Exception {
        mockMvc.perform(
                        options("/api/usuarios/{id}", usuario.getId())
                                .header(
                                        HttpHeaders.ORIGIN,
                                        "http://localhost:5173"
                                )
                                .header(
                                        HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,
                                        "GET"
                                )
                                .header(
                                        HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                        "X-Request-ID"
                                )
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                        "http://localhost:5173"
                ))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        org.hamcrest.Matchers.containsString(
                                "X-Request-ID"
                        )
                ));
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
    void deveResponder404ParaRotaPublicaInexistente() throws Exception {
        mockMvc.perform(get("/api/auth/recurso-inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.erro").value(
                        "Recurso não encontrado"
                ));
    }

    @Test
    void deveResponder405ParaMetodoNaoSuportado() throws Exception {
        mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.erro").value(
                        "Método não permitido"
                ));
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
