package com.investmind.service;

import com.investmind.dto.ExclusaoContaDTO;
import com.investmind.dto.TrocaSenhaDTO;
import com.investmind.dto.UsuarioAtualizacaoDTO;
import com.investmind.dto.UsuarioCadastroDTO;
import com.investmind.dto.UsuarioResponseDTO;
import com.investmind.entity.Usuario;
import com.investmind.enums.Role;
import com.investmind.exception.EmailJaCadastradoException;
import com.investmind.exception.OperacaoIdentidadeInvalidaException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.CodigoVerificacaoRepository;
import com.investmind.repository.DesafioAutenticacaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.security.PoliticaSenha;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificacaoEmailService verificacaoEmailService;
    private final CodigoVerificacaoRepository codigoRepository;
    private final DesafioAutenticacaoRepository desafioRepository;
    private final PoliticaSenha politicaSenha;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            VerificacaoEmailService verificacaoEmailService,
            CodigoVerificacaoRepository codigoRepository,
            DesafioAutenticacaoRepository desafioRepository,
            PoliticaSenha politicaSenha
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.verificacaoEmailService = verificacaoEmailService;
        this.codigoRepository = codigoRepository;
        this.desafioRepository = desafioRepository;
        this.politicaSenha = politicaSenha;
    }

    @Transactional
    public UsuarioResponseDTO cadastrar(UsuarioCadastroDTO dto) {
        String email = normalizarEmail(dto.getEmail());
        politicaSenha.validarCadastro(dto.getSenha());

        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailJaCadastradoException(email);
        }

        Usuario usuario = new Usuario();
        usuario.setNome(dto.getNome().trim());
        usuario.setEmail(email);
        usuario.setSenha(passwordEncoder.encode(dto.getSenha()));
        usuario.setAtivo(true);
        usuario.setRole(Role.USER);
        usuario.setEmailVerificado(false);

        Usuario salvo = usuarioRepository.save(usuario);
        verificacaoEmailService.gerarEEnviarCodigo(salvo);
        return converterParaDTO(salvo);
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponseDTO> listarTodos() {
        return usuarioRepository.findAll()
                .stream()
                .map(this::converterParaDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioResponseDTO buscarPorId(
            Long id,
            String emailAutenticado
    ) {
        Usuario usuario = buscarPorId(id);
        validarAcesso(usuario, emailAutenticado);
        return converterParaDTO(usuario);
    }

    @Transactional
    public UsuarioResponseDTO atualizar(
            Long id,
            UsuarioAtualizacaoDTO dto,
            String emailAutenticado
    ) {
        Usuario usuario = usuarioRepository
                .buscarPorIdParaAtualizacao(id)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(id));
        validarAcesso(usuario, emailAutenticado);
        validarAtivo(usuario);

        String novoEmail = normalizarEmail(dto.getEmail());
        boolean emailAlterado = !usuario.getEmail().equals(novoEmail);
        if (emailAlterado
                && usuarioRepository.existsByEmailIgnoreCaseAndIdNot(
                novoEmail,
                usuario.getId()
        )) {
            throw new EmailJaCadastradoException(novoEmail);
        }

        usuario.setNome(dto.getNome().trim());
        if (emailAlterado) {
            usuario.setEmail(novoEmail);
            usuario.setEmailVerificado(false);
            usuario.atualizarCredenciais();
            invalidarCredenciaisPendentes(usuario.getId());
        }

        Usuario atualizado = usuarioRepository.save(usuario);
        if (emailAlterado) {
            verificacaoEmailService.gerarEEnviarCodigo(atualizado);
        }
        return converterParaDTO(atualizado);
    }

    @Transactional
    public void trocarSenha(String emailAutenticado, TrocaSenhaDTO dto) {
        politicaSenha.validar(dto.getNovaSenha(), dto.getConfirmacaoSenha());
        Usuario usuario = buscarAutenticadoParaAtualizacao(emailAutenticado);
        validarAtivo(usuario);

        if (!passwordEncoder.matches(dto.getSenhaAtual(), usuario.getSenha())) {
            throw new BadCredentialsException("Senha atual inválida");
        }
        if (passwordEncoder.matches(dto.getNovaSenha(), usuario.getSenha())) {
            throw new OperacaoIdentidadeInvalidaException(
                    "A nova senha deve ser diferente da senha atual"
            );
        }

        usuario.setSenha(passwordEncoder.encode(dto.getNovaSenha()));
        usuario.setTentativasLogin(0);
        usuario.setBloqueadoAte(null);
        usuario.atualizarCredenciais();
        invalidarCredenciaisPendentes(usuario.getId());
        usuarioRepository.save(usuario);
    }

    @Transactional
    public void excluirPropriaConta(
            String emailAutenticado,
            ExclusaoContaDTO dto
    ) {
        Usuario usuario = buscarAutenticadoParaAtualizacao(emailAutenticado);
        validarAtivo(usuario);

        if (!passwordEncoder.matches(dto.getSenha(), usuario.getSenha())) {
            throw new BadCredentialsException("Senha inválida");
        }

        usuario.desativar();
        invalidarCredenciaisPendentes(usuario.getId());
        usuarioRepository.save(usuario);
    }

    @Transactional
    public void deletar(Long id, String emailAdministrador) {
        Usuario administrador = usuarioRepository
                .findByEmailIgnoreCase(emailAdministrador)
                .orElseThrow(
                        () -> new AccessDeniedException(
                                "Usuário autenticado inválido"
                        )
                );
        if (administrador.getRole() != Role.ADMIN) {
            throw new AccessDeniedException(
                    "Apenas administradores podem desativar outro usuário"
            );
        }
        if (administrador.getId().equals(id)) {
            throw new OperacaoIdentidadeInvalidaException(
                    "Use a exclusão da própria conta com confirmação de senha"
            );
        }

        Usuario usuario = usuarioRepository
                .buscarPorIdParaAtualizacao(id)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(id));
        if (Boolean.TRUE.equals(usuario.getAtivo())) {
            usuario.desativar();
            invalidarCredenciaisPendentes(usuario.getId());
            usuarioRepository.save(usuario);
        }
    }

    private Usuario buscarPorId(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(id));
    }

    private Usuario buscarAutenticadoParaAtualizacao(String email) {
        return usuarioRepository
                .buscarPorEmailParaAtualizacao(normalizarEmail(email))
                .orElseThrow(
                        () -> new AccessDeniedException(
                                "Usuário autenticado inválido"
                        )
                );
    }

    private void validarAcesso(
            Usuario usuarioAlvo,
            String emailAutenticado
    ) {
        Usuario usuarioAutenticado = usuarioRepository
                .findByEmailIgnoreCase(emailAutenticado)
                .orElseThrow(
                        () -> new AccessDeniedException(
                                "Usuário autenticado inválido"
                        )
                );

        boolean dono = usuarioAutenticado.getId().equals(usuarioAlvo.getId());
        boolean admin = usuarioAutenticado.getRole() == Role.ADMIN;
        if (!dono && !admin) {
            throw new AccessDeniedException(
                    "Você não possui permissão para acessar este usuário"
            );
        }
    }

    private void validarAtivo(Usuario usuario) {
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new OperacaoIdentidadeInvalidaException(
                    "Usuário desativado"
            );
        }
    }

    private void invalidarCredenciaisPendentes(Long usuarioId) {
        desafioRepository.invalidarPendentesDoUsuario(usuarioId);
        codigoRepository.invalidarTodosPendentes(usuarioId);
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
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
