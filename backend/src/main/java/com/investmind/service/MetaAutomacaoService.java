package com.investmind.service;

import com.investmind.entity.MetaFinanceira;
import com.investmind.enums.TipoNotificacao;
import com.investmind.repository.MetaFinanceiraRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Service
public class MetaAutomacaoService {

    private final NotificacaoService notificacaoService;
    private final MetaFinanceiraRepository metaRepository;

    public MetaAutomacaoService(
            NotificacaoService notificacaoService,
            MetaFinanceiraRepository metaRepository
    ) {
        this.notificacaoService =
                notificacaoService;

        this.metaRepository =
                metaRepository;
    }

    @Transactional
    public void analisarMeta(
            MetaFinanceira meta
    ) {

        verificarConclusao(meta);

        if (Boolean.TRUE.equals(
                meta.getConcluida()
        )) {
            return;
        }

        verificarMetaAtrasada(meta);
        verificarPrazoProximo(meta);
    }

    private void verificarConclusao(
            MetaFinanceira meta
    ) {

        if (
                meta.getValorAtual()
                        .compareTo(meta.getValorAlvo()) >= 0
        ) {

            if (!Boolean.TRUE.equals(meta.getConcluida())) {
                meta.setConcluida(true);
                metaRepository.save(meta);
            }

            notificacaoService.criarSeNaoExistir(
                    meta.getUsuario(),
                    "Meta concluída 🎯",
                    "Parabéns! Você atingiu a meta \""
                            + meta.getNome()
                            + "\".",
                    TipoNotificacao.META,
                    "META_CONCLUIDA_" + meta.getId()
            );
        }
    }

    private void verificarMetaAtrasada(
            MetaFinanceira meta
    ) {

        LocalDate hoje =
                LocalDate.now();

        if (
                meta.getDataLimite()
                        .isBefore(hoje)
        ) {

            notificacaoService
                    .criarSeNaoExistir(
                            meta.getUsuario(),

                            "Meta financeira atrasada",

                            "O prazo da meta \""
                                    + meta.getNome()
                                    + "\" terminou em "
                                    + meta.getDataLimite()
                                    + " e ela ainda não foi concluída.",

                            TipoNotificacao.META,

                            "META_ATRASADA_"
                                    + meta.getId()
                    );
        }
    }

    private void verificarPrazoProximo(
            MetaFinanceira meta
    ) {

        LocalDate hoje =
                LocalDate.now();

        if (
                meta.getDataLimite()
                        .isBefore(hoje)
        ) {
            return;
        }

        long diasRestantes =
                ChronoUnit.DAYS.between(
                        hoje,
                        meta.getDataLimite()
                );

        if (
                diasRestantes <= 30
                        &&
                        diasRestantes >= 0
        ) {

            notificacaoService
                    .criarSeNaoExistir(
                            meta.getUsuario(),

                            "Prazo da meta se aproximando",

                            "Faltam "
                                    + diasRestantes
                                    + " dias para o prazo da meta \""
                                    + meta.getNome()
                                    + "\".",

                            TipoNotificacao.META,

                            "META_PRAZO_"
                                    + meta.getId()
                    );
        }
    }
}
