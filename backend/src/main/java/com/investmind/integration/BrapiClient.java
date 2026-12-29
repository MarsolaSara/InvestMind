package com.investmind.integration;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.investmind.exception.BrapiNaoAutorizadoException;
import com.investmind.exception.ServicoMercadoIndisponivelException;
import com.investmind.exception.TickerNaoEncontradoException;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.integration.dto.BrapiCotacaoItemDTO;
import com.investmind.integration.dto.BrapiCotacaoResponseDTO;
import com.investmind.integration.dto.BrapiHistoricoItemDTO;
import com.investmind.integration.dto.BrapiHistoricoLegadoItemDTO;
import com.investmind.integration.dto.BrapiHistoricoLegadoResponseDTO;
import com.investmind.integration.dto.BrapiHistoricoResponseDTO;
import com.investmind.integration.dto.BrapiHistoricoSerieDTO;
import com.investmind.integration.dto.BrapiTickerResponseDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Component
public class BrapiClient {

    private final RestClient restClient;
    private final String token;
    private final Cache<String, BrapiCotacaoDataDTO> cache;
    private final Cache<String, BrapiTickerResponseDTO> cacheBuscas;
    private final Cache<String, BrapiHistoricoResponseDTO> cacheHistoricos;
    // O plano gratuito aceita uma chamada simultânea e um ticker por requisição.
    private final Semaphore chamadasExternas = new Semaphore(1, true);

    private final Map<String, BrapiCotacaoDataDTO>
            ultimaCotacaoConhecida =
            new ConcurrentHashMap<>();

    @Autowired
    public BrapiClient(
            @Value("${brapi.base-url}") String baseUrl,
            @Value("${brapi.token:}") String token,
            @Value("${brapi.cache.maximum-size:500}") long tamanhoMaximoCache,
            @Value("${brapi.cache.ttl:60s}") Duration tempoDeVidaCache
    ) {
        this(
                criarRestClient(baseUrl),
                token,
                tamanhoMaximoCache,
                tempoDeVidaCache
        );
    }

    BrapiClient(RestClient restClient, String token) {
        this(restClient, token, 500, Duration.ofSeconds(60));
    }

    BrapiClient(
            RestClient restClient,
            String token,
            long tamanhoMaximoCache,
            Duration tempoDeVidaCache
    ) {
        if (tamanhoMaximoCache <= 0) {
            throw new IllegalArgumentException(
                    "BRAPI_CACHE_MAXIMUM_SIZE deve ser positivo"
            );
        }
        if (tempoDeVidaCache == null
                || tempoDeVidaCache.isZero()
                || tempoDeVidaCache.isNegative()) {
            throw new IllegalArgumentException(
                    "BRAPI_CACHE_TTL deve ser positivo"
            );
        }

        this.restClient = restClient;
        this.token = token;
        this.cache = Caffeine.newBuilder()
                .maximumSize(tamanhoMaximoCache)
                .expireAfterWrite(tempoDeVidaCache)
                .build();
        this.cacheBuscas = Caffeine.newBuilder()
                .maximumSize(Math.min(tamanhoMaximoCache, 200))
                .expireAfterWrite(tempoDeVidaCache.multipliedBy(5))
                .build();
        this.cacheHistoricos = Caffeine.newBuilder()
                .maximumSize(Math.min(tamanhoMaximoCache, 200))
                .expireAfterWrite(tempoDeVidaCache.multipliedBy(15))
                .build();
    }

    private static RestClient criarRestClient(String baseUrl) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public BrapiCotacaoDataDTO buscarCotacao(
            String ticker
    ) {

        String tickerNormalizado =
                normalizarTicker(ticker);

        try {
            // Cache.get serializa o carregamento por chave. Chamadas
            // concorrentes para o mesmo ticker compartilham uma única busca.
            return cache.get(
                    tickerNormalizado,
                    this::buscarCotacaoERegistrar
            );

        } catch (
                TickerNaoEncontradoException |
                BrapiNaoAutorizadoException exception
        ) {

            throw exception;

        } catch (Exception exception) {

            return buscarFallback(
                    tickerNormalizado,
                    exception
            );
        }
    }

