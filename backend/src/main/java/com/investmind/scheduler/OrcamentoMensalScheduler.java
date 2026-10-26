package com.investmind.scheduler;

import com.investmind.service.OrcamentoMensalService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;

@Component
public class OrcamentoMensalScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            OrcamentoMensalScheduler.class
    );

    private final OrcamentoMensalService orcamentoService;

    public OrcamentoMensalScheduler(
            OrcamentoMensalService orcamentoService
    ) {
        this.orcamentoService = orcamentoService;
    }

    @Scheduled(
            cron = "${app.scheduling.orcamentos.cron:0 30 0 * * *}",
            zone = "${app.time-zone:America/Sao_Paulo}"
    )
    public void avaliarOrcamentosAtuais() {
        YearMonth competencia = YearMonth.now();
        try {
            int totalAvaliado = orcamentoService.avaliarCompetencia(
                    competencia
            );
            LOGGER.atInfo()
                    .addKeyValue("event", "budgets_job_completed")
                    .addKeyValue("reference_month", competencia)
                    .addKeyValue("evaluated_count", totalAvaliado)
                    .log("Avaliação de orçamentos concluída");
        } catch (RuntimeException exception) {
            LOGGER.atError()
                    .addKeyValue("event", "budgets_job_failed")
                    .addKeyValue("reference_month", competencia)
                    .setCause(exception)
                    .log("Falha ao avaliar orçamentos");
        }
    }
}
