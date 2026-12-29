package com.investmind.service;

import com.investmind.entity.Investimento;
import com.investmind.entity.PerfilInvestidor;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoAtivo;
import com.investmind.enums.TipoNotificacao;
import com.investmind.enums.TipoPerfilInvestidor;
import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.PerfilInvestidorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

// Cotações sintéticas e notificação mockada: nenhum mercado ou banco é acessado.
@ExtendWith(MockitoExtension.class)
class RegraCarteiraLimiaresTest {

    @Mock private InvestimentoRepository investimentoRepository;
    @Mock private PerfilInvestidorRepository perfilRepository;
    @Mock private BrapiClient brapiClient;
    @Mock private NotificacaoService notificacaoService;

    private RegraCarteiraService service;
    private Usuario titular;

    @BeforeEach
    void setUp() {
        service = new RegraCarteiraService(investimentoRepository,
                perfilRepository, brapiClient, notificacaoService);
        titular = new Usuario();
        titular.setId(1L);
    }

    @Test
    void concentracaoEstritamenteAcimaDeCinquentaNaoSomeNoArredondamento() {
        analisar(TipoPerfilInvestidor.ARROJADO, Map.of(),
                investimento("FIXA_A", TipoAtivo.RENDA_FIXA, "5000.0001"),
                investimento("OUTRO_B", TipoAtivo.OUTRO, "4999.9999"));

        verify(notificacaoService).criar(eq(titular),
                eq("Concentração elevada em FIXA_A"), contains("50.00%"),
                eq(TipoNotificacao.RISCO));
        verifyNoMoreInteractions(notificacaoService);
    }

    @Test
    void concentracaoIgualACinquentaNaoEAlerta() {
        analisar(TipoPerfilInvestidor.ARROJADO, Map.of(),
                investimento("FIXA_A", TipoAtivo.RENDA_FIXA, "5000.0000"),
                investimento("OUTRO_B", TipoAtivo.OUTRO, "5000.0000"));

        verifyNoInteractions(notificacaoService);
    }

    @Test
    void conservadorEstritamenteAcimaDeTrintaRecebeAviso() {
        analisar(TipoPerfilInvestidor.CONSERVADOR,
                Map.of("ACAO_A", cotacao("3000.0001")),
                investimento("ACAO_A", TipoAtivo.ACAO, "1.0000"),
                investimento("FIXA_B", TipoAtivo.RENDA_FIXA, "3500.0000"),
                investimento("OUTRO_C", TipoAtivo.OUTRO, "3499.9999"));

        verify(notificacaoService).criar(eq(titular),
                eq("Carteira incompatível com perfil conservador"),
                contains("30.00%"), eq(TipoNotificacao.ALERTA));
        verifyNoMoreInteractions(notificacaoService);
    }

    @Test
    void conservadorIgualATrintaNaoRecebeAviso() {
        analisar(TipoPerfilInvestidor.CONSERVADOR,
                Map.of("ACAO_A", cotacao("3000.0000")),
                investimento("ACAO_A", TipoAtivo.ACAO, "1.0000"),
                investimento("FIXA_B", TipoAtivo.RENDA_FIXA, "3500.0000"),
                investimento("OUTRO_C", TipoAtivo.OUTRO, "3500.0000"));

        verifyNoInteractions(notificacaoService);
    }

    @Test
    void moderadoEstritamenteAcimaDeSessentaRecebeAviso() {
        analisar(TipoPerfilInvestidor.MODERADO,
                Map.of("ACAO_A", cotacao("3000.0001"),
                        "ETF_B", cotacao("3000.0000")),
                investimento("ACAO_A", TipoAtivo.ACAO, "1.0000"),
                investimento("ETF_B", TipoAtivo.ETF, "1.0000"),
                investimento("FIXA_C", TipoAtivo.RENDA_FIXA, "3999.9999"));

        verify(notificacaoService).criar(eq(titular),
                eq("Carteira incompatível com perfil moderado"),
                contains("60.00%"), eq(TipoNotificacao.ALERTA));
        verifyNoMoreInteractions(notificacaoService);
    }

    @Test
    void moderadoIgualASessentaNaoRecebeAviso() {
        analisar(TipoPerfilInvestidor.MODERADO,
                Map.of("ACAO_A", cotacao("3000.0000"),
                        "ETF_B", cotacao("3000.0000")),
                investimento("ACAO_A", TipoAtivo.ACAO, "1.0000"),
                investimento("ETF_B", TipoAtivo.ETF, "1.0000"),
                investimento("FIXA_C", TipoAtivo.RENDA_FIXA, "4000.0000"));

        verifyNoInteractions(notificacaoService);
    }

    private void analisar(TipoPerfilInvestidor tipo,
                         Map<String, BrapiCotacaoDataDTO> cotacoes,
                         Investimento... investimentos) {
        PerfilInvestidor perfil = new PerfilInvestidor();
        perfil.setTipoPerfil(tipo);
        when(investimentoRepository.findByUsuarioIdAndAtivoTrue(1L))
                .thenReturn(List.of(investimentos));
        when(perfilRepository.findByUsuarioId(1L)).thenReturn(Optional.of(perfil));
        when(brapiClient.buscarCotacoes(anyList())).thenReturn(cotacoes);

        service.analisarCarteira(titular);
    }

    private Investimento investimento(String ticker, TipoAtivo tipo, String preco) {
        Investimento investimento = new Investimento();
        investimento.setTicker(ticker);
        investimento.setTipoAtivo(tipo);
        investimento.setQuantidade(new BigDecimal("1.00000000"));
        investimento.setPrecoMedio(new BigDecimal(preco));
        return investimento;
    }

    private BrapiCotacaoDataDTO cotacao(String preco) {
        BrapiCotacaoDataDTO cotacao = new BrapiCotacaoDataDTO();
        cotacao.setRegularMarketPrice(new BigDecimal(preco));
        return cotacao;
    }
}
