package com.investmind.dto;

import com.investmind.enums.TipoPerfilInvestidor;

import java.math.BigDecimal;

public class DashboardResponseDTO {

    private TipoPerfilInvestidor perfil;

    private BigDecimal patrimonioTotal;
    private BigDecimal valorInvestido;

    private BigDecimal lucroTotal;
    private BigDecimal lucroRealizado;
    private BigDecimal lucroNaoRealizado;

    private BigDecimal rentabilidadePercentual;
    private boolean rentabilidadeCalculavel;

    private Integer quantidadeAtivos;

    private BigDecimal receitasMes;
    private BigDecimal despesasMes;

    private BigDecimal aportesMes;
    private BigDecimal resgatesMes;

    private BigDecimal saldoLivreMes;

    private Long metasAtivas;
    private Long metasConcluidas;

    private Long notificacoesNaoLidas;

    public DashboardResponseDTO(
            TipoPerfilInvestidor perfil,
            BigDecimal patrimonioTotal,
            BigDecimal valorInvestido,
            BigDecimal lucroTotal,
            BigDecimal lucroRealizado,
            BigDecimal lucroNaoRealizado,
            BigDecimal rentabilidadePercentual,
            boolean rentabilidadeCalculavel,
            Integer quantidadeAtivos,
            BigDecimal receitasMes,
            BigDecimal despesasMes,
            BigDecimal aportesMes,
            BigDecimal resgatesMes,
            BigDecimal saldoLivreMes,
            Long metasAtivas,
            Long metasConcluidas,
            Long notificacoesNaoLidas
    ) {
        this.perfil = perfil;
        this.patrimonioTotal = patrimonioTotal;
        this.valorInvestido = valorInvestido;
        this.lucroTotal = lucroTotal;
        this.lucroRealizado = lucroRealizado;
        this.lucroNaoRealizado = lucroNaoRealizado;
        this.rentabilidadePercentual = rentabilidadePercentual;
        this.rentabilidadeCalculavel = rentabilidadeCalculavel;
        this.quantidadeAtivos = quantidadeAtivos;
        this.receitasMes = receitasMes;
        this.despesasMes = despesasMes;
        this.aportesMes = aportesMes;
        this.resgatesMes = resgatesMes;
        this.saldoLivreMes = saldoLivreMes;
        this.metasAtivas = metasAtivas;
        this.metasConcluidas = metasConcluidas;
        this.notificacoesNaoLidas = notificacoesNaoLidas;
    }

    public TipoPerfilInvestidor getPerfil() {
        return perfil;
    }

    public BigDecimal getPatrimonioTotal() {
        return patrimonioTotal;
    }

    public BigDecimal getValorInvestido() {
        return valorInvestido;
    }

    public BigDecimal getLucroTotal() {
        return lucroTotal;
    }

    public BigDecimal getLucroRealizado() {
        return lucroRealizado;
    }

    public BigDecimal getLucroNaoRealizado() {
        return lucroNaoRealizado;
    }

    public BigDecimal getRentabilidadePercentual() {
        return rentabilidadePercentual;
    }

    public boolean isRentabilidadeCalculavel() {
        return rentabilidadeCalculavel;
    }

    public Integer getQuantidadeAtivos() {
        return quantidadeAtivos;
    }

    public BigDecimal getReceitasMes() {
        return receitasMes;
    }

    public BigDecimal getDespesasMes() {
        return despesasMes;
    }

    public BigDecimal getAportesMes() {
        return aportesMes;
    }

    public BigDecimal getResgatesMes() {
        return resgatesMes;
    }

    public BigDecimal getSaldoLivreMes() {
        return saldoLivreMes;
    }

    public Long getMetasAtivas() {
        return metasAtivas;
    }

    public Long getMetasConcluidas() {
        return metasConcluidas;
    }

    public Long getNotificacoesNaoLidas() {
        return notificacoesNaoLidas;
    }
}
