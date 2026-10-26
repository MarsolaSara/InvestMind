package com.investmind.scheduler;

import com.investmind.service.FaturaCartaoService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class FaturaCartaoScheduler {

    private final FaturaCartaoService faturaService;

    public FaturaCartaoScheduler(FaturaCartaoService faturaService) {
        this.faturaService = faturaService;
    }

    @Scheduled(
            cron = "${app.scheduling.faturas.cron:0 15 0 * * *}",
            zone = "${app.time-zone:America/Sao_Paulo}"
    )
    public void fecharFaturas() {
        faturaService.fecharPendentes(LocalDate.now());
    }
}
