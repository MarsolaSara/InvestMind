package com.investmind.scheduler;

import com.investmind.service.RecorrenciaFinanceiraService;
import com.investmind.service.ResultadoLoteProcessamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class RecorrenciaFinanceiraScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            RecorrenciaFinanceiraScheduler.class
    );

    private final RecorrenciaFinanceiraService recorrenciaService;

    @Value("${app.scheduling.batch-size:50}")
    private int tamanhoLote = 50;

    public RecorrenciaFinanceiraScheduler(
            RecorrenciaFinanceiraService recorrenciaService
    ) {
        this.recorrenciaService = recorrenciaService;
    }

    @Scheduled(
            cron = "${app.scheduling.recorrencias.cron:0 5 0 * * *}",
            zone = "${app.time-zone:America/Sao_Paulo}"
    )
    public void gerarLancamentosPendentes() {
        LocalDate dataReferencia = LocalDate.now();
        try {
            int limite = Math.max(1, tamanhoLote);
            int totalGerado = 0;
            long ultimoId = 0L;

            while (true) {
                ResultadoLoteProcessamento resultado = recorrenciaService
                        .gerarLotePendenteAte(
                                dataReferencia,
                                ultimoId,
                                limite
                        );
                totalGerado += resultado.resultados();
                ultimoId = resultado.ultimoId();
                if (resultado.itensProcessados() < limite) {
                    break;
                }
            }

            LOGGER.atInfo()
                    .addKeyValue("event", "recurrences_job_completed")
                    .addKeyValue("reference_date", dataReferencia)
                    .addKeyValue("generated_count", totalGerado)
                    .log("Processamento de recorrências concluído");
        } catch (RuntimeException exception) {
            LOGGER.atError()
                    .addKeyValue("event", "recurrences_job_failed")
                    .addKeyValue("reference_date", dataReferencia)
                    .setCause(exception)
                    .log("Falha ao processar recorrências");
        }
    }
}
