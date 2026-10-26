package com.investmind.security;

import com.investmind.dto.LoginRequestDTO;
import com.investmind.entity.HistoricoLogin;
import com.investmind.entity.Usuario;
import com.investmind.enums.ResultadoLogin;
import com.investmind.repository.HistoricoLoginRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.service.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
class AuthPersistenceIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private HistoricoLoginRepository historicoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        limparDados();

        usuario = new Usuario();
        usuario.setNome("Sara");
        usuario.setEmail("sara@email.com");
        usuario.setSenha(passwordEncoder.encode("SenhaCorreta123"));
        usuario.setAtivo(true);
        usuario.setEmailVerificado(true);
        usuario = usuarioRepository.saveAndFlush(usuario);
    }

    @AfterEach
    void tearDown() {
        limparDados();
    }

    @Test
    void devePersistirTentativaEHistoricoMesmoQuandoLoginFalha() {
        LoginRequestDTO dto = new LoginRequestDTO();
        dto.setEmail("SARA@EMAIL.COM");
        dto.setSenha("SenhaIncorreta123");

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(dto, "192.0.2.10", "JUnit Browser")
        );

        Usuario recarregado = usuarioRepository.findById(usuario.getId())
                .orElseThrow();
        List<HistoricoLogin> historicos = historicoRepository
                .findTop20ByUsuarioIdOrderByDataDesc(usuario.getId());

        assertEquals(1, recarregado.getTentativasLogin());
        assertEquals(1, historicos.size());
        assertEquals(ResultadoLogin.SENHA_INCORRETA, historicos.getFirst().getResultado());
        assertEquals("192.0.2.10", historicos.getFirst().getIp());
        assertEquals("JUnit Browser", historicos.getFirst().getUserAgent());
    }

    private void limparDados() {
        historicoRepository.deleteAll();
        usuarioRepository.deleteAll();
    }
}
