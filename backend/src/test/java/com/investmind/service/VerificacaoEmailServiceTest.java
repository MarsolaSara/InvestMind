package com.investmind.service;

import com.investmind.email.EmailService;
import com.investmind.entity.Usuario;
import com.investmind.repository.CodigoVerificacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VerificacaoEmailServiceTest {

    @Mock
    private CodigoVerificacaoRepository codigoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private EmailService emailService;

    @Mock
    private PasswordEncoder passwordEncoder;

    private VerificacaoEmailService service;

    @BeforeEach
    void setUp() {
        service = new VerificacaoEmailService(
                codigoRepository,
                usuarioRepository,
                emailService,
                passwordEncoder
        );
    }

    @Test
    void deveResponderReenvioSemRevelarEmailInexistente() {
        when(usuarioRepository.buscarPorEmailParaAtualizacao(
                "ausente@example.com"
        )).thenReturn(Optional.empty());

        service.reenviarCodigo(" AUSENTE@EXAMPLE.COM ");

        verify(emailService, never()).enviarCodigoVerificacao(
                anyString(),
                anyString()
        );
        verifyNoInteractions(codigoRepository);
    }

    @Test
    void deveTratarEmailJaConfirmadoComoCodigoInvalido() {
        Usuario usuario = new Usuario();
        usuario.setEmail("sara@example.com");
        usuario.setEmailVerificado(true);
        when(usuarioRepository.buscarPorEmailParaAtualizacao(
                "sara@example.com"
        )).thenReturn(Optional.of(usuario));

        assertThrows(
                BadCredentialsException.class,
                () -> service.confirmar("sara@example.com", "123456")
        );

        verifyNoInteractions(codigoRepository);
    }
}
