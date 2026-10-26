package com.investmind.scheduler;

import com.investmind.service.OrcamentoMensalService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;

@Component
public class OrcamentoMensalScheduler {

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
        orcamentoService.avaliarCompetencia(YearMonth.now());
    }
}
