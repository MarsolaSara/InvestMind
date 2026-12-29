package com.investmind.scheduler;

import com.investmind.service.OrcamentoMensalService;
import com.investmind.service.ResultadoLoteProcessamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;

@Component
public class OrcamentoMensalScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            OrcamentoMensalScheduler.class
    );

    private final OrcamentoMensalService orcamentoService;

    @Value("${app.scheduling.batch-size:50}")
    private int tamanhoLote = 50;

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
            int limite = Math.max(1, tamanhoLote);
            int totalAvaliado = 0;
            long ultimoId = 0L;

            while (true) {
                ResultadoLoteProcessamento resultado = orcamentoService
                        .avaliarLoteCompetencia(
                                competencia,
                                ultimoId,
                                limite
                        );
                totalAvaliado += resultado.resultados();
                ultimoId = resultado.ultimoId();
                if (resultado.itensProcessados() < limite) {
                    break;
                }
            }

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
