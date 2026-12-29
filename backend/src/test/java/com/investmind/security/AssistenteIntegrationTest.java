package com.investmind.security;

import com.investmind.entity.ConsentimentoAssistente;
import com.investmind.entity.Usuario;
import com.investmind.enums.Role;
import com.investmind.repository.ConsentimentoAssistenteRepository;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AssistenteIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ConsentimentoAssistenteRepository consentimentoRepository;

    @Autowired
    private JwtService jwtService;

    private Usuario usuario;
    private Usuario outroUsuario;

    @BeforeEach
    void setUp() {
        usuario = salvarUsuario("assistente-sara@email.com");
        outroUsuario = salvarUsuario("assistente-outro@email.com");
    }

    @Test
    void deveIsolarConsentimentoEGerarSomenteInsightsLocais()
            throws Exception {
        String token = jwtService.gerarToken(usuario);
        String outroToken = jwtService.gerarToken(outroUsuario);

        mockMvc.perform(autenticado(get("/api/assistente/status"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consentimentoAtivo").value(false))
                .andExpect(jsonPath("$.modo").value("LOCAL"))
                .andExpect(jsonPath(
                        "$.respostasGenerativasDisponiveis"
                ).value(false))
                .andExpect(jsonPath(
                        "$.perguntasLocaisDisponiveis"
                ).value(true))
                .andExpect(jsonPath("$.conversasPersistidas").value(false));

        mockMvc.perform(
                        autenticado(
                                put("/api/assistente/consentimento"),
                                token
                        )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "aceito": true,
                                          "versaoTermos": "1.0"
                                        }
                                        """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consentimentoAtivo").value(true));

        mockMvc.perform(
                        autenticado(get("/api/assistente/status"), outroToken)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consentimentoAtivo").value(false));

        mockMvc.perform(
                        autenticado(get("/api/assistente/insights"), outroToken)
                )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value(
                        "Consentimento necessário"
                ));

        mockMvc.perform(
                        autenticado(get("/api/assistente/insights"), token)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indicadores.competencia").exists())
                .andExpect(jsonPath("$.insights.length()").value(4))
                .andExpect(jsonPath("$.aviso").value(containsString(
                        "Não é recomendação"
                )))
                .andExpect(content().string(not(containsString(
                        usuario.getEmail()
                ))));
    }

    @Test
    void deveResponderPerguntasLocaisQuandoProviderEstaDesabilitado()
            throws Exception {
        consentir(usuario, "1.0");

        mockMvc.perform(
                        autenticado(
                                post("/api/assistente/perguntas"),
                                jwtService.gerarToken(usuario)
                        )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "mensagem": "Como está meu fluxo mensal?"
                                        }
                                        """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provedor").value("LOCAL"))
                .andExpect(jsonPath("$.persistida").value(false))
                .andExpect(jsonPath("$.resposta").value(containsString(
                        "saldo livre registrado"
                )))
                .andExpect(jsonPath("$.aviso").value(containsString(
                        "Não é recomendação"
                )));
    }

    @Test
    void deveRevogarConsentimentoSemApagarRegistrosFinanceiros()
            throws Exception {
        consentir(usuario, "1.0");
        String token = jwtService.gerarToken(usuario);

        mockMvc.perform(
                        autenticado(
                                delete("/api/assistente/consentimento"),
                                token
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consentimentoAtivo").value(false))
                .andExpect(jsonPath("$.revogadoEm").exists());

        mockMvc.perform(
                        autenticado(get("/api/assistente/insights"), token)
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void deveExigirNovoConsentimentoQuandoTermosMudarem()
            throws Exception {
        consentir(usuario, "0.9");
        String token = jwtService.gerarToken(usuario);

        mockMvc.perform(autenticado(get("/api/assistente/status"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consentimentoAtivo").value(false))
                .andExpect(jsonPath("$.requerNovoConsentimento").value(true))
                .andExpect(jsonPath("$.versaoTermos").value("1.0"));

        mockMvc.perform(
                        autenticado(get("/api/assistente/insights"), token)
                )
                .andExpect(status().isForbidden());
    }

    private Usuario salvarUsuario(String email) {
        Usuario novo = new Usuario();
        novo.setNome("Usuário do teste de assistente");
        novo.setEmail(email);
        novo.setSenha("senha-nao-utilizada");
        novo.setAtivo(true);
        novo.setEmailVerificado(true);
        novo.setRole(Role.USER);
        return usuarioRepository.saveAndFlush(novo);
    }

    private void consentir(Usuario dono, String versao) {
        ConsentimentoAssistente consentimento =
                new ConsentimentoAssistente();
        consentimento.setUsuario(dono);
        consentimento.aceitar(versao);
        consentimentoRepository.saveAndFlush(consentimento);
    }

    private org.springframework.test.web.servlet.request
            .MockHttpServletRequestBuilder autenticado(
            org.springframework.test.web.servlet.request
                    .MockHttpServletRequestBuilder request,
            String token
    ) {
        return request.header(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + token
        );
    }
}
