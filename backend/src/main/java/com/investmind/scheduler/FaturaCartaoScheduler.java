package com.investmind.scheduler;

import com.investmind.service.FaturaCartaoService;
import com.investmind.service.ResultadoLoteProcessamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class FaturaCartaoScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            FaturaCartaoScheduler.class
    );

    private final FaturaCartaoService faturaService;

    @Value("${app.scheduling.batch-size:50}")
    private int tamanhoLote = 50;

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
            int limite = Math.max(1, tamanhoLote);
            int totalFechado = 0;
            long ultimoId = 0L;

            while (true) {
                ResultadoLoteProcessamento resultado = faturaService
                        .fecharLotePendente(
                                dataReferencia,
                                ultimoId,
                                limite
                        );
                totalFechado += resultado.resultados();
                ultimoId = resultado.ultimoId();
                if (resultado.itensProcessados() < limite) {
                    break;
                }
            }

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
