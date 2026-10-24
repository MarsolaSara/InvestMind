package com.investmind.scheduler;

import com.investmind.entity.Usuario;
import com.investmind.repository.UsuarioRepository;
import com.investmind.service.RegraCarteiraService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CarteiraScheduler {

    private final UsuarioRepository usuarioRepository;
    private final RegraCarteiraService regraCarteiraService;

    public CarteiraScheduler(
            UsuarioRepository usuarioRepository,
            RegraCarteiraService regraCarteiraService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.regraCarteiraService = regraCarteiraService;
    }

    @Scheduled(cron = "0 0 8 * * *")
    public void analisarCarteiras() {

        List<Usuario> usuarios =
                usuarioRepository.findAll();

        for (Usuario usuario : usuarios) {

            if (Boolean.TRUE.equals(
                    usuario.getAtivo()
            )) {

                regraCarteiraService
                        .analisarCarteira(usuario);
            }
        }
    }
}
