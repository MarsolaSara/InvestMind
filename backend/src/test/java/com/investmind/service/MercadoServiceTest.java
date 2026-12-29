package com.investmind.service;

import com.investmind.dto.MercadoAtivoDetalheDTO;
import com.investmind.dto.MercadoBuscaResponseDTO;
import com.investmind.dto.MercadoHistoricoResponseDTO;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoAtivo;
import com.investmind.exception.BrapiNaoAutorizadoException;
import com.investmind.exception.ServicoMercadoIndisponivelException;
import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.integration.dto.BrapiHistoricoItemDTO;
import com.investmind.integration.dto.BrapiHistoricoPontoDTO;
import com.investmind.integration.dto.BrapiHistoricoResponseDTO;
import com.investmind.integration.dto.BrapiHistoricoSerieDTO;
import com.investmind.integration.dto.BrapiTickerItemDTO;
import com.investmind.integration.dto.BrapiTickerQuoteDTO;
import com.investmind.integration.dto.BrapiTickerResponseDTO;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MercadoServiceTest {

    @Mock
    private BrapiClient brapiClient;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private InvestimentoRepository investimentoRepository;

    private MercadoService service;

    @BeforeEach
    void setUp() {
        service = new MercadoService(
                brapiClient,
                usuarioRepository,
                investimentoRepository
        );
    }

    @Test
    void deveMapearBuscaRealParaContratoDoMercado() {
        BrapiTickerItemDTO item = criarTicker();
        BrapiTickerResponseDTO response = new BrapiTickerResponseDTO();
        response.setResults(List.of(item));
        response.setRequestedAt("2026-11-07T18:00:00Z");
        when(brapiClient.buscarAtivos("petr", "stock", null, 5))
                .thenReturn(response);

        MercadoBuscaResponseDTO resultado = service.buscarAtivos(
                "petr",
                TipoAtivo.ACAO,
                5
        );

        assertEquals(1, resultado.resultados().size());
        assertEquals("PETR4", resultado.resultados().getFirst().ticker());
        assertEquals(TipoAtivo.ACAO, resultado.resultados().getFirst().tipoAtivo());
        assertEquals(
                new BigDecimal("38.25"),
                resultado.resultados().getFirst().preco()
        );
        assertEquals("2026-11-07T18:00:00Z", resultado.atualizadoEm());
    }

    @Test
    void deveIncluirSomentePosicaoDoUsuarioNoDetalhe() {
        Usuario usuario = new Usuario();
        usuario.setId(7L);
        BrapiTickerResponseDTO cadastro = new BrapiTickerResponseDTO();
        cadastro.setResults(List.of(criarTicker()));
        BrapiCotacaoDataDTO cotacao = new BrapiCotacaoDataDTO();
        cotacao.setShortName("Petrobras PN");
        cotacao.setLongName("Petróleo Brasileiro S.A.");
        cotacao.setCurrency("BRL");
        cotacao.setRegularMarketPrice(new BigDecimal("38.25"));
        cotacao.setRegularMarketTime("2026-11-07T17:00:00Z");

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndTickerAndAtivoTrue(
                7L,
                "PETR4"
        )).thenReturn(Optional.empty());
        when(brapiClient.buscarAtivos("PETR4", null, null, 10))
                .thenReturn(cadastro);
        when(brapiClient.buscarCotacao("PETR4")).thenReturn(cotacao);

        MercadoAtivoDetalheDTO detalhe = service.buscarDetalhe(
                "sara@email.com",
                "petr4"
        );

        assertEquals("PETR4", detalhe.ticker());
        assertEquals(TipoAtivo.ACAO, detalhe.tipoAtivo());
        assertEquals(BigDecimal.ZERO, detalhe.quantidadeCarteira());
        assertNull(detalhe.investimentoId());
        assertTrue(detalhe.cotacaoDetalhadaDisponivel());
        verify(investimentoRepository).findByUsuarioIdAndTickerAndAtivoTrue(
                7L,
                "PETR4"
        );
    }

    @Test
    void deveAbrirAtivoComCotacaoResumidaQuandoDetalheNaoEstaAutorizado() {
        Usuario usuario = new Usuario();
        usuario.setId(7L);
        BrapiTickerResponseDTO cadastro = new BrapiTickerResponseDTO();
        cadastro.setResults(List.of(criarTicker()));
        cadastro.setRequestedAt("2026-11-07T18:00:00Z");

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndTickerAndAtivoTrue(
                7L,
                "PETR4"
        )).thenReturn(Optional.empty());
        when(brapiClient.buscarAtivos("PETR4", null, null, 10))
                .thenReturn(cadastro);
        when(brapiClient.buscarCotacao("PETR4"))
                .thenThrow(new BrapiNaoAutorizadoException());

        MercadoAtivoDetalheDTO detalhe = service.buscarDetalhe(
                "sara@email.com",
                "PETR4"
        );

        assertFalse(detalhe.cotacaoDetalhadaDisponivel());
        assertEquals(new BigDecimal("38.25"), detalhe.preco());
        assertEquals(new BigDecimal("1.20"), detalhe.variacaoPercentual());
        assertEquals(1000L, detalhe.volume());
        assertEquals("2026-11-07T18:00:00Z", detalhe.atualizadoEm());
        assertNull(detalhe.abertura());
    }

    @Test
    void deveConverterHistoricoSemInventarPontos() {
        BrapiHistoricoPontoDTO ponto = new BrapiHistoricoPontoDTO();
        ponto.setDate(1794009600L);
        ponto.setClose(new BigDecimal("38.25"));
        ponto.setAdjustedClose(new BigDecimal("38.10"));
        ponto.setVolume(1000L);
        BrapiHistoricoSerieDTO serie = new BrapiHistoricoSerieDTO();
        serie.setUsedInterval("1d");
        serie.setUsedRange("3mo");
        serie.setHistoricalDataPrice(List.of(ponto));
        BrapiHistoricoItemDTO item = new BrapiHistoricoItemDTO();
        item.setSymbol("PETR4");
        item.setData(serie);
        BrapiHistoricoResponseDTO response = new BrapiHistoricoResponseDTO();
        response.setResults(List.of(item));
        response.setRequestedAt("2026-11-07T18:00:00Z");
        when(brapiClient.buscarHistorico("PETR4", "3mo", "1d"))
                .thenReturn(response);

        MercadoHistoricoResponseDTO historico = service.buscarHistorico(
                "PETR4",
                "3M"
        );

        assertEquals(1, historico.pontos().size());
        assertEquals(
                new BigDecimal("38.25"),
                historico.pontos().getFirst().fechamento()
        );
        assertEquals("2026-11-07T18:00:00Z", historico.atualizadoEm());
    }

    @Test
    void ordenaEDeduplicaSomenteFechamentosValidos() {
        BrapiHistoricoPontoDTO tarde = new BrapiHistoricoPontoDTO();
        tarde.setDate(1794096000L);
        tarde.setClose(new BigDecimal("40"));
        BrapiHistoricoPontoDTO cedo = new BrapiHistoricoPontoDTO();
        cedo.setDate(1794009600L);
        cedo.setClose(new BigDecimal("38"));
        BrapiHistoricoPontoDTO substituto = new BrapiHistoricoPontoDTO();
        substituto.setDate(1794009600L);
        substituto.setClose(new BigDecimal("39"));
        BrapiHistoricoPontoDTO invalido = new BrapiHistoricoPontoDTO();
        invalido.setDate(1794182400L);
        invalido.setClose(BigDecimal.ZERO);
        BrapiHistoricoSerieDTO serie = new BrapiHistoricoSerieDTO();
        serie.setUsedRange("1mo");
        serie.setUsedInterval("1d");
        serie.setHistoricalDataPrice(List.of(tarde, cedo, substituto, invalido));
        BrapiHistoricoItemDTO item = new BrapiHistoricoItemDTO();
        item.setSymbol("PETR4");
        item.setData(serie);
        BrapiHistoricoResponseDTO response = new BrapiHistoricoResponseDTO();
        response.setResults(List.of(item));
        when(brapiClient.buscarHistorico("PETR4", "1mo", "1d")).thenReturn(response);

        MercadoHistoricoResponseDTO result = service.buscarHistorico("PETR4", "1M");
        assertEquals(2, result.pontos().size());
        assertTrue(result.pontos().getFirst().data().isBefore(result.pontos().getLast().data()));
        assertEquals(new BigDecimal("39"), result.pontos().getFirst().fechamento());
    }

    @Test
    void naoAceitaSerieDeOutroSimboloOuPeriodo() {
        BrapiHistoricoSerieDTO serie = new BrapiHistoricoSerieDTO();
        serie.setUsedRange("3mo");
        serie.setUsedInterval("1d");
        serie.setHistoricalDataPrice(List.of());
        BrapiHistoricoItemDTO item = new BrapiHistoricoItemDTO();
        item.setSymbol("OUT4");
        item.setData(serie);
        BrapiHistoricoResponseDTO response = new BrapiHistoricoResponseDTO();
        response.setResults(List.of(item));
        when(brapiClient.buscarHistorico("PETR4", "1mo", "1d")).thenReturn(response);
        assertThrows(ServicoMercadoIndisponivelException.class,
                () -> service.buscarHistorico("PETR4", "1M"));
    }

    private BrapiTickerItemDTO criarTicker() {
        BrapiTickerQuoteDTO quote = new BrapiTickerQuoteDTO();
        quote.setLastPrice(new BigDecimal("38.25"));
        quote.setChangePercent(new BigDecimal("1.20"));
        quote.setVolume(1000L);

        BrapiTickerItemDTO item = new BrapiTickerItemDTO();
        item.setSymbol("PETR4");
        item.setName("Petrobras");
        item.setLongName("Petróleo Brasileiro S.A.");
        item.setAssetType("stock");
        item.setSubType("stock");
        item.setCurrency("BRL");
        item.setIsActive(true);
        item.setQuote(quote);
        return item;
    }
}
