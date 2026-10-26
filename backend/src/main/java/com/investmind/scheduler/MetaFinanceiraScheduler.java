package com.investmind.scheduler;

import com.investmind.entity.MetaFinanceira;
import com.investmind.repository.MetaFinanceiraRepository;
import com.investmind.service.MetaAutomacaoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MetaFinanceiraScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            MetaFinanceiraScheduler.class
    );

    private final MetaFinanceiraRepository metaRepository;
    private final MetaAutomacaoService metaAutomacaoService;

    public MetaFinanceiraScheduler(
            MetaFinanceiraRepository metaRepository,
            MetaAutomacaoService metaAutomacaoService
    ) {
        this.metaRepository =
                metaRepository;

        this.metaAutomacaoService =
                metaAutomacaoService;
    }

    @Scheduled(
            cron = "${app.scheduling.metas.cron:0 0 8 * * *}",
            zone = "${app.time-zone:America/Sao_Paulo}"
    )
    public void verificarMetas() {
        List<MetaFinanceira> metas;
        try {
            metas = metaRepository.buscarPendentesDeUsuariosAtivos();
        } catch (RuntimeException exception) {
            LOGGER.atError()
                    .addKeyValue("event", "goals_job_failed")
                    .setCause(exception)
                    .log("Falha ao carregar metas financeiras");
            return;
        }

        int processadas = 0;
        int falhas = 0;

        for (MetaFinanceira meta : metas) {
            try {
                metaAutomacaoService.analisarMeta(meta);
                processadas++;
            } catch (RuntimeException exception) {
                falhas++;
                LOGGER.atError()
                        .addKeyValue("event", "goal_analysis_failed")
                        .addKeyValue("goal_id", meta.getId())
                        .addKeyValue(
                                "user_id",
                                meta.getUsuario().getId()
                        )
                        .setCause(exception)
                        .log("Falha ao analisar meta financeira");
            }
        }

        LOGGER.atInfo()
                .addKeyValue("event", "goals_job_completed")
                .addKeyValue("processed_count", processadas)
                .addKeyValue("failure_count", falhas)
                .log("Análise agendada de metas concluída");
    }
}
