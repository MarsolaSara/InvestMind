package com.investmind.scheduler;

import com.investmind.entity.Usuario;
import com.investmind.repository.UsuarioRepository;
import com.investmind.service.RegraCarteiraService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CarteiraScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            CarteiraScheduler.class
    );

    private final UsuarioRepository usuarioRepository;
    private final RegraCarteiraService regraCarteiraService;

    public CarteiraScheduler(
            UsuarioRepository usuarioRepository,
            RegraCarteiraService regraCarteiraService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.regraCarteiraService = regraCarteiraService;
    }

    @Scheduled(
            cron = "${app.scheduling.carteiras.cron:0 0 8 * * *}",
            zone = "${app.time-zone:America/Sao_Paulo}"
    )
    public void analisarCarteiras() {
        List<Usuario> usuarios;
        try {
            usuarios = usuarioRepository.findAll();
        } catch (RuntimeException exception) {
            LOGGER.atError()
                    .addKeyValue("event", "portfolios_job_failed")
                    .setCause(exception)
                    .log("Falha ao carregar usuários para análise de carteira");
            return;
        }

        int processados = 0;
        int falhas = 0;

        for (Usuario usuario : usuarios) {
            if (!Boolean.TRUE.equals(usuario.getAtivo())) {
                continue;
            }

            try {
                regraCarteiraService.analisarCarteira(usuario);
                processados++;
            } catch (RuntimeException exception) {
                falhas++;
                LOGGER.atError()
                        .addKeyValue("event", "portfolio_analysis_failed")
                        .addKeyValue("user_id", usuario.getId())
                        .setCause(exception)
                        .log("Falha ao analisar carteira de usuário");
            }
        }

        LOGGER.atInfo()
                .addKeyValue("event", "portfolios_job_completed")
                .addKeyValue("processed_count", processados)
                .addKeyValue("failure_count", falhas)
                .log("Análise agendada de carteiras concluída");
    }
}
