package com.investmind.service;

import com.investmind.dto.UsuarioAtualizacaoDTO;
import com.investmind.dto.UsuarioCadastroDTO;
import com.investmind.dto.UsuarioResponseDTO;
import com.investmind.entity.Usuario;
import com.investmind.enums.Role;
import com.investmind.exception.EmailJaCadastradoException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificacaoEmailService verificacaoEmailService;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            VerificacaoEmailService verificacaoEmailService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.verificacaoEmailService =
                verificacaoEmailService;
    }

    public UsuarioResponseDTO cadastrar(UsuarioCadastroDTO dto) {

        if (usuarioRepository.existsByEmail(dto.getEmail())) {
            throw new EmailJaCadastradoException(dto.getEmail());
        }

        Usuario usuario = new Usuario();

        usuario.setNome(dto.getNome());
        usuario.setEmail(dto.getEmail());
        usuario.setSenha(
                passwordEncoder.encode(dto.getSenha())
        );
        usuario.setAtivo(true);
        usuario.setRole(Role.USER);
        usuario.setEmailVerificado(false);

        Usuario salvo =
                usuarioRepository.save(usuario);

        verificacaoEmailService
                .gerarEEnviarCodigo(salvo);

        return converterParaDTO(salvo);
    }

    public List<UsuarioResponseDTO> listarTodos() {
        return usuarioRepository.findAll()
                .stream()
                .map(this::converterParaDTO)
                .toList();
    }

    public UsuarioResponseDTO buscarPorId(
            Long id,
            String emailAutenticado
    ) {

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(
                        () -> new UsuarioNaoEncontradoException(id)
                );

        validarAcesso(
                usuario,
                emailAutenticado
        );

        return converterParaDTO(usuario);
    }

    public UsuarioResponseDTO atualizar(
            Long id,
            UsuarioAtualizacaoDTO dto,
            String emailAutenticado
    ) {

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(
                        () -> new UsuarioNaoEncontradoException(id)
                );

        validarAcesso(
                usuario,
                emailAutenticado
        );

        if (!usuario.getEmail().equals(dto.getEmail())
                && usuarioRepository.existsByEmail(dto.getEmail())) {

            throw new EmailJaCadastradoException(
                    dto.getEmail()
            );
        }

        usuario.setNome(dto.getNome());
        usuario.setEmail(dto.getEmail());

        Usuario atualizado =
                usuarioRepository.save(usuario);

        return converterParaDTO(atualizado);
    }


    private void validarAcesso(
            Usuario usuarioAlvo,
            String emailAutenticado
    ) {

        Usuario usuarioAutenticado =
                usuarioRepository
                        .findByEmail(emailAutenticado)
                        .orElseThrow(
                                () -> new AccessDeniedException(
                                        "Usuário autenticado inválido"
                                )
                        );

        boolean dono =
                usuarioAutenticado
                        .getId()
                        .equals(usuarioAlvo.getId());

        boolean admin =
                usuarioAutenticado.getRole()
                        == Role.ADMIN;

        if (!dono && !admin) {

            throw new AccessDeniedException(
                    "Você não possui permissão para acessar este usuário"
            );
        }
    }

    public void deletar(Long id) {

        if (!usuarioRepository.existsById(id)) {
            throw new UsuarioNaoEncontradoException(id);
        }

        usuarioRepository.deleteById(id);
    }

    private UsuarioResponseDTO converterParaDTO(Usuario usuario) {

        return new UsuarioResponseDTO(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getAtivo(),
                usuario.getRole(),
                usuario.getDataCadastro()
        );
    }
}
