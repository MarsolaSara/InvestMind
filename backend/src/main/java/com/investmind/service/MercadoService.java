package com.investmind.service;

import com.investmind.dto.MercadoAtivoDetalheDTO;
import com.investmind.dto.MercadoAtivoResumoDTO;
import com.investmind.dto.MercadoBuscaResponseDTO;
import com.investmind.dto.MercadoHistoricoPontoDTO;
import com.investmind.dto.MercadoHistoricoResponseDTO;
import com.investmind.entity.Investimento;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoAtivo;
import com.investmind.exception.BrapiNaoAutorizadoException;
import com.investmind.exception.ServicoMercadoIndisponivelException;
import com.investmind.exception.TickerNaoEncontradoException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.integration.dto.BrapiHistoricoItemDTO;
import com.investmind.integration.dto.BrapiHistoricoPontoDTO;
import com.investmind.integration.dto.BrapiHistoricoResponseDTO;
import com.investmind.integration.dto.BrapiTickerItemDTO;
import com.investmind.integration.dto.BrapiTickerQuoteDTO;
import com.investmind.integration.dto.BrapiTickerResponseDTO;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

@Service
public class MercadoService {

    private static final Set<TipoAtivo> TIPOS_SUPORTADOS = Set.of(
            TipoAtivo.ACAO,
            TipoAtivo.FII,
            TipoAtivo.ETF,
            TipoAtivo.BDR
    );

    private final BrapiClient brapiClient;
    private final UsuarioRepository usuarioRepository;
    private final InvestimentoRepository investimentoRepository;

    public MercadoService(
            BrapiClient brapiClient,
            UsuarioRepository usuarioRepository,
            InvestimentoRepository investimentoRepository
    ) {
        this.brapiClient = brapiClient;
        this.usuarioRepository = usuarioRepository;
        this.investimentoRepository = investimentoRepository;
    }

    public MercadoBuscaResponseDTO buscarAtivos(
            String busca,
            TipoAtivo tipo,
            int limite
    ) {
        if (tipo != null && !TIPOS_SUPORTADOS.contains(tipo)) {
            throw new IllegalArgumentException(
                    "O tipo informado não possui cobertura no mercado B3"
            );
        }
        if (limite < 1 || limite > 20) {
            throw new IllegalArgumentException(
                    "O limite deve estar entre 1 e 20"
            );
        }

        FiltroBrapi filtro = criarFiltro(tipo);
        int limiteConsulta = tipo == null
                ? Math.min(limite * 2, 20)
                : limite;
        BrapiTickerResponseDTO response = brapiClient.buscarAtivos(
                busca,
                filtro.tipo(),
                filtro.subtipo(),
                limiteConsulta
        );

        List<MercadoAtivoResumoDTO> resultados = response.getResults()
                .stream()
                .filter(item -> item != null && item.isActive())
                .map(this::converterResumo)
                .flatMap(Optional::stream)
                .filter(item -> tipo == null || item.tipoAtivo() == tipo)
                .limit(limite)
                .toList();

        return new MercadoBuscaResponseDTO(
                resultados,
                response.getRequestedAt()
        );
    }

    @Transactional(readOnly = true)
    public MercadoAtivoDetalheDTO buscarDetalhe(
            String email,
            String ticker
    ) {
        Usuario usuario = buscarUsuario(email);
        String tickerNormalizado = normalizarTicker(ticker);
        Optional<Investimento> posicao = investimentoRepository
                .findByUsuarioIdAndTickerAndAtivoTrue(
                        usuario.getId(),
                        tickerNormalizado
                );

        CadastroMercado cadastro = buscarCadastroExato(
                tickerNormalizado
        );
        BrapiTickerItemDTO cadastroMercado = cadastro.item();
        TipoAtivo tipo = posicao
                .map(Investimento::getTipoAtivo)
                .orElseGet(() -> mapearTipo(cadastroMercado).orElseThrow(
                        () -> new TickerNaoEncontradoException(tickerNormalizado)
                ));

        if (!TIPOS_SUPORTADOS.contains(tipo)) {
            throw new TickerNaoEncontradoException(tickerNormalizado);
        }

        Investimento investimento = posicao.orElse(null);

        try {
            BrapiCotacaoDataDTO cotacao = brapiClient.buscarCotacao(
                    tickerNormalizado
            );
            return converterDetalheCompleto(
                    tickerNormalizado,
                    tipo,
                    cadastroMercado,
                    cotacao,
                    investimento
            );
        } catch (
                BrapiNaoAutorizadoException |
                ServicoMercadoIndisponivelException |
                TickerNaoEncontradoException exception
        ) {
            return converterDetalheParcial(
                    tickerNormalizado,
                    tipo,
                    cadastro,
                    investimento
            );
        }
    }