    private BrapiCotacaoDataDTO buscarCotacaoERegistrar(String ticker) {
        BrapiCotacaoDataDTO cotacao = buscarCotacaoNaApi(ticker);
        ultimaCotacaoConhecida.put(ticker, cotacao);
        return cotacao;
    }

    public Map<String, BrapiCotacaoDataDTO>
    buscarCotacoes(
            Collection<String> tickers
    ) {

        if (
                tickers == null ||
                        tickers.isEmpty()
        ) {
            return Collections.emptyMap();
        }

        Set<String> normalizados =
                tickers
                        .stream()
                        .filter(
                                Objects::nonNull
                        )
                        .map(
                                this::normalizarTicker
                        )
                        .collect(
                                Collectors.toCollection(
                                        LinkedHashSet::new
                                )
                        );

        Map<String, BrapiCotacaoDataDTO> resultado =
                new HashMap<>();

        List<String> precisamBuscar =
                new ArrayList<>();

        for (String ticker : normalizados) {

            BrapiCotacaoDataDTO cacheado =
                    cache.getIfPresent(
                            ticker
                    );

            if (cacheado != null) {

                resultado.put(
                        ticker,
                        cacheado
                );

            } else {

                precisamBuscar.add(
                        ticker
                );
            }
        }

        if (precisamBuscar.isEmpty()) {
            return resultado;
        }

        buscarCotacoesRestantes(
                precisamBuscar,
                resultado
        );

        return resultado;
    }

    private BrapiCotacaoDataDTO buscarCotacaoNaApi(
            String ticker
    ) {

        BrapiCotacaoResponseDTO response =
                executarRequisicao(
                        ticker
                );

        if (
                response == null ||
                        response.getResults() == null ||
                        response.getResults().isEmpty()
        ) {

            throw new TickerNaoEncontradoException(
                    ticker
            );
        }

        BrapiCotacaoItemDTO item =
                response
                        .getResults()
                        .get(0);

        if (
                item == null ||
                        item.getData() == null
        ) {

            throw new TickerNaoEncontradoException(
                    ticker
            );
        }

        return item.getData();
    }

    private void buscarCotacoesRestantes(
            List<String> tickers,
            Map<String, BrapiCotacaoDataDTO> resultado
    ) {
        for (String ticker : tickers) {
            resultado.put(ticker, buscarCotacao(ticker));
        }
    }

    private BrapiCotacaoResponseDTO executarRequisicao(
            String simbolos
    ) {

        try {

            return consultarComLimite(() -> restClient
                    .get()
                    .uri(
                            uriBuilder ->
                                    uriBuilder
                                            .path(
                                                    "/api/v2/stocks/quote"
                                            )
                                            .queryParam(
                                                    "symbols",
                                                    simbolos
                                            )
                                            .build()
                    )
                    .headers(
                            headers -> {

                                if (
                                        token != null &&
                                                !token.isBlank()
                                ) {

                                    headers.setBearerAuth(
                                            token
                                    );
                                }
                            }
                    )
                    .retrieve()

                    .onStatus(
                            status ->
                                    status.value() == 401
                                            ||
                                            status.value() == 403,

                            (request, response) -> {

                                throw new BrapiNaoAutorizadoException();
                            }
                    )

                    .onStatus(
                            status ->
                                    status.value() == 404,

                            (request, response) -> {

                                throw new TickerNaoEncontradoException(
                                        simbolos
                                );
                            }
                    )

                    .onStatus(
                            status ->
                                    status.value() == 429,

                            (request, response) -> {

                                throw new ServicoMercadoIndisponivelException(
                                        "Limite temporário de consultas de mercado atingido"
                                );
                            }
                    )

                    .onStatus(
                            HttpStatusCode::is5xxServerError,

                            (request, response) -> {

                                throw new ServicoMercadoIndisponivelException(
                                        "Serviço de cotações temporariamente indisponível"
                                );
                            }
                    )

                    .body(
                            BrapiCotacaoResponseDTO.class
                    ));

        } catch (
                BrapiNaoAutorizadoException |
                TickerNaoEncontradoException |
                ServicoMercadoIndisponivelException exception
        ) {

            throw exception;

        } catch (
                RestClientException exception
        ) {

            throw new ServicoMercadoIndisponivelException(
                    "Não foi possível consultar o mercado"
            );
        }
    }

