package com.investmind.service;

import com.investmind.dto.AssistenteIndicadoresDTO;
import com.investmind.dto.AssistenteInsightDTO;
import com.investmind.dto.AssistenteResumoDTO;
import com.investmind.enums.TomInsightAssistente;
import com.investmind.integration.ai.AssistenteContextoMinimizado;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class AssistenteInsightService {

    public static final String AVISO = "Conteúdo educativo baseado nos "
            + "registros informados. Não é recomendação de investimento, "
            + "crédito ou negociação.";

    public AssistenteResumoDTO gerar(AssistenteContextoMinimizado contexto) {
        BigDecimal variacaoDespesas = calcularVariacaoDespesas(contexto);
        List<AssistenteInsightDTO> insights = new ArrayList<>();

        insights.add(insightFluxoMensal(contexto));
        if (variacaoDespesas != null) {
            insights.add(insightVariacaoDespesas(variacaoDespesas, contexto));
        }
        insights.add(insightOrcamentos(contexto));
        insights.add(insightMetas(contexto));
        insights.add(insightInvestimentos(contexto));

        AssistenteIndicadoresDTO indicadores = new AssistenteIndicadoresDTO(
                contexto.competencia(),
                contexto.receitas(),
                contexto.despesas(),
                contexto.saldoLivre(),
                variacaoDespesas,
                contexto.patrimonioTotal(),
                contexto.faturasEmAberto(),
                contexto.quantidadeAtivos(),
                contexto.metasAtivas(),
                contexto.orcamentosEmAlerta(),
                contexto.orcamentosExcedidos()
        );

        return new AssistenteResumoDTO(
                LocalDateTime.now(),
                indicadores,
                List.copyOf(insights),
                AVISO
        );
    }

    public String responderLocal(
            String pergunta,
            AssistenteContextoMinimizado contexto
    ) {
        String intencao = normalizarIntencao(pergunta);
        String competencia = formatarCompetencia(contexto.competencia());

        if (contem(
                intencao,
                "devo comprar",
                "devo vender",
                "recomenda",
                "recomendacao",
                "qual acao",
                "onde investir"
        )) {
            return "Posso explicar seus registros agregados, mas não indicar "
                    + "compra, venda ou um ativo específico. Posso mostrar seu "
                    + "fluxo mensal, patrimônio, carteira, metas ou orçamentos.";
        }
        if (contem(intencao, "resumo", "panorama", "como estao minhas financas")
                || "como esta meu mes".equals(intencao)) {
            return "Em " + competencia + ", você registrou "
                    + moeda(contexto.receitas()) + " em receitas e "
                    + moeda(contexto.despesas()) + " em despesas. O saldo "
                    + "livre é " + moeda(contexto.saldoLivre())
                    + ", e o patrimônio acompanhado soma "
                    + moeda(contexto.patrimonioTotal()) + ".";
        }
        if (contem(intencao, "orcamento", "limite de gasto")) {
            if (contexto.orcamentosTotal() == 0) {
                return "Não há orçamentos cadastrados para " + competencia
                        + ". Cadastre limites mensais para comparar com as "
                        + "despesas registradas.";
            }
            return "Em " + competencia + ", há "
                    + contexto.orcamentosTotal() + " orçamento(s): "
                    + contexto.orcamentosEmAlerta() + " em alerta e "
                    + contexto.orcamentosExcedidos() + " excedido(s).";
        }
        if (contem(intencao, "meta", "objetivo")) {
            return "Você tem " + contexto.metasAtivas() + " meta(s) ativa(s) e "
                    + contexto.metasConcluidas() + " concluída(s). A necessidade "
                    + "mensal estimada das metas ativas soma "
                    + moeda(contexto.valorMensalMetas()) + ".";
        }
        if (contem(intencao, "fatura", "cartao", "divida")) {
            return "As faturas em aberto consideradas no patrimônio somam "
                    + moeda(contexto.faturasEmAberto()) + ".";
        }
        if (contem(
                intencao,
                "investimento",
                "investi",
                "carteira",
                "ativo",
                "aporte",
                "resgate"
        )) {
            return "Sua carteira acompanha " + contexto.quantidadeAtivos()
                    + " ativo(s) com saldo, no valor de "
                    + moeda(contexto.valorInvestimentos()) + ". Em "
                    + competencia + ", foram registrados "
                    + moeda(contexto.aportes()) + " em aportes e "
                    + moeda(contexto.resgates()) + " em resgates. Isso é uma "
                    + "leitura contábil, não uma recomendação.";
        }
        if (contem(intencao, "patrimonio", "saldo das contas", "quanto tenho")) {
            return "Seu patrimônio acompanhado é "
                    + moeda(contexto.patrimonioTotal()) + ": "
                    + moeda(contexto.saldoContas()) + " em contas e "
                    + moeda(contexto.valorInvestimentos())
                    + " em investimentos, descontando "
                    + moeda(contexto.faturasEmAberto())
                    + " de faturas em aberto.";
        }
        if (contem(intencao, "receita", "entrada", "ganhei", "recebi")) {
            return "Em " + competencia + ", as receitas registradas somam "
                    + moeda(contexto.receitas()) + ".";
        }
        if (contem(intencao, "gasto", "gastei", "despesa", "saida")) {
            String variacao = descricaoVariacaoDespesas(contexto);
            return "Em " + competencia + ", as despesas registradas somam "
                    + moeda(contexto.despesas()) + variacao;
        }
        if (contem(intencao, "mudou", "variacao", "comparacao", "mes anterior")) {
            return "As despesas de " + competencia + " somam "
                    + moeda(contexto.despesas())
                    + descricaoVariacaoDespesas(contexto);
        }
        if (contem(intencao, "saldo", "sobrou", "fluxo", "meu mes", "este mes")) {
            return "Em " + competencia + ", o saldo livre registrado é "
                    + moeda(contexto.saldoLivre()) + ", considerando "
                    + moeda(contexto.receitas()) + " em receitas, "
                    + moeda(contexto.despesas()) + " em despesas, aportes e "
                    + "resgates do período.";
        }
        if (contem(intencao, "perfil")) {
            if (contexto.perfilInvestidor() == null) {
                return "Seu perfil de investidor ainda não foi preenchido. "
                        + "Você pode responder ao questionário no seu perfil.";
            }
            return "O perfil registrado é "
                    + contexto.perfilInvestidor().name().toLowerCase(Locale.ROOT)
                    + ". Ele é informativo e não determina compras ou vendas.";
        }

        return "Consigo responder localmente sobre seus totais de receitas, "
                + "despesas, saldo livre, patrimônio, investimentos, faturas, "
                + "metas e orçamentos. Por exemplo: “Quanto gastei neste mês?”";
    }

    private AssistenteInsightDTO insightFluxoMensal(
            AssistenteContextoMinimizado contexto
    ) {
        boolean semMovimentacao = contexto.receitas().signum() == 0
                && contexto.despesas().signum() == 0
                && contexto.aportes().signum() == 0
                && contexto.resgates().signum() == 0;
        if (semMovimentacao) {
            return insight(
                    "REGISTROS_MENSAIS",
                    "Mês ainda sem movimentações",
                    "Registre receitas e despesas para formar uma leitura "
                            + "mensal mais representativa.",
                    TomInsightAssistente.INFORMATIVO
            );
        }
        if (contexto.saldoLivre().signum() < 0) {
            return insight(
                    "FLUXO_MENSAL",
                    "Saldo livre mensal negativo",
                    "As saídas e os aportes registrados superam as entradas "
                            + "e os resgates desta competência.",
                    TomInsightAssistente.ATENCAO
            );
        }
        if (contexto.saldoLivre().signum() > 0) {
            return insight(
                    "FLUXO_MENSAL",
                    "Saldo livre mensal positivo",
                    "Os registros desta competência mantêm entradas líquidas "
                            + "acima das saídas e dos aportes.",
                    TomInsightAssistente.POSITIVO
            );
        }
        return insight(
                "FLUXO_MENSAL",
                "Fluxo mensal equilibrado",
                "Entradas e saídas líquidas estão equilibradas nos registros "
                        + "da competência.",
                TomInsightAssistente.INFORMATIVO
        );
    }

    private AssistenteInsightDTO insightVariacaoDespesas(
            BigDecimal variacao,
            AssistenteContextoMinimizado contexto
    ) {
        BigDecimal diferenca = contexto.despesas()
                .subtract(contexto.despesasMesAnterior());
        // O percentual de duas casas é só para exibição: não antecipa 5%.
        BigDecimal limite = contexto.despesasMesAnterior()
                .multiply(new BigDecimal("0.05"));
        if (diferenca.compareTo(limite) >= 0) {
            return insight(
                    "VARIACAO_DESPESAS",
                    "Despesas acima do mês anterior",
                    "O total de despesas registradas aumentou "
                            + percentualAbsoluto(variacao)
                            + " em relação à competência anterior.",
                    TomInsightAssistente.ATENCAO
            );
        }
        if (diferenca.compareTo(limite.negate()) <= 0) {
            return insight(
                    "VARIACAO_DESPESAS",
                    "Despesas abaixo do mês anterior",
                    "O total de despesas registradas diminuiu "
                            + percentualAbsoluto(variacao)
                            + " em relação à competência anterior.",
                    TomInsightAssistente.POSITIVO
            );
        }
        return insight(
                "VARIACAO_DESPESAS",
                "Despesas estáveis",
                "A variação das despesas registradas ficou abaixo de 5% "
                        + "em relação à competência anterior.",
                TomInsightAssistente.INFORMATIVO
        );
    }

    private AssistenteInsightDTO insightOrcamentos(
            AssistenteContextoMinimizado contexto
    ) {
        if (contexto.orcamentosExcedidos() > 0) {
            return insight(
                    "ORCAMENTOS",
                    "Orçamentos excedidos",
                    contexto.orcamentosExcedidos()
                            + " orçamento(s) mensal(is) ultrapassaram o limite "
                            + "informado.",
                    TomInsightAssistente.ATENCAO
            );
        }
        if (contexto.orcamentosEmAlerta() > 0) {
            return insight(
                    "ORCAMENTOS",
                    "Orçamentos próximos do limite",
                    contexto.orcamentosEmAlerta()
                            + " orçamento(s) já consumiram pelo menos 80% do "
                            + "limite informado.",
                    TomInsightAssistente.ATENCAO
            );
        }
        if (contexto.orcamentosTotal() == 0) {
            return insight(
                    "ORCAMENTOS",
                    "Sem orçamentos nesta competência",
                    "Não há limites mensais cadastrados para comparar com as "
                            + "despesas registradas.",
                    TomInsightAssistente.INFORMATIVO
            );
        }
        return insight(
                "ORCAMENTOS",
                "Orçamentos dentro dos limites",
                "Todos os orçamentos cadastrados permanecem abaixo da faixa "
                        + "de alerta.",
                TomInsightAssistente.POSITIVO
        );
    }

    private AssistenteInsightDTO insightMetas(
            AssistenteContextoMinimizado contexto
    ) {
        if (contexto.metasAtivas() == 0) {
            return insight(
                    "METAS",
                    "Nenhuma meta financeira ativa",
                    "Cadastre uma meta para acompanhar prazo, progresso e "
                            + "necessidade mensal estimada.",
                    TomInsightAssistente.INFORMATIVO
            );
        }
        if (contexto.valorMensalMetas().compareTo(
                contexto.saldoLivre().max(BigDecimal.ZERO)
        ) > 0) {
            return insight(
                    "METAS",
                    "Metas exigem mais que o saldo livre do mês",
                    "A necessidade mensal estimada das metas ativas supera o "
                            + "saldo livre registrado nesta competência.",
                    TomInsightAssistente.ATENCAO
            );
        }
        return insight(
                "METAS",
                "Metas compatíveis com o saldo livre",
                "A necessidade mensal estimada das metas ativas cabe no saldo "
                        + "livre registrado nesta competência.",
                TomInsightAssistente.POSITIVO
        );
    }

    private AssistenteInsightDTO insightInvestimentos(
            AssistenteContextoMinimizado contexto
    ) {
        if (contexto.quantidadeAtivos() == 0) {
            return insight(
                    "INVESTIMENTOS",
                    "Carteira sem posições ativas",
                    "Não há posições contábeis com saldo para analisar neste "
                            + "momento.",
                    TomInsightAssistente.INFORMATIVO
            );
        }
        if (contexto.quantidadeAtivos() == 1) {
            return insight(
                    "INVESTIMENTOS",
                    "Uma posição ativa cadastrada",
                    "A leitura da carteira está concentrada em um único ativo "
                            + "registrado; isso é um diagnóstico cadastral, não "
                            + "uma recomendação de compra.",
                    TomInsightAssistente.ATENCAO
            );
        }
        return insight(
                "INVESTIMENTOS",
                "Carteira com múltiplas posições",
                contexto.quantidadeAtivos()
                        + " ativos com saldo estão sendo acompanhados. A "
                        + "quantidade, isoladamente, não mede diversificação.",
                TomInsightAssistente.INFORMATIVO
        );
    }

    private BigDecimal calcularVariacaoDespesas(
            AssistenteContextoMinimizado contexto
    ) {
        if (contexto.despesasMesAnterior().signum() == 0) {
            return null;
        }
        return contexto.despesas()
                .subtract(contexto.despesasMesAnterior())
                .divide(
                        contexto.despesasMesAnterior(),
                        6,
                        RoundingMode.HALF_UP
                )
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private String percentualAbsoluto(BigDecimal valor) {
        return valor.abs().stripTrailingZeros().toPlainString() + "%";
    }

    private String descricaoVariacaoDespesas(
            AssistenteContextoMinimizado contexto
    ) {
        BigDecimal variacao = calcularVariacaoDespesas(contexto);
        if (variacao == null) {
            return ". Ainda não há base no mês anterior para comparar.";
        }
        int sentido = contexto.despesas()
                .subtract(contexto.despesasMesAnterior()).signum();
        if (sentido == 0) {
            return ", sem variação em relação ao mês anterior.";
        }
        if (variacao.signum() == 0) {
            return ", uma " + (sentido > 0 ? "alta" : "queda")
                    + " inferior a 0,01% em relação ao mês anterior.";
        }
        return ", uma " + (sentido > 0 ? "alta de " : "queda de ")
                + percentual(variacao.abs()) + " em relação ao mês anterior.";
    }

    private String normalizarIntencao(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private boolean contem(String texto, String... termos) {
        for (String termo : termos) {
            if (texto.contains(termo)) {
                return true;
            }
        }
        return false;
    }

    private String formatarCompetencia(String competencia) {
        try {
            YearMonth periodo = YearMonth.parse(competencia);
            return "%02d/%d".formatted(
                    periodo.getMonthValue(),
                    periodo.getYear()
            );
        } catch (RuntimeException exception) {
            return competencia;
        }
    }

    private String moeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(
                Locale.forLanguageTag("pt-BR")
        ).format(valor);
    }

    private String percentual(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(
                Locale.forLanguageTag("pt-BR")
        );
        formato.setMinimumFractionDigits(0);
        formato.setMaximumFractionDigits(2);
        return formato.format(valor) + "%";
    }

    private AssistenteInsightDTO insight(
            String codigo,
            String titulo,
            String descricao,
            TomInsightAssistente tom
    ) {
        return new AssistenteInsightDTO(codigo, titulo, descricao, tom);
    }
}
