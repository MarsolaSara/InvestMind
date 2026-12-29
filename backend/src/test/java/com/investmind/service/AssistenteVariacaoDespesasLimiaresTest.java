package com.investmind.service;

import com.investmind.dto.AssistenteInsightDTO;
import com.investmind.dto.AssistenteResumoDTO;
import com.investmind.enums.TomInsightAssistente;
import com.investmind.integration.ai.AssistenteContextoMinimizado;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Contexto agregado sintético; não acessa dados do produto nem provider externo.
class AssistenteVariacaoDespesasLimiaresTest {

    private final AssistenteInsightService service = new AssistenteInsightService();

    @Test
    void aumentoAbaixoDeCincoNaoViraAlertaAoArredondar() {
        AssistenteResumoDTO resumo = service.gerar(contexto("1050.00", "1000.01"));

        assertEquals(new BigDecimal("5.00"),
                resumo.indicadores().variacaoDespesasPercentual());
        assertEquals("Despesas estáveis", insight(resumo).titulo());
        assertEquals(TomInsightAssistente.INFORMATIVO, insight(resumo).tom());
    }

    @Test
    void quedaAbaixoDeCincoNaoViraInsightPositivoAoArredondar() {
        AssistenteResumoDTO resumo = service.gerar(contexto("950.02", "1000.01"));

        assertEquals(new BigDecimal("-5.00"),
                resumo.indicadores().variacaoDespesasPercentual());
        assertEquals("Despesas estáveis", insight(resumo).titulo());
        assertEquals(TomInsightAssistente.INFORMATIVO, insight(resumo).tom());
    }

    @Test
    void variacoesExatamenteEmCincoMantemOsDoisAlertas() {
        AssistenteInsightDTO alta = insight(service.gerar(contexto("1050.00", "1000.00")));
        AssistenteInsightDTO queda = insight(service.gerar(contexto("950.00", "1000.00")));

        assertEquals("Despesas acima do mês anterior", alta.titulo());
        assertEquals(TomInsightAssistente.ATENCAO, alta.tom());
        assertEquals("Despesas abaixo do mês anterior", queda.titulo());
        assertEquals(TomInsightAssistente.POSITIVO, queda.tom());
    }

    @Test
    void diferencaDeUmCentavoNaoEDescritaComoVariacaoZero() {
        AssistenteContextoMinimizado alta = contexto("1000000.01", "1000000.00");
        AssistenteContextoMinimizado queda = contexto("999999.99", "1000000.00");

        assertEquals(new BigDecimal("0.00"), service.gerar(alta)
                .indicadores().variacaoDespesasPercentual());
        assertEquals(new BigDecimal("0.00"), service.gerar(queda)
                .indicadores().variacaoDespesasPercentual());
        String respostaAlta = service.responderLocal("Quanto gastei neste mês?", alta);
        String respostaQueda = service.responderLocal("Quanto gastei neste mês?", queda);
        assertTrue(respostaAlta.contains("alta inferior a 0,01%"));
        assertTrue(respostaQueda.contains("queda inferior a 0,01%"));
        assertFalse(respostaAlta.contains("sem variação"));
        assertFalse(respostaQueda.contains("sem variação"));
    }

    @Test
    void despesasIguaisContinuamSemVariacao() {
        AssistenteContextoMinimizado igual = contexto("1000.00", "1000.00");

        assertEquals(new BigDecimal("0.00"), service.gerar(igual)
                .indicadores().variacaoDespesasPercentual());
        assertTrue(service.responderLocal("Quanto gastei neste mês?", igual)
                .contains("sem variação"));
        assertEquals("Despesas estáveis", insight(service.gerar(igual)).titulo());
    }

    private AssistenteInsightDTO insight(AssistenteResumoDTO resumo) {
        return resumo.insights().stream()
                .filter(item -> item.codigo().equals("VARIACAO_DESPESAS"))
                .findFirst().orElseThrow();
    }

    private AssistenteContextoMinimizado contexto(String despesas, String anteriores) {
        return new AssistenteContextoMinimizado(
                "2026-11", null,
                BigDecimal.ZERO, new BigDecimal(despesas), new BigDecimal(anteriores),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                0, 0L, 0L, BigDecimal.ZERO, 0, 0, 0
        );
    }
}
