package com.investmind.scheduler;

import com.investmind.entity.MetaFinanceira;
import com.investmind.repository.MetaFinanceiraRepository;
import com.investmind.service.MetaAutomacaoService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MetaFinanceiraScheduler {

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

    @Scheduled(cron = "0 0 8 * * *")
    public void verificarMetas() {

        List<MetaFinanceira> metas =
                metaRepository
                        .findByConcluidaFalse();

        for (MetaFinanceira meta : metas) {

            metaAutomacaoService
                    .analisarMeta(meta);
        }
    }
}