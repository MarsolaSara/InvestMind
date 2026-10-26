package com.investmind.service;

import com.investmind.entity.Investimento;
import com.investmind.entity.PerfilInvestidor;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoAtivo;
import com.investmind.enums.TipoNotificacao;
import com.investmind.enums.TipoPerfilInvestidor;
import com.investmind.exception.TickerNaoEncontradoException;
import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.PerfilInvestidorRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

@Service
public class RegraCarteiraService {

    private final InvestimentoRepository investimentoRepository;
    private final PerfilInvestidorRepository perfilInvestidorRepository;
    private final BrapiClient brapiClient;
    private final NotificacaoService notificacaoService;

    public RegraCarteiraService(
            InvestimentoRepository investimentoRepository,
            PerfilInvestidorRepository perfilInvestidorRepository,
            BrapiClient brapiClient,
            NotificacaoService notificacaoService
    ) {
        this.investimentoRepository = investimentoRepository;
        this.perfilInvestidorRepository = perfilInvestidorRepository;
        this.brapiClient = brapiClient;
        this.notificacaoService = notificacaoService;
    }

    public void analisarCarteira(
            Usuario usuario
    ) {

        List<Investimento> investimentos =
                investimentoRepository
                        .findByUsuarioIdAndAtivoTrue(
                                usuario.getId()
                        );

        if (investimentos.isEmpty()) {
            return;
        }

        PerfilInvestidor perfil =
                perfilInvestidorRepository
                        .findByUsuarioId(
                                usuario.getId()
                        )
                        .orElse(null);

        if (perfil == null) {
            return;
        }

        List<String> tickers =
                investimentos
                        .stream()
                        .filter(this::usaCotacaoBrapiB3)
                        .filter(investimento ->
                                investimento.getTicker() != null
                                        &&
                                        !investimento
                                                .getTicker()
                                                .isBlank()
                        )
                        .map(investimento ->
                                investimento
                                        .getTicker()
                                        .trim()
                                        .toUpperCase()
                        )
                        .distinct()
                        .toList();

        Map<String, BrapiCotacaoDataDTO> cotacoes =
                brapiClient.buscarCotacoes(
                        tickers
                );

        verificarConcentracao(
                usuario,
                investimentos,
                cotacoes
        );

        verificarCompatibilidadePerfil(
                usuario,
                perfil,
                investimentos,
                cotacoes
        );
    }

    private void verificarConcentracao(
            Usuario usuario,
            List<Investimento> investimentos,
            Map<String, BrapiCotacaoDataDTO> cotacoes
    ) {

        BigDecimal patrimonioTotal =
                calcularPatrimonioTotal(
                        investimentos,
                        cotacoes
                );

        if (
                patrimonioTotal.compareTo(
                        BigDecimal.ZERO
                ) == 0
        ) {
            return;
        }

        for (Investimento investimento : investimentos) {

            if (
                    investimento.getQuantidade() == null
                            ||
                            investimento
                                    .getQuantidade()
                                    .compareTo(
                                            BigDecimal.ZERO
                                    ) <= 0
            ) {
                continue;
            }

            BigDecimal valorAtual =
                    calcularValorAtual(
                            investimento,
                            cotacoes
                    );

            if (valorAtual == null) {
                continue;
            }

            BigDecimal percentual =
                    valorAtual
                            .divide(
                                    patrimonioTotal,
                                    6,
                                    RoundingMode.HALF_UP
                            )
                            .multiply(
                                    BigDecimal.valueOf(100)
                            );

            if (
                    percentual.compareTo(
                            BigDecimal.valueOf(50)
                    ) > 0
            ) {

                notificacaoService.criar(
                        usuario,

                        "Concentração elevada em "
                                + investimento.getTicker(),

                        "O ativo "
                                + investimento.getTicker()
                                + " representa aproximadamente "
                                + percentual.setScale(
                                2,
                                RoundingMode.HALF_UP
                        )
                                + "% da sua carteira.",

                        TipoNotificacao.RISCO
                );
            }
        }
    }

