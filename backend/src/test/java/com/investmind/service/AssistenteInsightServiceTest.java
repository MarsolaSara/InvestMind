package com.investmind.service;

import com.investmind.dto.AssistenteResumoDTO;
import com.investmind.enums.TipoPerfilInvestidor;
import com.investmind.enums.TomInsightAssistente;
import com.investmind.integration.ai.AssistenteContextoMinimizado;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistenteInsightServiceTest {

    private final AssistenteInsightService service =
            new AssistenteInsightService();

    @Test
    void deveGerarDiagnosticosDeterministicosSemInventarDados() {
        AssistenteResumoDTO resumo = service.gerar(contexto(
                "5000.00",
                "4000.00",
                "3200.00",
                "1000.00",
                1,
                1,
                1,
                "1500.00"
        ));

        assertEquals(
                new BigDecimal("25.00"),
                resumo.indicadores().variacaoDespesasPercentual()
        );
        assertTrue(resumo.insights().stream().anyMatch(insight ->
                insight.codigo().equals("VARIACAO_DESPESAS")
                        && insight.tom() == TomInsightAssistente.ATENCAO
        ));
        assertTrue(resumo.insights().stream().anyMatch(insight ->
                insight.codigo().equals("ORCAMENTOS")
                        && insight.tom() == TomInsightAssistente.ATENCAO
        ));
        assertTrue(resumo.insights().stream().anyMatch(insight ->
                insight.codigo().equals("INVESTIMENTOS")
                        && insight.descricao().contains("não uma recomendação")
        ));
    }

    @Test
    void deveExplicitarQuandoNaoHaBaseMensal() {
        AssistenteResumoDTO resumo = service.gerar(contexto(
                "0",
                "0",
                "0",
                "0",
                0,
                0,
                0,
                "0"
        ));

        assertNull(resumo.indicadores().variacaoDespesasPercentual());
        assertEquals(
                "Mês ainda sem movimentações",
                resumo.insights().getFirst().titulo()
        );
        assertTrue(resumo.aviso().contains("Não é recomendação"));
    }

    @Test
    void deveResponderPerguntasLocaisSomenteComDadosAgregados() {
        AssistenteContextoMinimizado contexto = contexto(
                "5000.00",
                "4000.00",
                "3200.00",
                "1000.00",
                2,
                1,
                0,
                "500.00"
        );

        String despesas = service.responderLocal(
                "Quanto gastei neste mês?",
                contexto
        );
        String recomendacao = service.responderLocal(
                "Qual ação você recomenda?",
                contexto
        );
        String carteira = service.responderLocal(
                "Quanto tenho em investimentos?",
                contexto
        );

        assertTrue(despesas.contains("4.000,00"));
        assertTrue(despesas.contains("alta de 25%"));
        assertTrue(recomendacao.contains("não indicar compra, venda"));
        assertTrue(carteira.contains("2 ativo(s)"));
        assertTrue(carteira.contains("2.000,00"));
    }

    private AssistenteContextoMinimizado contexto(
            String receitas,
            String despesas,
            String despesasAnterior,
            String saldoLivre,
            int quantidadeAtivos,
            int orcamentosTotal,
            int orcamentosExcedidos,
            String valorMensalMetas
    ) {
        return new AssistenteContextoMinimizado(
                "2026-11",
                TipoPerfilInvestidor.MODERADO,
                new BigDecimal(receitas),
                new BigDecimal(despesas),
                new BigDecimal(despesasAnterior),
                new BigDecimal(saldoLivre),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("10000.00"),
                new BigDecimal("8000.00"),
                new BigDecimal("2000.00"),
                BigDecimal.ZERO,
                quantidadeAtivos,
                1L,
                0L,
                new BigDecimal(valorMensalMetas),
                orcamentosTotal,
                0,
                orcamentosExcedidos
        );
    }
}