    public MercadoHistoricoResponseDTO buscarHistorico(
            String ticker,
            String periodo
    ) {
        String tickerNormalizado = normalizarTicker(ticker);
        String range = mapearPeriodo(periodo);
        BrapiHistoricoResponseDTO response = brapiClient.buscarHistorico(
                tickerNormalizado,
                range,
                "1d"
        );
        BrapiHistoricoItemDTO item = response.getResults().getFirst();
        List<BrapiHistoricoPontoDTO> pontosOriginais =
                item.getData().getHistoricalDataPrice() == null
                        ? List.of()
                        : item.getData().getHistoricalDataPrice();

        if (!tickerNormalizado.equalsIgnoreCase(item.getSymbol())
                || !"1d".equals(item.getData().getUsedInterval())
                || !range.equals(item.getData().getUsedRange())) {
            throw new ServicoMercadoIndisponivelException(
                    "Histórico não corresponde ao ativo ou período solicitado");
        }

        var pontosPorDia = new TreeMap<java.time.LocalDate, MercadoHistoricoPontoDTO>();
        for (BrapiHistoricoPontoDTO ponto : pontosOriginais) {
            if (ponto == null || ponto.getDate() <= 0
                    || ((ponto.getClose() == null || ponto.getClose().signum() <= 0)
                        && (ponto.getAdjustedClose() == null || ponto.getAdjustedClose().signum() <= 0))) {
                continue;
            }
            MercadoHistoricoPontoDTO convertido = converterPonto(ponto);
            pontosPorDia.put(convertido.data(), convertido);
        }
        if (pontosPorDia.isEmpty()) {
            throw new ServicoMercadoIndisponivelException(
                    "Série de mercado sem preços válidos para este período");
        }
        List<MercadoHistoricoPontoDTO> pontos = List.copyOf(pontosPorDia.values());

        return new MercadoHistoricoResponseDTO(
                item.getSymbol() == null ? tickerNormalizado : item.getSymbol(),
                periodo.toUpperCase(Locale.ROOT),
                item.getData().getUsedInterval(),
                response.getRequestedAt(),
                pontos
        );
    }

    private CadastroMercado buscarCadastroExato(String ticker) {
        BrapiTickerResponseDTO response = brapiClient.buscarAtivos(
                ticker,
                null,
                null,
                10
        );
        BrapiTickerItemDTO item = response.getResults()
                .stream()
                .filter(candidate -> candidate != null
                        && candidate.getSymbol() != null)
                .filter(candidate -> ticker.equalsIgnoreCase(
                        candidate.getSymbol()
                ))
                .findFirst()
                .orElseThrow(() -> new TickerNaoEncontradoException(ticker));
        return new CadastroMercado(item, response.getRequestedAt());
    }

    private MercadoAtivoDetalheDTO converterDetalheCompleto(
            String ticker,
            TipoAtivo tipo,
            BrapiTickerItemDTO cadastro,
            BrapiCotacaoDataDTO cotacao,
            Investimento investimento
    ) {
        return new MercadoAtivoDetalheDTO(
                ticker,
                primeiroTexto(cotacao.getShortName(), cadastro.getName()),
                primeiroTexto(cotacao.getLongName(), cadastro.getLongName()),
                tipo,
                primeiroTexto(cotacao.getCurrency(), cadastro.getCurrency()),
                cotacao.getRegularMarketPrice(),
                cotacao.getRegularMarketChange(),
                cotacao.getRegularMarketChangePercent(),
                cotacao.getRegularMarketOpen(),
                cotacao.getRegularMarketPreviousClose(),
                cotacao.getRegularMarketDayHigh(),
                cotacao.getRegularMarketDayLow(),
                cotacao.getFiftyTwoWeekHigh(),
                cotacao.getFiftyTwoWeekLow(),
                cotacao.getMarketCap(),
                cotacao.getRegularMarketVolume(),
                cotacao.getRegularMarketTime(),
                true,
                investimento == null ? null : investimento.getId(),
                quantidade(investimento)
        );
    }

