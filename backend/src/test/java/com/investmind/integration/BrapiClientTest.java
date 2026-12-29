package com.investmind.integration;

import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.integration.dto.BrapiHistoricoResponseDTO;
import com.investmind.integration.dto.BrapiTickerResponseDTO;
import com.investmind.exception.BrapiNaoAutorizadoException;
import com.investmind.exception.ServicoMercadoIndisponivelException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BrapiClientTest {

    private MockRestServiceServer server;
    private BrapiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://brapi.test");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new BrapiClient(builder.build(), "");
    }

    @Test
    void deveConsultarUmAtivoPorChamadaParaRespeitarPlanoGratuito() {
        esperarSimbolos("PETR4", """
                {"results":[{"symbol":"PETR4","data":{
                  "shortName":"Petrobras","currency":"BRL",
                  "regularMarketPrice":38.25,"regularMarketChangePercent":1.2
                }}]}
                """);
        esperarSimbolos("VALE3", """
                {"results":[{"symbol":"VALE3","data":{
                  "shortName":"Vale","currency":"BRL",
                  "regularMarketPrice":62.10,"regularMarketChangePercent":-0.4
                }}]}
                """);

        Map<String, BrapiCotacaoDataDTO> cotacoes = client.buscarCotacoes(
                List.of("PETR4", "VALE3")
        );

        assertEquals(2, cotacoes.size());
        assertEquals(
                new BigDecimal("38.25"),
                cotacoes.get("PETR4").getRegularMarketPrice()
        );
        assertEquals(
                new BigDecimal("62.10"),
                cotacoes.get("VALE3").getRegularMarketPrice()
        );
        server.verify();
    }

    @Test
    void naoRepeteEmEndpointLegadoQuandoChaveOuLimiteBloqueiaHistorico() {
        server.expect(request -> assertTrue(request.getURI().getPath()
                        .endsWith("/api/v2/stocks/historical")))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        assertThrows(BrapiNaoAutorizadoException.class,
                () -> client.buscarHistorico("BBAS3", "3mo", "1d"));
        server.verify();
    }

    @Test
    void limiteDaBrapiNaoIniciaUmaSegundaConsulta() {
        server.expect(request -> assertTrue(request.getURI().getPath()
                        .endsWith("/api/v2/stocks/historical")))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        ServicoMercadoIndisponivelException error = assertThrows(
                ServicoMercadoIndisponivelException.class,
                () -> client.buscarHistorico("PETR4", "1mo", "1d"));
        assertTrue(error.getMessage().contains("Limite"));
        server.verify();
    }

    @Test
    void naoGuardaSerieVaziaComoSucessoNoCache() {
        server.expect(request -> assertTrue(request.getURI().getPath()
                        .endsWith("/api/v2/stocks/historical")))
                .andRespond(withSuccess("""
                        {"results":[{"symbol":"PETR4","data":{"usedRange":"3mo",
                         "usedInterval":"1d","historicalDataPrice":[]}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(request -> assertTrue(request.getURI().getPath()
                        .endsWith("/api/v2/stocks/historical")))
                .andRespond(withSuccess("""
                        {"results":[{"symbol":"PETR4","data":{"usedRange":"3mo",
                         "usedInterval":"1d","historicalDataPrice":[{"date":1794009600,"close":38.25}]}}]}
                        """, MediaType.APPLICATION_JSON));
        assertThrows(ServicoMercadoIndisponivelException.class,
                () -> client.buscarHistorico("PETR4", "3mo", "1d"));
        assertEquals(1, client.buscarHistorico("PETR4", "3mo", "1d")
                .getResults().getFirst().getData().getHistoricalDataPrice().size());
        server.verify();
    }

    @Test
    void deveCompartilharBuscaConcorrenteDoMesmoTicker() throws Exception {
        esperarSimbolos("PETR4", """
                {"results":[{"symbol":"PETR4","data":{
                  "shortName":"Petrobras","currency":"BRL",
                  "regularMarketPrice":38.25,"regularMarketChangePercent":1.2
                }}]}
                """);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);

        try {
            Future<BrapiCotacaoDataDTO> primeira = executor.submit(() -> {
                inicio.await();
                return client.buscarCotacao("PETR4");
            });
            Future<BrapiCotacaoDataDTO> segunda = executor.submit(() -> {
                inicio.await();
                return client.buscarCotacao("petr4");
            });

            inicio.countDown();
            assertEquals(
                    new BigDecimal("38.25"),
                    primeira.get().getRegularMarketPrice()
            );
            assertEquals(
                    new BigDecimal("38.25"),
                    segunda.get().getRegularMarketPrice()
            );
            server.verify();
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void deveBuscarAtivosComFiltrosECompartilharCache() {
        server.expect(request -> {
                    var parametros = UriComponentsBuilder
                            .fromUri(request.getURI())
                            .build()
                            .getQueryParams();
                    assertEquals("Petr", parametros.getFirst("search"));
                    assertEquals("stock", parametros.getFirst("type"));
                    assertEquals("5", parametros.getFirst("limit"));
                })
                .andRespond(withSuccess("""
                        {
                          "results":[{
                            "symbol":"PETR4",
                            "name":"Petrobras",
                            "assetType":"stock",
                            "subType":"stock",
                            "currency":"BRL",
                            "isActive":true,
                            "quote":{"lastPrice":38.25,"changePercent":1.2,"volume":1000}
                          }],
                          "requestedAt":"2026-11-07T18:00:00Z"
                        }
                        """, MediaType.APPLICATION_JSON));

        BrapiTickerResponseDTO primeira = client.buscarAtivos(
                "Petr",
                "stock",
                null,
                5
        );
        BrapiTickerResponseDTO segunda = client.buscarAtivos(
                "petr",
                "stock",
                null,
                5
        );

        assertEquals("PETR4", primeira.getResults().getFirst().getSymbol());
        assertTrue(primeira.getResults().getFirst().isActive());
        assertEquals(
                new BigDecimal("38.25"),
                segunda.getResults().getFirst().getQuote().getLastPrice()
        );
        server.verify();
    }

    @Test
    void deveBuscarHistoricoOrdenadoSemDadosBrutos() {
        server.expect(request -> {
                    var parametros = UriComponentsBuilder
                            .fromUri(request.getURI())
                            .build()
                            .getQueryParams();
                    assertEquals("PETR4", parametros.getFirst("symbols"));
                    assertEquals("3mo", parametros.getFirst("range"));
                    assertEquals("1d", parametros.getFirst("interval"));
                    assertEquals("asc", parametros.getFirst("sortOrder"));
                })
                .andRespond(withSuccess("""
                        {
                          "results":[{
                            "requestedSymbol":"PETR4",
                            "symbol":"PETR4",
                            "changed":false,
                            "data":{
                              "usedInterval":"1d",
                              "usedRange":"3mo",
                              "historicalDataPrice":[{
                                "date":1794009600,
                                "open":37.50,
                                "high":39.00,
                                "low":37.10,
                                "close":38.25,
                                "adjustedClose":38.25,
                                "volume":1000
                              }]
                            }
                          }],
                          "requestedAt":"2026-11-07T18:00:00Z"
                        }
                        """, MediaType.APPLICATION_JSON));

        BrapiHistoricoResponseDTO historico = client.buscarHistorico(
                "petr4",
                "3mo",
                "1d"
        );

        assertEquals(
                new BigDecimal("38.25"),
                historico.getResults().getFirst().getData()
                        .getHistoricalDataPrice().getFirst().getClose()
        );
        server.verify();
    }

    @Test
    void deveUsarEndpointLegadoQuandoHistoricoV2Falha() {
        server.expect(request -> assertTrue(
                        request.getURI().getPath().endsWith(
                                "/api/v2/stocks/historical"
                        )
                ))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        server.expect(request -> {
                    assertTrue(request.getURI().getPath().endsWith(
                            "/api/quote/PETR4"
                    ));
                    var parametros = UriComponentsBuilder
                            .fromUri(request.getURI())
                            .build()
                            .getQueryParams();
                    assertEquals("3mo", parametros.getFirst("range"));
                    assertEquals("1d", parametros.getFirst("interval"));
                })
                .andRespond(withSuccess("""
                        {
                          "results":[{
                            "symbol":"PETR4",
                            "historicalDataPrice":[{
                              "date":1794009600,
                              "open":37.50,
                              "high":39.00,
                              "low":37.10,
                              "close":38.25,
                              "adjustedClose":38.25,
                              "volume":1000
                            }]
                          }],
                          "requestedAt":"2026-11-07T18:00:00Z"
                        }
                        """, MediaType.APPLICATION_JSON));

        BrapiHistoricoResponseDTO historico = client.buscarHistorico(
                "PETR4",
                "3mo",
                "1d"
        );

        assertEquals(
                new BigDecimal("38.25"),
                historico.getResults().getFirst().getData()
                        .getHistoricalDataPrice().getFirst().getClose()
        );
        assertEquals(
                "2026-11-07T18:00:00Z",
                historico.getRequestedAt()
        );
        server.verify();
    }

    private void esperarSimbolos(String simbolos, String resposta) {
        server.expect(request -> assertEquals(
                        simbolos,
                        UriComponentsBuilder.fromUri(request.getURI())
                                .build()
                                .getQueryParams()
                                .getFirst("symbols")
                ))
                .andRespond(withSuccess(resposta, MediaType.APPLICATION_JSON));
    }
}
