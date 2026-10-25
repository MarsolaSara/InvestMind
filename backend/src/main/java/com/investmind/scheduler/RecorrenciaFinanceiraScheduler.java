package com.investmind.scheduler;

import com.investmind.service.RecorrenciaFinanceiraService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class RecorrenciaFinanceiraScheduler {

    private final RecorrenciaFinanceiraService recorrenciaService;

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
        recorrenciaService.gerarPendentesAte(LocalDate.now());
    }
}