    private MercadoAtivoDetalheDTO converterDetalheParcial(
            String ticker,
            TipoAtivo tipo,
            CadastroMercado cadastro,
            Investimento investimento
    ) {
        BrapiTickerItemDTO item = cadastro.item();
        BrapiTickerQuoteDTO quote = item.getQuote();
        return new MercadoAtivoDetalheDTO(
                ticker,
                primeiroTexto(item.getName(), item.getLongName()),
                item.getLongName(),
                tipo,
                item.getCurrency(),
                quote == null ? null : quote.getLastPrice(),
                null,
                quote == null ? null : quote.getChangePercent(),
                null,
                null,
                null,
                null,
                null,
                null,
                quote == null ? null : quote.getMarketCap(),
                quote == null ? null : quote.getVolume(),
                cadastro.atualizadoEm(),
                false,
                investimento == null ? null : investimento.getId(),
                quantidade(investimento)
        );
    }

    private Optional<MercadoAtivoResumoDTO> converterResumo(
            BrapiTickerItemDTO item
    ) {
        Optional<TipoAtivo> tipo = mapearTipo(item);
        if (tipo.isEmpty() || item.getSymbol() == null) {
            return Optional.empty();
        }

        BrapiTickerQuoteDTO quote = item.getQuote();
        return Optional.of(new MercadoAtivoResumoDTO(
                item.getSymbol().trim().toUpperCase(Locale.ROOT),
                primeiroTexto(item.getName(), item.getLongName()),
                tipo.get(),
                quote == null ? null : quote.getLastPrice(),
                quote == null ? null : quote.getChangePercent(),
                item.getCurrency(),
                item.getSector(),
                quote == null ? null : quote.getVolume()
        ));
    }

    private Optional<TipoAtivo> mapearTipo(BrapiTickerItemDTO item) {
        String assetType = normalizarTexto(item.getAssetType());
        String subType = normalizarTexto(item.getSubType());

        if ("bdr".equals(assetType) || "bdr".equals(subType)) {
            return Optional.of(TipoAtivo.BDR);
        }
        return switch (subType) {
            case "fii" -> Optional.of(TipoAtivo.FII);
            case "etf" -> Optional.of(TipoAtivo.ETF);
            case "stock", "unit" -> Optional.of(TipoAtivo.ACAO);
            default -> "stock".equals(assetType)
                    ? Optional.of(TipoAtivo.ACAO)
                    : Optional.empty();
        };
    }

    private FiltroBrapi criarFiltro(TipoAtivo tipo) {
        if (tipo == null) {
            return new FiltroBrapi(null, null);
        }
        return switch (tipo) {
            case ACAO -> new FiltroBrapi("stock", null);
            case FII -> new FiltroBrapi(null, "fii");
            case ETF -> new FiltroBrapi(null, "etf");
            case BDR -> new FiltroBrapi("bdr", null);
            default -> throw new IllegalArgumentException(
                    "Tipo de ativo sem cobertura de mercado"
            );
        };
    }

    private MercadoHistoricoPontoDTO converterPonto(
            BrapiHistoricoPontoDTO ponto
    ) {
        return new MercadoHistoricoPontoDTO(
                Instant.ofEpochSecond(ponto.getDate())
                        .atZone(ZoneOffset.UTC)
                        .toLocalDate(),
                ponto.getOpen(),
                ponto.getHigh(),
                ponto.getLow(),
                ponto.getClose(),
                ponto.getAdjustedClose(),
                ponto.getVolume()
        );
    }

    private String mapearPeriodo(String periodo) {
        if (periodo == null) {
            return "3mo";
        }
        return switch (periodo.trim().toUpperCase(Locale.ROOT)) {
            case "1M" -> "1mo";
            case "3M" -> "3mo";
            case "6M" -> "6mo";
            case "1A" -> "1y";
            default -> throw new IllegalArgumentException(
                    "Período histórico inválido"
            );
        };
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    private String normalizarTicker(String ticker) {
        if (ticker == null || ticker.isBlank()) {
            throw new TickerNaoEncontradoException(String.valueOf(ticker));
        }
        String normalizado = ticker.trim().toUpperCase(Locale.ROOT);
        if (!normalizado.matches("[A-Z0-9]{4,12}")) {
            throw new TickerNaoEncontradoException(normalizado);
        }
        return normalizado;
    }

    private String normalizarTexto(String texto) {
        return texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
    }

    private String primeiroTexto(String principal, String alternativo) {
        if (principal != null && !principal.isBlank()) {
            return principal.trim();
        }
        return alternativo == null ? null : alternativo.trim();
    }

    private BigDecimal valorOuZero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private BigDecimal quantidade(Investimento investimento) {
        return investimento == null
                ? BigDecimal.ZERO
                : valorOuZero(investimento.getQuantidade());
    }

    private record FiltroBrapi(String tipo, String subtipo) {
    }

    private record CadastroMercado(
            BrapiTickerItemDTO item,
            String atualizadoEm
    ) {
    }
}
