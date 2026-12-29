package com.investmind.security;

import com.investmind.repository.CodigoVerificacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:cadastroEmailIsolado;MODE=Oracle;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CadastroEmailIndisponivelIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private CodigoVerificacaoRepository codigos;
    @MockitoBean private JavaMailSender mailSender;

    @Test
    void falhaDeSmtpReverteUsuarioECodigoERetryExplicitoPodeCadastrar() throws Exception {
        doThrow(new MailSendException("detalhe-privado-smtp"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        mvc.perform(cadastro())
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().exists("X-Request-ID"))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.mensagem").value(
                        "Não foi possível confirmar o envio do código. Verifique seu e-mail e tente novamente mais tarde."
                ))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("detalhe-privado-smtp"))));
        assertFalse(usuarios.existsByEmailIgnoreCase("teste-cadastro@example.test"));
        assertEquals(0, codigos.count());

        reset(mailSender);
        mvc.perform(cadastro())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("teste-cadastro@example.test"));
        assertEquals(1, codigos.count());

        mvc.perform(cadastro())
                .andExpect(status().isConflict());
        assertEquals(1, codigos.count());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder cadastro() {
        return post("/api/usuarios")
                .with(request -> { request.setRemoteAddr("192.0.2.58"); return request; })
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome":"Conta Sintética", "email":"teste-cadastro@example.test",
                         "senha":"SenhaDeTeste123!"}
                        """);
    }
}
