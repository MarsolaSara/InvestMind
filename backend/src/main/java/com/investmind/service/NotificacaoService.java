package com.investmind.service;

import com.investmind.dto.NotificacaoResponseDTO;
import com.investmind.entity.Notificacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoNotificacao;
import com.investmind.repository.NotificacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotificacaoService {

    private final NotificacaoRepository notificacaoRepository;
    private final UsuarioRepository usuarioRepository;

    public NotificacaoService(
            NotificacaoRepository notificacaoRepository,
            UsuarioRepository usuarioRepository
    ) {
        this.notificacaoRepository = notificacaoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    public void criar(
            Usuario usuario,
            String titulo,
            String mensagem,
            TipoNotificacao tipo
    ) {

        boolean jaExiste =
                notificacaoRepository
                        .existsByUsuarioIdAndTituloAndLidaFalse(
                                usuario.getId(),
                                titulo
                        );

        if (jaExiste) {
            return;
        }

        Notificacao notificacao = new Notificacao();

        notificacao.setUsuario(usuario);
        notificacao.setTitulo(titulo);
        notificacao.setMensagem(mensagem);
        notificacao.setTipo(tipo);
        notificacao.setLida(false);

        notificacaoRepository.save(notificacao);
    }

    private Usuario buscarUsuario(String email) {

        return usuarioRepository
                .findByEmail(email)
                .orElseThrow(
                        () -> new RuntimeException(
                                "Usuário não encontrado"
                        )
                );
    }

    public List<NotificacaoResponseDTO> listar(
            String email
    ) {

        Usuario usuario =
                usuarioRepository
                        .findByEmail(email)
                        .orElseThrow(
                                () ->
                                        new RuntimeException(
                                                "Usuário não encontrado"
                                        )
                        );

        return notificacaoRepository
                .findByUsuarioIdOrderByDataCriacaoDesc(
                        usuario.getId()
                )
                .stream()
                .map(this::converter)
                .toList();
    }

    public List<NotificacaoResponseDTO> listarNaoLidas(
            String email
    ) {

        Usuario usuario = buscarUsuario(email);

        return notificacaoRepository
                .findByUsuarioIdAndLidaFalseOrderByDataCriacaoDesc(
                        usuario.getId()
                )
                .stream()
                .map(this::converter)
                .toList();
    }

    public long contarNaoLidas(
            String email
    ) {

        Usuario usuario = buscarUsuario(email);

        return notificacaoRepository
                .countByUsuarioIdAndLidaFalse(
                        usuario.getId()
                );
    }

    public NotificacaoResponseDTO marcarComoLida(
            String email,
            Long notificacaoId
    ) {

        Usuario usuario = buscarUsuario(email);

        Notificacao notificacao =
                notificacaoRepository
                        .findByIdAndUsuarioId(
                                notificacaoId,
                                usuario.getId()
                        )
                        .orElseThrow(
                                () -> new RuntimeException(
                                        "Notificação não encontrada"
                                )
                        );

        notificacao.setLida(true);

        Notificacao salva =
                notificacaoRepository.save(notificacao);

        return converter(salva);
    }

    public void excluir(
            String email,
            Long notificacaoId
    ) {

        Usuario usuario = buscarUsuario(email);

        Notificacao notificacao =
                notificacaoRepository
                        .findByIdAndUsuarioId(
                                notificacaoId,
                                usuario.getId()
                        )
                        .orElseThrow(
                                () -> new RuntimeException(
                                        "Notificação não encontrada"
                                )
                        );

        notificacaoRepository.delete(notificacao);
    }

    private NotificacaoResponseDTO converter(
            Notificacao notificacao
    ) {

        return new NotificacaoResponseDTO(
                notificacao.getId(),
                notificacao.getTitulo(),
                notificacao.getMensagem(),
                notificacao.getTipo(),
                notificacao.getLida(),
                notificacao.getDataCriacao()
        );
    }

    public void criarSeNaoExistir(
            Usuario usuario,
            String titulo,
            String mensagem,
            TipoNotificacao tipo,
            String codigoReferencia
    ) {

        boolean jaExiste =
                notificacaoRepository
                        .existsByUsuarioIdAndCodigoReferencia(
                                usuario.getId(),
                                codigoReferencia
                        );

        if (jaExiste) {
            return;
        }

        Notificacao notificacao =
                new Notificacao();

        notificacao.setUsuario(usuario);
        notificacao.setTitulo(titulo);
        notificacao.setMensagem(mensagem);
        notificacao.setTipo(tipo);
        notificacao.setCodigoReferencia(
                codigoReferencia
        );
        notificacao.setLida(false);

        notificacaoRepository.save(
                notificacao
        );
    }
}
