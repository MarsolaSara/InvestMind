package com.investmind.integration;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.investmind.exception.BrapiNaoAutorizadoException;
import com.investmind.exception.ServicoMercadoIndisponivelException;
import com.investmind.exception.TickerNaoEncontradoException;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.integration.dto.BrapiCotacaoItemDTO;
import com.investmind.integration.dto.BrapiCotacaoResponseDTO;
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
import java.util.stream.Collectors;

@Component
public class BrapiClient {

    private final RestClient restClient;
    private final String token;

    private final Cache<String, BrapiCotacaoDataDTO> cache =
            Caffeine.newBuilder()
                    .maximumSize(500)
                    .expireAfterWrite(
                            Duration.ofSeconds(60)
                    )
                    .build();

    private final Map<String, BrapiCotacaoDataDTO>
            ultimaCotacaoConhecida =
            new ConcurrentHashMap<>();

    public BrapiClient(
            @Value("${brapi.base-url}") String baseUrl,
            @Value("${brapi.token:}") String token
    ) {

        this.token = token;

        HttpClient httpClient =
                HttpClient.newBuilder()
                        .connectTimeout(
                                Duration.ofSeconds(3)
                        )
                        .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(
                        httpClient
                );

        requestFactory.setReadTimeout(
                Duration.ofSeconds(5)
        );

        this.restClient =
                RestClient.builder()
                        .baseUrl(baseUrl)
                        .requestFactory(
                                requestFactory
                        )
                        .build();
    }

    public BrapiCotacaoDataDTO buscarCotacao(
            String ticker
    ) {

        String tickerNormalizado =
                normalizarTicker(ticker);

        BrapiCotacaoDataDTO cacheado =
                cache.getIfPresent(
                        tickerNormalizado
                );

        if (cacheado != null) {
            return cacheado;
        }

        try {

            BrapiCotacaoDataDTO cotacao =
                    buscarCotacaoNaApi(
                            tickerNormalizado
                    );

            cache.put(
                    tickerNormalizado,
                    cotacao
            );

            ultimaCotacaoConhecida.put(
                    tickerNormalizado,
                    cotacao
            );

            return cotacao;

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

        String simbolos =
                String.join(
                        ",",
                        tickers
                );

        try {

            BrapiCotacaoResponseDTO response =
                    executarRequisicao(
                            simbolos
                    );

            if (
                    response == null ||
                            response.getResults() == null
            ) {

                aplicarFallbacks(
                        tickers,
                        resultado
                );

                return;
            }

            for (
                    BrapiCotacaoItemDTO item :
                    response.getResults()
            ) {

                if (
                        item == null ||
                                item.getSymbol() == null ||
                                item.getData() == null
                ) {
                    continue;
                }

                String ticker =
                        item
                                .getSymbol()
                                .trim()
                                .toUpperCase();

                BrapiCotacaoDataDTO cotacao =
                        item.getData();

                resultado.put(
                        ticker,
                        cotacao
                );

                cache.put(
                        ticker,
                        cotacao
                );

                ultimaCotacaoConhecida.put(
                        ticker,
                        cotacao
                );
            }

            for (String ticker : tickers) {

                if (
                        !resultado.containsKey(
                                ticker
                        )
                ) {

                    BrapiCotacaoDataDTO fallback =
                            ultimaCotacaoConhecida
                                    .get(ticker);

                    if (fallback != null) {

                        resultado.put(
                                ticker,
                                fallback
                        );
                    }
                }
            }

        } catch (
                BrapiNaoAutorizadoException |
                TickerNaoEncontradoException exception
        ) {

            throw exception;

        } catch (Exception exception) {

            aplicarFallbacks(
                    tickers,
                    resultado
            );
        }
    }

    private BrapiCotacaoResponseDTO executarRequisicao(
            String simbolos
    ) {

        try {

            return restClient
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
                    );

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

    private void aplicarFallbacks(
            List<String> tickers,
            Map<String, BrapiCotacaoDataDTO> resultado
    ) {

        boolean encontrouAlgum =
                !resultado.isEmpty();

        for (String ticker : tickers) {

            BrapiCotacaoDataDTO fallback =
                    ultimaCotacaoConhecida
                            .get(ticker);

            if (fallback != null) {

                resultado.put(
                        ticker,
                        fallback
                );

                encontrouAlgum = true;
            }
        }

        if (!encontrouAlgum) {

            throw new ServicoMercadoIndisponivelException(
                    "Não foi possível obter as cotações do mercado"
            );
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

        return ticker
                .trim()
                .toUpperCase();
    }
}