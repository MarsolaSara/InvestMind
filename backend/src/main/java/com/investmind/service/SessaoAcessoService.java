package com.investmind.service;

import com.investmind.dto.SessaoAcessoResponseDTO;
import com.investmind.dto.SessoesAcessoPaginaDTO;
import com.investmind.entity.SessaoAcesso;
import com.investmind.entity.Usuario;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.SessaoAcessoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.security.JwtService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class SessaoAcessoService {

    private final SessaoAcessoRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;

    public SessaoAcessoService(
            SessaoAcessoRepository sessaoRepository,
            UsuarioRepository usuarioRepository,
            JwtService jwtService
    ) {
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public SessoesAcessoPaginaDTO listar(
            String email, String token, int pagina, int tamanho
    ) {
        if (pagina < 0 || tamanho < 1 || tamanho > 50) {
            throw new IllegalArgumentException("Paginação de sessões inválida");
        }
        Usuario usuario = buscarUsuario(email);
        String sessaoAtual = jwtService.validarEExtrair(token)
                .filter(identity -> identity.usuarioId().equals(usuario.getId()))
                .map(JwtService.JwtIdentity::sessaoId)
                .orElse(null);
        Slice<SessaoAcesso> slice = sessaoRepository
                .findByUsuarioIdAndDataRevogacaoIsNullAndDataExpiracaoAfter(
                        usuario.getId(), LocalDateTime.now(),
                        PageRequest.of(pagina, tamanho, Sort.by(
                                Sort.Order.desc("dataCriacao"),
                                Sort.Order.desc("id")
                        ))
                );

        return new SessoesAcessoPaginaDTO(
                slice.getContent().stream()
                        .map(sessao -> new SessaoAcessoResponseDTO(
                                sessao.getId(), sessao.getDataCriacao(),
                                sessao.getDataExpiracao(), sessao.getIp(),
                                sessao.getUserAgent(),
                                sessao.getId().equals(sessaoAtual)
                        ))
                        .toList(),
                pagina,
                slice.hasNext()
        );
    }

    @Transactional
    public boolean encerrarAtual(String email, String token) {
        Usuario usuario = buscarUsuario(email);
        return jwtService.validarEExtrair(token)
                .filter(identity -> identity.usuarioId().equals(usuario.getId()))
                .filter(identity -> identity.email().equalsIgnoreCase(email))
                .map(identity -> encerrarDoUsuario(usuario.getId(), identity.sessaoId()))
                .orElse(false);
    }

    @Transactional
    public boolean encerrar(String email, String sessaoId) {
        return encerrarDoUsuario(buscarUsuario(email).getId(), sessaoId);
    }

    @Transactional
    public void encerrarTodas(String email) {
        Usuario usuario = usuarioRepository.buscarPorEmailParaAtualizacao(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
        usuario.atualizarCredenciais();
        usuarioRepository.saveAndFlush(usuario);
        sessaoRepository.revogarTodas(usuario.getId(), LocalDateTime.now());
    }

    private boolean encerrarDoUsuario(Long usuarioId, String sessaoId) {
        return sessaoRepository.buscarDoUsuarioParaAtualizacao(sessaoId, usuarioId)
                .filter(sessao -> sessao.getDataRevogacao() == null)
                .filter(sessao -> sessao.getDataExpiracao().isAfter(LocalDateTime.now()))
                .map(sessao -> {
                    sessao.revogar(LocalDateTime.now());
                    sessaoRepository.saveAndFlush(sessao);
                    return true;
                })
                .orElse(false);
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }
}