    private BrapiCotacaoDataDTO buscarFallback(
            String ticker,
            Exception erroOriginal
    ) {

        BrapiCotacaoDataDTO ultima =
                ultimaCotacaoConhecida
                        .get(ticker);

        if (ultima != null) {
            return ultima;
        }

        if (
                erroOriginal
                        instanceof
                        ServicoMercadoIndisponivelException
        ) {

            throw (
                    ServicoMercadoIndisponivelException
                    ) erroOriginal;
        }

        throw new ServicoMercadoIndisponivelException(
                "Não foi possível obter cotação para "
                        + ticker
        );
    }

    public BrapiTickerResponseDTO buscarAtivos(
            String termo,
            String tipo,
            String subtipo,
            int limite
    ) {
        if (limite < 1 || limite > 20) {
            throw new IllegalArgumentException(
                    "O limite da busca deve estar entre 1 e 20"
            );
        }

        String termoNormalizado = termo == null ? "" : termo.trim();
        if (termoNormalizado.length() > 60
                || termoNormalizado.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Termo de busca inválido");
        }

        String chave = String.join(
                "|",
                termoNormalizado.toUpperCase(),
                tipo == null ? "" : tipo,
                subtipo == null ? "" : subtipo,
                String.valueOf(limite)
        );

        return cacheBuscas.get(
                chave,
                ignored -> buscarAtivosNaApi(
                        termoNormalizado,
                        tipo,
                        subtipo,
                        limite
                )
        );
    }

    private BrapiTickerResponseDTO buscarAtivosNaApi(
            String termo,
            String tipo,
            String subtipo,
            int limite
    ) {
        try {
            BrapiTickerResponseDTO response = consultarComLimite(() -> restClient
                    .get()
                    .uri(uriBuilder -> {
                        var builder = uriBuilder
                                .path("/api/v2/tickers")
                                .queryParam("sortBy", "volume")
                                .queryParam("sortOrder", "desc")
                                .queryParam("page", 1)
                                .queryParam("limit", limite);

                        if (!termo.isBlank()) {
                            builder.queryParam("search", termo);
                        }
                        if (tipo != null && !tipo.isBlank()) {
                            builder.queryParam("type", tipo);
                        }
                        if (subtipo != null && !subtipo.isBlank()) {
                            builder.queryParam("subType", subtipo);
                        }
                        return builder.build();
                    })
                    .retrieve()
                    .onStatus(
                            status -> status.value() == 429,
                            (request, upstreamResponse) -> {
                                throw new ServicoMercadoIndisponivelException(
                                        "Limite temporário de buscas de mercado atingido"
                                );
                            }
                    )
                    .onStatus(
                            HttpStatusCode::isError,
                            (request, upstreamResponse) -> {
                                throw new ServicoMercadoIndisponivelException(
                                        "Busca de ativos temporariamente indisponível"
                                );
                            }
                    )
                    .body(BrapiTickerResponseDTO.class));

            if (response == null || response.getResults() == null) {
                throw new ServicoMercadoIndisponivelException(
                        "Busca de ativos retornou uma resposta inválida"
                );
            }
            return response;
        } catch (ServicoMercadoIndisponivelException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new ServicoMercadoIndisponivelException(
                    "Não foi possível buscar ativos no mercado"
            );
        }
    }

    public BrapiHistoricoResponseDTO buscarHistorico(
            String ticker,
            String periodo,
            String intervalo
    ) {
        String tickerNormalizado = normalizarTicker(ticker);
        if (!Set.of("1mo", "3mo", "6mo", "1y").contains(periodo)
                || !"1d".equals(intervalo)) {
            throw new IllegalArgumentException("Período histórico inválido");
        }

        String chave = tickerNormalizado + "|" + periodo + "|" + intervalo;
        return cacheHistoricos.get(
                chave,
                ignored -> buscarHistoricoComFallback(
                        tickerNormalizado,
                        periodo,
                        intervalo
                )
        );
    }

