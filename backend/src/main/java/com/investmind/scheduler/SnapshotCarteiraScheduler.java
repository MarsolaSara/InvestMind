package com.investmind.scheduler;

import com.investmind.entity.Usuario;
import com.investmind.repository.UsuarioRepository;
import com.investmind.service.SnapshotCarteiraService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SnapshotCarteiraScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            SnapshotCarteiraScheduler.class
    );

    private final UsuarioRepository usuarioRepository;
    private final SnapshotCarteiraService snapshotService;

    @Value("${app.scheduling.batch-size:50}")
    private int tamanhoLote = 50;

    public SnapshotCarteiraScheduler(
            UsuarioRepository usuarioRepository,
            SnapshotCarteiraService snapshotService
    ) {
        this.usuarioRepository =
                usuarioRepository;

        this.snapshotService =
                snapshotService;
    }

    @Scheduled(
            cron = "${app.scheduling.snapshots.cron:0 30 18 * * MON-FRI}",
            zone = "${app.time-zone:America/Sao_Paulo}"
    )
    public void gerarSnapshots() {
        int gerados = 0;
        int falhas = 0;
        long ultimoId = 0L;
        int limite = Math.max(1, tamanhoLote);

        while (true) {
            List<Usuario> usuarios;
            try {
                usuarios = usuarioRepository.buscarAtivosAposId(
                        ultimoId,
                        PageRequest.of(0, limite)
                );
            } catch (RuntimeException exception) {
                LOGGER.atError()
                        .addKeyValue("event", "snapshots_job_failed")
                        .setCause(exception)
                        .log("Falha ao carregar usuários para snapshots");
                return;
            }

            if (usuarios.isEmpty()) {
                break;
            }

            for (Usuario usuario : usuarios) {
                if (!Boolean.TRUE.equals(usuario.getAtivo())) {
                    continue;
                }

                try {
                    snapshotService.gerarSnapshot(usuario);
                    gerados++;
                } catch (RuntimeException exception) {
                    falhas++;
                    LOGGER.atError()
                            .addKeyValue("event", "snapshot_generation_failed")
                            .addKeyValue("user_id", usuario.getId())
                            .setCause(exception)
                            .log("Falha ao gerar snapshot de carteira");
                }
            }

            ultimoId = usuarios.get(usuarios.size() - 1).getId();
            if (usuarios.size() < limite) {
                break;
            }
        }

        LOGGER.atInfo()
                .addKeyValue("event", "snapshots_job_completed")
                .addKeyValue("generated_count", gerados)
                .addKeyValue("failure_count", falhas)
                .log("Geração agendada de snapshots concluída");
    }
}
