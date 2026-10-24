package com.investmind.scheduler;

import com.investmind.entity.Usuario;
import com.investmind.repository.UsuarioRepository;
import com.investmind.service.SnapshotCarteiraService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SnapshotCarteiraScheduler {

    private final UsuarioRepository usuarioRepository;
    private final SnapshotCarteiraService snapshotService;

    public SnapshotCarteiraScheduler(
            UsuarioRepository usuarioRepository,
            SnapshotCarteiraService snapshotService
    ) {
        this.usuarioRepository =
                usuarioRepository;

        this.snapshotService =
                snapshotService;
    }

    @Scheduled(cron = "0 30 18 * * MON-FRI")
    public void gerarSnapshots() {

        List<Usuario> usuarios =
                usuarioRepository.findAll();

        for (Usuario usuario : usuarios) {

            if (
                    Boolean.TRUE.equals(
                            usuario.getAtivo()
                    )
            ) {

                snapshotService
                        .gerarSnapshot(usuario);
            }
        }
    }
}