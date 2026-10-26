package com.investmind.scheduler;

import com.investmind.service.FaturaCartaoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class FaturaCartaoScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            FaturaCartaoScheduler.class
    );

    private final FaturaCartaoService faturaService;

    public FaturaCartaoScheduler(FaturaCartaoService faturaService) {
        this.faturaService = faturaService;
    }

    @Scheduled(
            cron = "${app.scheduling.faturas.cron:0 15 0 * * *}",
            zone = "${app.time-zone:America/Sao_Paulo}"
    )
    public void fecharFaturas() {
        LocalDate dataReferencia = LocalDate.now();
        try {
            int totalFechado = faturaService.fecharPendentes(dataReferencia);
            LOGGER.atInfo()
                    .addKeyValue("event", "invoices_job_completed")
                    .addKeyValue("reference_date", dataReferencia)
                    .addKeyValue("closed_count", totalFechado)
                    .log("Fechamento de faturas concluído");
        } catch (RuntimeException exception) {
            LOGGER.atError()
                    .addKeyValue("event", "invoices_job_failed")
                    .addKeyValue("reference_date", dataReferencia)
                    .setCause(exception)
                    .log("Falha ao fechar faturas");
        }
    }
}
