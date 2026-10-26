package com.investmind.service;

import com.investmind.dto.RedefinirSenhaDTO;
import com.investmind.email.EmailService;
import com.investmind.entity.CodigoVerificacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoCodigoVerificacao;
import com.investmind.repository.CodigoVerificacaoRepository;
import com.investmind.repository.DesafioAutenticacaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.security.PoliticaSenha;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecuperacaoSenhaServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private CodigoVerificacaoRepository codigoRepository;

    @Mock
    private DesafioAutenticacaoRepository desafioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailService emailService;

    private RecuperacaoSenhaService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        service = new RecuperacaoSenhaService(
                usuarioRepository,
                codigoRepository,
                desafioRepository,
                passwordEncoder,
                new PoliticaSenha(),
                emailService
        );

        usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail("sara@email.com");
        usuario.setSenha("senha-antiga-hash");
        usuario.setAtivo(true);
        usuario.setEmailVerificado(true);
    }

    @Test
    void naoDeveRevelarQuandoEmailNaoExiste() {
        when(usuarioRepository.buscarPorEmailParaAtualizacao("ausente@email.com"))
                .thenReturn(Optional.empty());

        service.solicitar(" AUSENTE@EMAIL.COM ");

        verify(emailService, never())
                .enviarCodigoRecuperacaoSenha(anyString(), anyString());
        verify(codigoRepository, never()).save(any());
    }

    @Test
    void deveInvalidarCodigoAnteriorEEnviarNovoCodigo() {
        when(usuarioRepository.buscarPorEmailParaAtualizacao("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(codigoRepository
                .findTopByUsuarioIdAndTipoCodigoAndUsadoFalseOrderByDataCriacaoDesc(
                        1L,
                        TipoCodigoVerificacao.RECUPERACAO_SENHA
                )).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("codigo-hash");

        service.solicitar("sara@email.com");

        verify(codigoRepository).invalidarPendentes(
                1L,
                TipoCodigoVerificacao.RECUPERACAO_SENHA
        );
        verify(codigoRepository).save(any(CodigoVerificacao.class));
        verify(emailService).enviarCodigoRecuperacaoSenha(
                eq("sara@email.com"),
                anyString()
        );
    }

    @Test
    void deveRedefinirSenhaRevogarTokensEDesafios() {
        CodigoVerificacao codigo = codigo(0);
        RedefinirSenhaDTO dto = dto();
        when(usuarioRepository.buscarPorEmailParaAtualizacao("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(codigoRepository
                .findTopByUsuarioIdAndTipoCodigoAndUsadoFalseOrderByDataCriacaoDesc(
                        1L,
                        TipoCodigoVerificacao.RECUPERACAO_SENHA
                )).thenReturn(Optional.of(codigo));
        when(passwordEncoder.matches("123456", "codigo-hash"))
                .thenReturn(true);
        when(passwordEncoder.matches("NovaSenha123", "senha-antiga-hash"))
                .thenReturn(false);
        when(passwordEncoder.encode("NovaSenha123"))
                .thenReturn("nova-senha-hash");

        service.redefinir(dto);

        assertTrue(codigo.getUsado());
        assertEquals("nova-senha-hash", usuario.getSenha());
        assertEquals(1, usuario.getVersaoToken());
        verify(desafioRepository).invalidarPendentesDoUsuario(1L);
        verify(codigoRepository).invalidarPendentes(
                1L,
                TipoCodigoVerificacao.RECUPERACAO_SENHA
        );
    }

    @Test
    void deveInvalidarCodigoNaQuintaTentativa() {
        CodigoVerificacao codigo = codigo(4);
        when(usuarioRepository.buscarPorEmailParaAtualizacao("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(codigoRepository
                .findTopByUsuarioIdAndTipoCodigoAndUsadoFalseOrderByDataCriacaoDesc(
                        1L,
                        TipoCodigoVerificacao.RECUPERACAO_SENHA
                )).thenReturn(Optional.of(codigo));
        when(passwordEncoder.matches("123456", "codigo-hash"))
                .thenReturn(false);

        assertThrows(LockedException.class, () -> service.redefinir(dto()));

        assertEquals(5, codigo.getTentativas());
        assertTrue(codigo.getUsado());
        verify(usuarioRepository, never()).save(usuario);
    }

    private RedefinirSenhaDTO dto() {
        RedefinirSenhaDTO dto = new RedefinirSenhaDTO();
        dto.setEmail("SARA@EMAIL.COM");
        dto.setCodigo("123456");
        dto.setNovaSenha("NovaSenha123");
        dto.setConfirmacaoSenha("NovaSenha123");
        return dto;
    }

    private CodigoVerificacao codigo(int tentativas) {
        CodigoVerificacao codigo = new CodigoVerificacao();
        codigo.setUsuario(usuario);
        codigo.setCodigoHash("codigo-hash");
        codigo.setDataExpiracao(LocalDateTime.now().plusMinutes(5));
        codigo.setTipoCodigo(TipoCodigoVerificacao.RECUPERACAO_SENHA);
        codigo.setTentativas(tentativas);
        codigo.setUsado(false);
        return codigo;
    }
}
