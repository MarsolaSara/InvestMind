package com.investmind.service;

import com.investmind.dto.LoginInicioResponseDTO;
import com.investmind.dto.LoginRequestDTO;
import com.investmind.dto.LoginResponseDTO;
import com.investmind.dto.Verificar2FADTO;
import com.investmind.email.EmailService;
import com.investmind.entity.DesafioAutenticacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.ResultadoLogin;
import com.investmind.repository.DesafioAutenticacaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private DesafioAutenticacaoRepository desafioRepository;

    @Mock
    private EmailService emailService;

    @Mock
    private HistoricoLoginService historicoLoginService;

    private AuthService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        service = new AuthService(
                usuarioRepository,
                passwordEncoder,
                jwtService,
                desafioRepository,
                emailService,
                historicoLoginService
        );

        usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNome("Sara");
        usuario.setEmail("sara@email.com");
        usuario.setSenha("senha-hash");
        usuario.setAtivo(true);
        usuario.setEmailVerificado(true);
    }

    @Test
    void deveExigirSegundoFatorAposSenhaCorreta() {
        LoginRequestDTO dto = loginDto();
        when(usuarioRepository.buscarPorEmailParaAtualizacao("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Senha123", "senha-hash"))
                .thenReturn(true);
        when(passwordEncoder.encode(anyString())).thenReturn("codigo-hash");
        when(desafioRepository.save(any(DesafioAutenticacao.class)))
                .thenAnswer(invocation -> {
                    DesafioAutenticacao desafio = invocation.getArgument(0);
                    desafio.prePersist();
                    return desafio;
                });

        LoginInicioResponseDTO resposta = service.login(
                dto,
                "127.0.0.1",
                "JUnit"
        );

        assertTrue(resposta.isTwoFactorRequired());
        assertNotNull(resposta.getDesafioId());
        verify(desafioRepository).invalidarPendentesDoUsuario(1L);
        verify(emailService).enviarCodigoLogin(eq("sara@email.com"), anyString());
        verify(jwtService, never()).gerarToken(any());
    }

    @Test
    void deveBloquearContaNaQuintaSenhaIncorretaEAuditarOrigem() {
        usuario.setTentativasLogin(4);
        when(usuarioRepository.buscarPorEmailParaAtualizacao("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Senha123", "senha-hash"))
                .thenReturn(false);

        assertThrows(
                BadCredentialsException.class,
                () -> service.login(loginDto(), "10.0.0.1", "Browser")
        );

        assertEquals(0, usuario.getTentativasLogin());
        assertTrue(usuario.getBloqueadoAte().isAfter(LocalDateTime.now()));
        verify(historicoLoginService).registrar(
                usuario,
                ResultadoLogin.BLOQUEADO,
                "10.0.0.1",
                "Browser"
        );
        verify(emailService, never()).enviarCodigoLogin(anyString(), anyString());
    }

    @Test
    void deveEmitirJwtSomenteAposCodigoCorreto() {
        DesafioAutenticacao desafio = desafio(0);
        Verificar2FADTO dto = verificarDto();
        when(desafioRepository.buscarParaAtualizacao("desafio-1"))
                .thenReturn(Optional.of(desafio));
        when(passwordEncoder.matches("123456", "codigo-hash"))
                .thenReturn(true);
        when(jwtService.gerarToken(usuario, "127.0.0.1", "JUnit"))
                .thenReturn("jwt-valido");

        LoginResponseDTO resposta = service.verificar2FA(
                dto,
                "127.0.0.1",
                "JUnit"
        );

        assertEquals("jwt-valido", resposta.getToken());
        verify(jwtService).gerarToken(usuario, "127.0.0.1", "JUnit");
        assertTrue(desafio.getUsado());
        verify(historicoLoginService).registrar(
                usuario,
                ResultadoLogin.SUCESSO,
                "127.0.0.1",
                "JUnit"
        );
    }

    @Test
    void deveInvalidarDesafioNaQuintaTentativaDeCodigo() {
        DesafioAutenticacao desafio = desafio(4);
        when(desafioRepository.buscarParaAtualizacao("desafio-1"))
                .thenReturn(Optional.of(desafio));
        when(passwordEncoder.matches("123456", "codigo-hash"))
                .thenReturn(false);

        assertThrows(
                LockedException.class,
                () -> service.verificar2FA(
                        verificarDto(),
                        "127.0.0.1",
                        "JUnit"
                )
        );

        assertEquals(5, desafio.getTentativas());
        assertTrue(desafio.getUsado());
        verify(jwtService, never()).gerarToken(any());
        verify(historicoLoginService).registrar(
                usuario,
                ResultadoLogin.BLOQUEADO,
                "127.0.0.1",
                "JUnit"
        );
    }

    private LoginRequestDTO loginDto() {
        LoginRequestDTO dto = new LoginRequestDTO();
        dto.setEmail(" SARA@EMAIL.COM ");
        dto.setSenha("Senha123");
        return dto;
    }

    private Verificar2FADTO verificarDto() {
        Verificar2FADTO dto = new Verificar2FADTO();
        dto.setDesafioId("desafio-1");
        dto.setCodigo("123456");
        return dto;
    }

    private DesafioAutenticacao desafio(int tentativas) {
        DesafioAutenticacao desafio = new DesafioAutenticacao();
        desafio.setUsuario(usuario);
        desafio.setCodigoHash("codigo-hash");
        desafio.setDataExpiracao(LocalDateTime.now().plusMinutes(5));
        desafio.setTentativas(tentativas);
        desafio.setUsado(false);
        return desafio;
    }
}
