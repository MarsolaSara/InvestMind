package com.investmind.service;

import com.investmind.dto.ExclusaoContaDTO;
import com.investmind.dto.TrocaSenhaDTO;
import com.investmind.dto.UsuarioAtualizacaoDTO;
import com.investmind.entity.Usuario;
import com.investmind.repository.CodigoVerificacaoRepository;
import com.investmind.repository.DesafioAutenticacaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.security.PoliticaSenha;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private VerificacaoEmailService verificacaoEmailService;

    @Mock
    private CodigoVerificacaoRepository codigoRepository;

    @Mock
    private DesafioAutenticacaoRepository desafioRepository;

    private UsuarioService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        service = new UsuarioService(
                usuarioRepository,
                passwordEncoder,
                verificacaoEmailService,
                codigoRepository,
                desafioRepository,
                new PoliticaSenha()
        );

        usuario = usuario(1L, "sara@email.com");
        usuario.setSenha("senha-hash");
    }

    @Test
    void deveTrocarSenhaERevogarCredenciaisAnteriores() {
        TrocaSenhaDTO dto = new TrocaSenhaDTO();
        dto.setSenhaAtual("SenhaAtual123");
        dto.setNovaSenha("NovaSenha123");
        dto.setConfirmacaoSenha("NovaSenha123");
        when(usuarioRepository.buscarPorEmailParaAtualizacao("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("SenhaAtual123", "senha-hash"))
                .thenReturn(true);
        when(passwordEncoder.matches("NovaSenha123", "senha-hash"))
                .thenReturn(false);
        when(passwordEncoder.encode("NovaSenha123"))
                .thenReturn("nova-senha-hash");

        service.trocarSenha("sara@email.com", dto);

        assertEquals("nova-senha-hash", usuario.getSenha());
        assertEquals(1, usuario.getVersaoToken());
        verify(desafioRepository).invalidarPendentesDoUsuario(1L);
        verify(codigoRepository).invalidarTodosPendentes(1L);
    }

    @Test
    void deveExcluirContaLogicamenteComConfirmacaoDeSenha() {
        ExclusaoContaDTO dto = new ExclusaoContaDTO();
        dto.setSenha("SenhaAtual123");
        when(usuarioRepository.buscarPorEmailParaAtualizacao("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("SenhaAtual123", "senha-hash"))
                .thenReturn(true);

        service.excluirPropriaConta("sara@email.com", dto);

        assertFalse(usuario.getAtivo());
        assertNotNull(usuario.getDataExclusao());
        assertEquals(1, usuario.getVersaoToken());
        verify(usuarioRepository).save(usuario);
        verify(desafioRepository).invalidarPendentesDoUsuario(1L);
        verify(codigoRepository).invalidarTodosPendentes(1L);
    }

    @Test
    void deveRevogarTokenEExigirNovaConfirmacaoAoAlterarEmail() {
        UsuarioAtualizacaoDTO dto = new UsuarioAtualizacaoDTO();
        dto.setNome("Sara Atualizada");
        dto.setEmail(" NOVO@EMAIL.COM ");
        when(usuarioRepository.buscarPorIdParaAtualizacao(1L))
                .thenReturn(Optional.of(usuario));
        when(usuarioRepository.findByEmailIgnoreCase("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(usuarioRepository.existsByEmailIgnoreCaseAndIdNot(
                "novo@email.com",
                1L
        )).thenReturn(false);
        when(usuarioRepository.save(usuario)).thenReturn(usuario);

        service.atualizar(1L, dto, "sara@email.com");

        assertEquals("novo@email.com", usuario.getEmail());
        assertFalse(usuario.getEmailVerificado());
        assertEquals(1, usuario.getVersaoToken());
        verify(verificacaoEmailService).gerarEEnviarCodigo(usuario);
    }

    @Test
    void deveImpedirAcessoAUsuarioDeOutroDono() {
        Usuario outroUsuario = usuario(2L, "outro@email.com");
        when(usuarioRepository.findById(2L))
                .thenReturn(Optional.of(outroUsuario));
        when(usuarioRepository.findByEmailIgnoreCase("sara@email.com"))
                .thenReturn(Optional.of(usuario));

        assertThrows(
                AccessDeniedException.class,
                () -> service.buscarPorId(2L, "sara@email.com")
        );
    }

    private Usuario usuario(Long id, String email) {
        Usuario novoUsuario = new Usuario();
        novoUsuario.setId(id);
        novoUsuario.setNome("Usuário " + id);
        novoUsuario.setEmail(email);
        novoUsuario.setAtivo(true);
        novoUsuario.setEmailVerificado(true);
        return novoUsuario;
    }
}
