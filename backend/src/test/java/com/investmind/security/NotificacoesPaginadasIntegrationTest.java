package com.investmind.security;

import com.investmind.entity.Notificacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoNotificacao;
import com.investmind.repository.NotificacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NotificacoesPaginadasIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private NotificacaoRepository notificacaoRepository;

    @Test
    void paginaSeparadamenteTodasENaoLidasEMarcaTodasApenasDoTitular()
            throws Exception {
        Usuario titular = usuario("titular-notificacoes@email.test");
        Usuario outro = usuario("outro-notificacoes@email.test");
        List<Notificacao> naoLidas = new ArrayList<>();
        for (int index = 0; index < 27; index++) {
            naoLidas.add(notificacao(titular, "Alerta " + index, false));
        }
        Notificacao jaLida = notificacao(titular, "Já lida", true);
        Notificacao alheia = notificacao(outro, "Alheia", false);
        String bearer = "Bearer " + jwtService.gerarToken(titular);
        String outroBearer = "Bearer " + jwtService.gerarToken(outro);

        mockMvc.perform(get("/api/notificacoes/nao-lidas")
                        .param("pagina", "0").param("tamanho", "25")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Page-Number", "0"))
                .andExpect(header().string("X-Page-Size", "25"))
                .andExpect(header().string("X-Has-Next", "true"))
                .andExpect(jsonPath("$.length()").value(25))
                .andExpect(jsonPath("$[0].id").value(naoLidas.get(26).getId()));
        mockMvc.perform(get("/api/notificacoes/nao-lidas")
                        .param("pagina", "1").param("tamanho", "25")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Page-Number", "1"))
                .andExpect(header().string("X-Has-Next", "false"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(naoLidas.get(1).getId()))
                .andExpect(jsonPath("$[1].id").value(naoLidas.get(0).getId()));
        mockMvc.perform(get("/api/notificacoes")
                        .param("pagina", "0").param("tamanho", "25")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Has-Next", "true"))
                .andExpect(jsonPath("$.length()").value(25))
                .andExpect(jsonPath("$[0].id").value(jaLida.getId()));
        mockMvc.perform(get("/api/notificacoes/nao-lidas/count")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(27));

        mockMvc.perform(patch("/api/notificacoes/nao-lidas/lida")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/notificacoes/nao-lidas/count")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(0));
        mockMvc.perform(get("/api/notificacoes/nao-lidas")
                        .param("pagina", "0").param("tamanho", "25")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Has-Next", "false"))
                .andExpect(jsonPath("$.length()").value(0));
        assertEquals(true, notificacaoRepository.findById(naoLidas.get(0).getId())
                .orElseThrow().getLida());
        mockMvc.perform(get("/api/notificacoes/nao-lidas/count")
                        .header(HttpHeaders.AUTHORIZATION, outroBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(1));
        assertEquals(false, notificacaoRepository.findById(alheia.getId())
                .orElseThrow().getLida());
        mockMvc.perform(patch("/api/notificacoes/nao-lidas/lida")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
    }

    @Test
    void mantemLegadoEExigeBearerNosEndpointsNovos() throws Exception {
        Usuario titular = usuario("legado-notificacoes@email.test");
        Notificacao registro = notificacao(titular, "Legado", false);
        String bearer = "Bearer " + jwtService.gerarToken(titular);
        mockMvc.perform(get("/api/notificacoes")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("X-Page-Number"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(registro.getId()));
        mockMvc.perform(get("/api/notificacoes/nao-lidas")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("X-Page-Number"))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/notificacoes")
                        .param("pagina", "-1")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/notificacoes/nao-lidas")
                        .param("tamanho", "101")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/notificacoes/nao-lidas")
                        .param("pagina", "0").param("tamanho", "25"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/notificacoes/nao-lidas/lida"))
                .andExpect(status().isUnauthorized());
        assertEquals(false, notificacaoRepository.findById(registro.getId())
                .orElseThrow().getLida());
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

    private Notificacao notificacao(Usuario usuario, String titulo, boolean lida) {
        Notificacao notificacao = new Notificacao();
        notificacao.setUsuario(usuario);
        notificacao.setTitulo(titulo);
        notificacao.setMensagem("Mensagem de teste");
        notificacao.setTipo(TipoNotificacao.ALERTA);
        notificacao.setLida(lida);
        return notificacaoRepository.saveAndFlush(notificacao);
    }
}
