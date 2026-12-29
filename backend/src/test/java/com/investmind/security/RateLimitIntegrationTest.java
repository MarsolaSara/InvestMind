package com.investmind.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.security.rate-limit.login.max-requests=2",
        "app.security.rate-limit.login.window=600s"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RateLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void deveLimitarLoginPorEnderecoSemBloquearOutroCliente() throws Exception {
        mockMvc.perform(loginFrom("203.0.113.10"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("RateLimit-Limit", "2"))
                .andExpect(header().string("RateLimit-Remaining", "1"));

        mockMvc.perform(loginFrom("203.0.113.10"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("RateLimit-Remaining", "0"));

        mockMvc.perform(loginFrom("203.0.113.10"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("RateLimit-Remaining", "0"))
                .andExpect(header().exists("RateLimit-Reset"))
                .andExpect(header().exists("Retry-After"))
                .andExpect(header().exists("X-Request-ID"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.erro").value(
                        "Limite de requisições excedido"
                ));

        mockMvc.perform(loginFrom("203.0.113.11"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("RateLimit-Remaining", "1"));
    }

    private MockHttpServletRequestBuilder loginFrom(String address) {
        return loginFrom("/api/auth/login", address);
    }

    private MockHttpServletRequestBuilder loginFrom(
            String path,
            String address
    ) {
        return post(path)
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "email": "ausente@example.com",
                          "senha": "SenhaFicticia123"
                        }
                        """);
    }
}
