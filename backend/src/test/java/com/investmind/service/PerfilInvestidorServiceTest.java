package com.investmind.service;

import com.investmind.entity.Usuario;
import com.investmind.exception.PerfilInvestidorNaoEncontradoException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.AlternativaRepository;
import com.investmind.repository.PerfilInvestidorRepository;
import com.investmind.repository.PerguntaRepository;
import com.investmind.repository.RespostaUsuarioRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PerfilInvestidorServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private AlternativaRepository alternativaRepository;

    @Mock
    private RespostaUsuarioRepository respostaUsuarioRepository;

    @Mock
    private PerfilInvestidorRepository perfilInvestidorRepository;

    @Mock
    private PerguntaRepository perguntaRepository;

    private PerfilInvestidorService service;

    @BeforeEach
    void setUp() {
        service = new PerfilInvestidorService(
                usuarioRepository,
                alternativaRepository,
                respostaUsuarioRepository,
                perfilInvestidorRepository,
                perguntaRepository
        );
    }

    @Test
    void deveInformarQuandoPerfilAindaNaoFoiCalculado() {
        Usuario usuario = new Usuario();
        usuario.setId(10L);

        when(usuarioRepository.findByEmail("sara@example.com"))
                .thenReturn(Optional.of(usuario));
        when(perfilInvestidorRepository.findByUsuarioId(10L))
                .thenReturn(Optional.empty());

        assertThrows(
                PerfilInvestidorNaoEncontradoException.class,
                () -> service.buscarMeuPerfil("sara@example.com")
        );
    }

    @Test
    void deveUsarExcecaoDeDominioQuandoUsuarioAutenticadoNaoExiste() {
        when(usuarioRepository.findByEmail("inexistente@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                UsuarioNaoEncontradoException.class,
                () -> service.buscarMeuPerfil("inexistente@example.com")
        );
    }
}
