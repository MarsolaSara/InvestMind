package com.investmind.scheduler;

import com.investmind.entity.MetaFinanceira;
import com.investmind.repository.MetaFinanceiraRepository;
import com.investmind.service.MetaAutomacaoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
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

    @Value("${app.scheduling.batch-size:50}")
    private int tamanhoLote = 50;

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
        int processadas = 0;
        int falhas = 0;
        long ultimoId = 0L;
        int limite = Math.max(1, tamanhoLote);

        while (true) {
            List<MetaFinanceira> metas;
            try {
                metas = metaRepository.buscarPendentesDeUsuariosAtivosAposId(
                        ultimoId,
                        PageRequest.of(0, limite)
                );
            } catch (RuntimeException exception) {
                LOGGER.atError()
                        .addKeyValue("event", "goals_job_failed")
                        .setCause(exception)
                        .log("Falha ao carregar metas financeiras");
                return;
            }

            if (metas.isEmpty()) {
                break;
            }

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

            ultimoId = metas.get(metas.size() - 1).getId();
            if (metas.size() < limite) {
                break;
            }
        }

        LOGGER.atInfo()
                .addKeyValue("event", "goals_job_completed")
                .addKeyValue("processed_count", processadas)
                .addKeyValue("failure_count", falhas)
                .log("Análise agendada de metas concluída");
    }
}
