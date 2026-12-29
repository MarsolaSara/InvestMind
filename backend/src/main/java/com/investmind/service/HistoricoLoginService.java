package com.investmind.service;

import com.investmind.entity.HistoricoLogin;
import com.investmind.entity.Usuario;
import com.investmind.dto.HistoricoLoginResponseDTO;
import com.investmind.enums.ResultadoLogin;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.HistoricoLoginRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class HistoricoLoginService {

    private final HistoricoLoginRepository historicoRepository;
    private final UsuarioRepository usuarioRepository;

    public HistoricoLoginService(
            HistoricoLoginRepository historicoRepository,
            UsuarioRepository usuarioRepository
    ) {
        this.historicoRepository = historicoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(readOnly = true)
    public List<HistoricoLoginResponseDTO> listarDoTitular(String email) {
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
        return historicoRepository
                .findTop20ByUsuarioIdOrderByDataDesc(usuario.getId())
                .stream()
                .map(evento -> new HistoricoLoginResponseDTO(
                        evento.getResultado(),
                        evento.getData(),
                        evento.getIp(),
                        evento.getUserAgent()
                ))
                .toList();
    }

    @Transactional
    public void registrar(
            Usuario usuario,
            ResultadoLogin resultado,
            String ip,
            String userAgent
    ) {
        HistoricoLogin historico = new HistoricoLogin();
        historico.setUsuario(usuario);
        historico.setResultado(resultado);
        historico.setIp(limitar(ip, 100));
        historico.setUserAgent(limitar(userAgent, 500));
        historicoRepository.save(historico);
    }

    private String limitar(String valor, int tamanhoMaximo) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String normalizado = valor.trim();
        return normalizado.length() <= tamanhoMaximo
                ? normalizado
                : normalizado.substring(0, tamanhoMaximo);
    }
}
