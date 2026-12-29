package com.investmind.service;

import com.investmind.dto.CarteiraResumoDTO;
import com.investmind.dto.DistribuicaoAtivoDTO;
import com.investmind.entity.Investimento;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.enums.TipoAtivo;
import com.investmind.exception.BrapiNaoAutorizadoException;
import com.investmind.exception.ServicoMercadoIndisponivelException;
import com.investmind.exception.TickerNaoEncontradoException;
import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class CarteiraService {

    private final UsuarioRepository usuarioRepository;
    private final InvestimentoRepository investimentoRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final ContaFinanceiraRepository contaRepository;
    private final ParcelaCartaoRepository parcelaRepository;
    private final ContaFinanceiraService contaService;
    private final BrapiClient brapiClient;

    public CarteiraService(
            UsuarioRepository usuarioRepository,
            InvestimentoRepository investimentoRepository,
            MovimentacaoRepository movimentacaoRepository,
            ContaFinanceiraRepository contaRepository,
            ParcelaCartaoRepository parcelaRepository,
            ContaFinanceiraService contaService,
            BrapiClient brapiClient
    ) {
        this.usuarioRepository = usuarioRepository;
        this.investimentoRepository = investimentoRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.contaRepository = contaRepository;
        this.parcelaRepository = parcelaRepository;
        this.contaService = contaService;
        this.brapiClient = brapiClient;
    }

    public CarteiraResumoDTO calcularResumo(
            String email
    ) {

        Usuario usuario =
                buscarUsuario(email);

        List<Investimento> investimentos =
                investimentoRepository
                        .findByUsuarioIdAndAtivoTrue(
                                usuario.getId()
                        );

        BigDecimal valorAtualInvestimentos =
                BigDecimal.ZERO;

        BigDecimal valorInvestidoTotal =
                BigDecimal.ZERO;

        /*
         * Buscamos na brapi somente ativos
         * que realmente usam cotação B3.
         */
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
                        .map(
                                investimento ->
                                        investimento
                                                .getTicker()
                                                .trim()
                                                .toUpperCase()
                        )
                        .distinct()
                        .toList();

        /*
         * Uma única busca em lote.
         */
        Map<String, BrapiCotacaoDataDTO> cotacoes =
                buscarCotacoesOpcionais(tickers);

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

            BigDecimal quantidade =
                    investimento.getQuantidade();

            BigDecimal precoMedio =
                    investimento.getPrecoMedio();

            if (precoMedio == null) {
                precoMedio = BigDecimal.ZERO;
            }

            BigDecimal precoAtual;

            /*
             * Ativos da B3 usam cotação real.
             */
            if (usaCotacaoBrapiB3(investimento)) {

                String ticker =
                        investimento
                                .getTicker()
                                .trim()
                                .toUpperCase();

                BrapiCotacaoDataDTO cotacao =
                        cotacoes.get(ticker);

                precoAtual = cotacao == null
                        ? precoMedio
                        : cotacao.getRegularMarketPrice();

                if (precoAtual == null) {
                    precoAtual = precoMedio;
                }

            } else {

                /*
                 * RENDA_FIXA, CRIPTOMOEDA e OUTRO
                 * ainda não usam o endpoint de ações da brapi.
                 *
                 * Enquanto não houver um provider próprio,
                 * usamos o preço médio como valor conhecido.
                 */
                precoAtual = precoMedio;
            }

            BigDecimal valorInvestido =
                    quantidade.multiply(
                            precoMedio
                    );

            BigDecimal valorAtual =
                    quantidade.multiply(
                            precoAtual
                    );

            valorInvestidoTotal =
                    valorInvestidoTotal.add(
                            valorInvestido
                    );

            valorAtualInvestimentos =
                    valorAtualInvestimentos.add(
                            valorAtual
                    );
        }

        BigDecimal saldoContas = calcularSaldoContas(usuario.getId());
        BigDecimal faturasEmAberto = calcularFaturasEmAberto(usuario.getId());
        BigDecimal patrimonioTotal = saldoContas
                .add(valorAtualInvestimentos)
                .subtract(faturasEmAberto);

        /*
         * Lucro que ainda está dentro da carteira.
         */
        BigDecimal lucroNaoRealizado =
                valorAtualInvestimentos.subtract(
                        valorInvestidoTotal
                ).setScale(2, RoundingMode.HALF_UP);

        /*
         * Lucro obtido pelas vendas.
         */
        BigDecimal lucroRealizado =
                calcularLucroRealizado(
                        usuario.getId()
                ).setScale(2, RoundingMode.HALF_UP);

        // O total exibido deve ser a soma dos dois componentes exibidos.
        // O lucro das vendas é arredondado por operação na consulta agregada.
        BigDecimal lucroTotal =
                lucroNaoRealizado.add(
                        lucroRealizado
                );

        BigDecimal rentabilidade =
                BigDecimal.ZERO;

        // O percentual legado permanece numérico para compatibilidade;
        // sem custo aberto, zero não deve ser apresentado como retorno.
        boolean rentabilidadeCalculavel = valorInvestidoTotal.signum() > 0;

        if (rentabilidadeCalculavel) {

            rentabilidade =
                    lucroTotal
                            .divide(
                                    valorInvestidoTotal,
                                    6,
                                    RoundingMode.HALF_UP
                            )
                            .multiply(
                                    BigDecimal.valueOf(100)
                            );
        }

        int quantidadeAtivos =
                (int) investimentos
                        .stream()
                        .filter(
                                investimento ->
                                        investimento.getQuantidade() != null
                                                &&
                                                investimento
                                                        .getQuantidade()
                                                        .compareTo(
                                                                BigDecimal.ZERO
                                                        ) > 0
                        )
                        .count();

        return new CarteiraResumoDTO(
                patrimonioTotal.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),

                saldoContas.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),

                valorAtualInvestimentos.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),

                faturasEmAberto.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),

                valorInvestidoTotal.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),

                lucroTotal.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),

                rentabilidade.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),

                quantidadeAtivos,

                lucroRealizado.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),

                lucroNaoRealizado.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),
                rentabilidadeCalculavel
        );
    }

    public List<DistribuicaoAtivoDTO> calcularDistribuicao(
            String email
    ) {

        Usuario usuario =
                buscarUsuario(email);

        List<Investimento> investimentos =
                investimentoRepository
                        .findByUsuarioIdAndAtivoTrue(
                                usuario.getId()
                        );

        Map<TipoAtivo, BigDecimal> valoresPorTipo =
                new HashMap<>();

        BigDecimal patrimonioTotal =
                BigDecimal.ZERO;

        /*
         * Também usamos busca em lote aqui.
         */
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
                        .map(
                                investimento ->
                                        investimento
                                                .getTicker()
                                                .trim()
                                                .toUpperCase()
                        )
                        .distinct()
                        .toList();

        Map<String, BrapiCotacaoDataDTO> cotacoes =
                buscarCotacoesOpcionais(tickers);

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

            BigDecimal precoMedio =
                    investimento.getPrecoMedio();

            if (precoMedio == null) {
                precoMedio = BigDecimal.ZERO;
            }

            BigDecimal precoAtual;

            if (usaCotacaoBrapiB3(investimento)) {

                String ticker =
                        investimento
                                .getTicker()
                                .trim()
                                .toUpperCase();

                BrapiCotacaoDataDTO cotacao =
                        cotacoes.get(ticker);

                precoAtual = cotacao == null
                        ? precoMedio
                        : cotacao.getRegularMarketPrice();

                if (precoAtual == null) {
                    precoAtual = precoMedio;
                }

            } else {

                /*
                 * Valor conhecido para ativos que ainda
                 * não possuem cotação automática.
                 */
                precoAtual = precoMedio;
            }

            BigDecimal valorAtual =
                    investimento
                            .getQuantidade()
                            .multiply(
                                    precoAtual
                            );

            patrimonioTotal =
                    patrimonioTotal.add(
                            valorAtual
                    );

            valoresPorTipo.merge(
                    investimento.getTipoAtivo(),
                    valorAtual,
                    BigDecimal::add
            );
        }

        BigDecimal totalFinal =
                patrimonioTotal;

        return valoresPorTipo
                .entrySet()
                .stream()
                .map(
                        entry -> {

                            BigDecimal percentual =
                                    BigDecimal.ZERO;

                            if (
                                    totalFinal.compareTo(
                                            BigDecimal.ZERO
                                    ) > 0
                            ) {

                                percentual =
                                        entry
                                                .getValue()
                                                .divide(
                                                        totalFinal,
                                                        6,
                                                        RoundingMode.HALF_UP
                                                )
                                                .multiply(
                                                        BigDecimal.valueOf(100)
                                                );
                            }

                            return new DistribuicaoAtivoDTO(
                                    entry.getKey(),

                                    entry
                                            .getValue()
                                            .setScale(
                                                    2,
                                                    RoundingMode.HALF_UP
                                            ),

                                    percentual
                                            .setScale(
                                                    2,
                                                    RoundingMode.HALF_UP
                                            )
                            );
                        }
                )
                .toList();
    }

    private BigDecimal calcularLucroRealizado(
            Long usuarioId
    ) {
        BigDecimal valor = movimentacaoRepository
                .somarLucroRealizadoPorUsuario(usuarioId);
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private BigDecimal calcularSaldoContas(Long usuarioId) {
        return contaService.calcularSaldoTotalAtual(
                contaRepository
                .findByUsuarioIdAndAtivaTrueAndIncluirPatrimonioTrueOrderByNomeAsc(
                        usuarioId
                )
        );
    }

    private BigDecimal calcularFaturasEmAberto(Long usuarioId) {
        BigDecimal valor = parcelaRepository.somarDividaPatrimonialDoUsuario(
                usuarioId,
                StatusParcelaCartao.PENDENTE,
                List.of(
                        StatusFaturaCartao.ABERTA,
                        StatusFaturaCartao.FECHADA
                )
        );
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private Map<String, BrapiCotacaoDataDTO> buscarCotacoesOpcionais(
            List<String> tickers
    ) {
        try {
            return brapiClient.buscarCotacoes(tickers);
        } catch (
                BrapiNaoAutorizadoException |
                ServicoMercadoIndisponivelException |
                TickerNaoEncontradoException exception
        ) {
            return Map.of();
        }
    }

    /*
     * O endpoint /stocks/quote da brapi
     * será utilizado somente para esses ativos.
     */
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

    private Usuario buscarUsuario(
            String email
    ) {

        return usuarioRepository
                .findByEmail(email)
                .orElseThrow(
                        () -> new RuntimeException(
                                "Usuário autenticado não encontrado"
                        )
                );
    }
}