    private void verificarCompatibilidadePerfil(
            Usuario usuario,
            PerfilInvestidor perfil,
            List<Investimento> investimentos,
            Map<String, BrapiCotacaoDataDTO> cotacoes
    ) {

        BigDecimal patrimonioTotal =
                calcularPatrimonioTotal(
                        investimentos,
                        cotacoes
                );

        if (
                patrimonioTotal.compareTo(
                        BigDecimal.ZERO
                ) == 0
        ) {
            return;
        }

        BigDecimal rendaVariavel =
                BigDecimal.ZERO;

        for (Investimento investimento : investimentos) {

            if (
                    investimento.getQuantidade() == null
                            ||
                            investimento
                                    .getQuantidade()
                                    .compareTo(
                                            BigDecimal.ZERO
                                    ) <= 0
            ) {
                continue;
            }

            if (
                    investimento.getTipoAtivo()
                            == TipoAtivo.ACAO
                            ||
                            investimento.getTipoAtivo()
                                    == TipoAtivo.FII
                            ||
                            investimento.getTipoAtivo()
                                    == TipoAtivo.ETF
                            ||
                            investimento.getTipoAtivo()
                                    == TipoAtivo.BDR
            ) {

                BigDecimal valorAtual =
                        calcularValorAtual(
                                investimento,
                                cotacoes
                        );

                if (valorAtual == null) {
                    continue;
                }

                rendaVariavel =
                        rendaVariavel.add(
                                valorAtual
                        );
            }
        }

        BigDecimal percentual =
                rendaVariavel
                        .divide(
                                patrimonioTotal,
                                6,
                                RoundingMode.HALF_UP
                        )
                        .multiply(
                                BigDecimal.valueOf(100)
                        );

        TipoPerfilInvestidor tipo =
                perfil.getTipoPerfil();

        if (
                tipo == TipoPerfilInvestidor.CONSERVADOR
                        &&
                        percentual.compareTo(
                                BigDecimal.valueOf(30)
                        ) > 0
        ) {

            notificacaoService.criar(
                    usuario,

                    "Carteira incompatível com perfil conservador",

                    "Sua carteira possui aproximadamente "
                            + percentual.setScale(
                            2,
                            RoundingMode.HALF_UP
                    )
                            + "% em ativos de renda variável.",

                    TipoNotificacao.ALERTA
            );
        }

        if (
                tipo == TipoPerfilInvestidor.MODERADO
                        &&
                        percentual.compareTo(
                                BigDecimal.valueOf(60)
                        ) > 0
        ) {

            notificacaoService.criar(
                    usuario,

                    "Carteira incompatível com perfil moderado",

                    "Sua carteira possui aproximadamente "
                            + percentual.setScale(
                            2,
                            RoundingMode.HALF_UP
                    )
                            + "% em ativos de renda variável.",

                    TipoNotificacao.ALERTA
            );
        }
    }

    private BigDecimal calcularPatrimonioTotal(
            List<Investimento> investimentos,
            Map<String, BrapiCotacaoDataDTO> cotacoes
    ) {

        BigDecimal total =
                BigDecimal.ZERO;

        for (Investimento investimento : investimentos) {

            if (
                    investimento.getQuantidade() == null
                            ||
                            investimento
                                    .getQuantidade()
                                    .compareTo(
                                            BigDecimal.ZERO
                                    ) <= 0
            ) {
                continue;
            }

            BigDecimal valorAtual =
                    calcularValorAtual(
                            investimento,
                            cotacoes
                    );

            if (valorAtual == null) {
                continue;
            }

            total =
                    total.add(
                            valorAtual
                    );
        }

        return total;
    }

    private BigDecimal calcularValorAtual(
            Investimento investimento,
            Map<String, BrapiCotacaoDataDTO> cotacoes
    ) {

        BigDecimal precoAtual;

        if (usaCotacaoBrapiB3(investimento)) {

            if (
                    investimento.getTicker() == null
                            ||
                            investimento
                                    .getTicker()
                                    .isBlank()
            ) {

                throw new TickerNaoEncontradoException(
                        String.valueOf(
                                investimento.getTicker()
                        )
                );
            }

            String ticker =
                    investimento
                            .getTicker()
                            .trim()
                            .toUpperCase();

            BrapiCotacaoDataDTO cotacao =
                    cotacoes.get(
                            ticker
                    );

            if (cotacao == null) {

                throw new TickerNaoEncontradoException(
                        ticker
                );
            }

            precoAtual =
                    cotacao
                            .getRegularMarketPrice();

            if (precoAtual == null) {
                return null;
            }

        } else {

            /*
             * Para RENDA_FIXA, CRIPTOMOEDA e OUTRO,
             * ainda não utilizamos /stocks/quote.
             */
            precoAtual =
                    investimento.getPrecoMedio();

            if (precoAtual == null) {
                return null;
            }
        }

        return investimento
                .getQuantidade()
                .multiply(
                        precoAtual
                );
    }

    private boolean usaCotacaoBrapiB3(
            Investimento investimento
    ) {

        if (investimento.getTipoAtivo() == null) {
            return false;
        }

        return switch (
                investimento.getTipoAtivo()
                ) {

            case ACAO,
                 FII,
                 ETF,
                 BDR -> true;

            default -> false;
        };
    }
}
