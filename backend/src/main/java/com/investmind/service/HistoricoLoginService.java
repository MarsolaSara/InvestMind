package com.investmind.service;

import com.investmind.entity.HistoricoLogin;
import com.investmind.entity.Usuario;
import com.investmind.enums.ResultadoLogin;
import com.investmind.repository.HistoricoLoginRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HistoricoLoginService {

    private final HistoricoLoginRepository historicoRepository;

    public HistoricoLoginService(
            HistoricoLoginRepository historicoRepository
    ) {
        this.historicoRepository = historicoRepository;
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