    private BrapiHistoricoResponseDTO buscarHistoricoComFallback(
            String ticker,
            String periodo,
            String intervalo
    ) {
        try {
            return buscarHistoricoNaApi(ticker, periodo, intervalo);
        } catch (ServicoMercadoIndisponivelException exception) {
            if (!exception.permiteAlternativa()) {
                throw exception;
            }
            return buscarHistoricoLegadoNaApi(ticker, periodo, intervalo);
        }
    }

    private BrapiHistoricoResponseDTO buscarHistoricoNaApi(
            String ticker,
            String periodo,
            String intervalo
    ) {
        try {
            BrapiHistoricoResponseDTO response = consultarComLimite(() -> restClient
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/v2/stocks/historical")
                            .queryParam("symbols", ticker)
                            .queryParam("range", periodo)
                            .queryParam("interval", intervalo)
                            .queryParam("sortOrder", "asc")
                            .build())
                    .headers(headers -> {
                        if (token != null && !token.isBlank()) {
                            headers.setBearerAuth(token);
                        }
                    })
                    .retrieve()
                    .onStatus(
                            status -> status.value() == 401
                                    || status.value() == 403,
                            (request, upstreamResponse) -> {
                                if (upstreamResponse.getStatusCode().value() == 401) {
                                    throw new BrapiNaoAutorizadoException();
                                }
                                throw new ServicoMercadoIndisponivelException(
                                        "Histórico restrito pelo plano da brapi");
                            }
                    )
                    .onStatus(
                            status -> status.value() == 404,
                            (request, upstreamResponse) -> {
                                throw new TickerNaoEncontradoException(ticker);
                            }
                    )
                    .onStatus(
                            status -> status.value() == 429,
                            (request, upstreamResponse) -> {
                                throw new ServicoMercadoIndisponivelException(
                                        "Limite de consultas da brapi atingido; aguarde antes de tentar novamente"
                                );
                            }
                    )
                    .onStatus(
                            status -> status.value() == 400,
                            (request, upstreamResponse) -> {
                                throw new ServicoMercadoIndisponivelException(
                                        "Período ou recurso indisponível no plano da brapi");
                            }
                    )
                    .onStatus(
                            HttpStatusCode::isError,
                            (request, upstreamResponse) -> {
                                throw new ServicoMercadoIndisponivelException(
                                        "Histórico de mercado temporariamente indisponível",
                                        upstreamResponse.getStatusCode().is5xxServerError()
                                );
                            }
                    )
                    .body(BrapiHistoricoResponseDTO.class));
            return validarHistorico(response, ticker, periodo, intervalo);
        } catch (
                BrapiNaoAutorizadoException |
                TickerNaoEncontradoException |
                ServicoMercadoIndisponivelException exception
        ) {
            throw exception;
        } catch (RestClientException exception) {
            throw new ServicoMercadoIndisponivelException(
                    "Não foi possível consultar o histórico de mercado"
            );
        }
    }

    private BrapiHistoricoResponseDTO buscarHistoricoLegadoNaApi(
            String ticker,
            String periodo,
            String intervalo
    ) {
        try {
            BrapiHistoricoLegadoResponseDTO response = consultarComLimite(() -> restClient
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/quote/{ticker}")
                            .queryParam("range", periodo)
                            .queryParam("interval", intervalo)
                            .build(ticker))
                    .headers(headers -> {
                        if (token != null && !token.isBlank()) {
                            headers.setBearerAuth(token);
                        }
                    })
                    .retrieve()
                    .onStatus(
                            status -> status.value() == 401
                                    || status.value() == 403,
                            (request, upstreamResponse) -> {
                                if (upstreamResponse.getStatusCode().value() == 401) {
                                    throw new BrapiNaoAutorizadoException();
                                }
                                throw new ServicoMercadoIndisponivelException(
                                        "Histórico restrito pelo plano da brapi");
                            }
                    )
                    .onStatus(
                            status -> status.value() == 404,
                            (request, upstreamResponse) -> {
                                throw new TickerNaoEncontradoException(ticker);
                            }
                    )
                    .onStatus(
                            status -> status.value() == 429,
                            (request, upstreamResponse) -> {
                                throw new ServicoMercadoIndisponivelException(
                                        "Limite de consultas da brapi atingido; aguarde antes de tentar novamente");
                            }
                    )
                    .onStatus(
                            HttpStatusCode::isError,
                            (request, upstreamResponse) -> {
                                throw new ServicoMercadoIndisponivelException(
                                        "Histórico legado temporariamente indisponível"
                                );
                            }
                    )
                    .body(BrapiHistoricoLegadoResponseDTO.class));

            if (response == null
                    || response.getResults() == null
                    || response.getResults().isEmpty()) {
                throw new ServicoMercadoIndisponivelException(
                        "Série de mercado não entregue para este ativo");
            }

            BrapiHistoricoLegadoItemDTO item = response
                    .getResults()
                    .getFirst();
            if (item == null || item.getHistoricalDataPrice() == null) {
                throw new ServicoMercadoIndisponivelException(
                        "Série de mercado não entregue para este ativo");
            }

            BrapiHistoricoSerieDTO serie = new BrapiHistoricoSerieDTO();
            serie.setUsedInterval(intervalo);
            serie.setUsedRange(periodo);
            serie.setHistoricalDataPrice(item.getHistoricalDataPrice());

            BrapiHistoricoItemDTO itemConvertido =
                    new BrapiHistoricoItemDTO();
            itemConvertido.setRequestedSymbol(ticker);
            itemConvertido.setSymbol(
                    item.getSymbol() == null ? ticker : item.getSymbol()
            );
            itemConvertido.setChanged(!ticker.equalsIgnoreCase(
                    itemConvertido.getSymbol()
            ));
            itemConvertido.setData(serie);

            BrapiHistoricoResponseDTO convertido =
                    new BrapiHistoricoResponseDTO();
            convertido.setResults(List.of(itemConvertido));
            convertido.setRequestedAt(response.getRequestedAt());
            return validarHistorico(convertido, ticker, periodo, intervalo);
        } catch (
                BrapiNaoAutorizadoException |
                TickerNaoEncontradoException |
                ServicoMercadoIndisponivelException exception
        ) {
            throw exception;
        } catch (RestClientException exception) {
            throw new ServicoMercadoIndisponivelException(
                    "Não foi possível consultar o histórico legado"
            );
        }
    }

    private BrapiHistoricoResponseDTO validarHistorico(
            BrapiHistoricoResponseDTO response, String ticker, String periodo,
            String intervalo
    ) {
        if (response == null || response.getResults() == null
                || response.getResults().isEmpty()
                || response.getResults().getFirst() == null
                || response.getResults().getFirst().getData() == null) {
            throw new ServicoMercadoIndisponivelException("Série de mercado não entregue para este ativo");
        }
        BrapiHistoricoItemDTO item = response.getResults().getFirst();
        BrapiHistoricoSerieDTO serie = item.getData();
        if (!ticker.equalsIgnoreCase(item.getSymbol())
                || !periodo.equals(serie.getUsedRange())
                || !intervalo.equals(serie.getUsedInterval())) {
            throw new ServicoMercadoIndisponivelException("Série de mercado não corresponde ao ativo e período pedidos");
        }
        if (serie.getHistoricalDataPrice() == null
                || serie.getHistoricalDataPrice().stream().noneMatch(point -> point != null
                        && point.getDate() > 0
                        && ((point.getClose() != null && point.getClose().signum() > 0)
                            || (point.getAdjustedClose() != null && point.getAdjustedClose().signum() > 0)))) {
            throw new ServicoMercadoIndisponivelException("Série de mercado sem preços válidos para este período");
        }
        return response;
    }

    private <T> T consultarComLimite(Supplier<T> consulta) {
        try {
            chamadasExternas.acquire();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ServicoMercadoIndisponivelException("Consulta de mercado interrompida");
        }
        try {
            return consulta.get();
        } finally {
            chamadasExternas.release();
        }
    }

    private String normalizarTicker(
            String ticker
    ) {

        if (
                ticker == null ||
                        ticker.isBlank()
        ) {

            throw new TickerNaoEncontradoException(
                    String.valueOf(ticker)
            );
        }

        String normalizado = ticker
                .trim()
                .toUpperCase();

        if (!normalizado.matches("[A-Z0-9]{4,12}")) {
            throw new TickerNaoEncontradoException(normalizado);
        }
        return normalizado;
    }
}
