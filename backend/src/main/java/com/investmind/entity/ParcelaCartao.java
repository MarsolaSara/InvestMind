package com.investmind.entity;

import com.investmind.enums.StatusParcelaCartao;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(
        name = "parcelas_cartao",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_parcela_compra_numero",
                columnNames = {"compra_id", "numero_parcela"}
        )
)
public class ParcelaCartao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "compra_id", nullable = false)
    private CompraCartao compra;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cartao_id", nullable = false)
    private CartaoCredito cartao;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fatura_id", nullable = false)
    private FaturaCartao fatura;

    @Column(name = "numero_parcela", nullable = false)
    private Integer numeroParcela;

    @Column(name = "total_parcelas", nullable = false)
    private Integer totalParcelas;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal valor;

    @Column(name = "data_vencimento", nullable = false)
    private LocalDate dataVencimento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusParcelaCartao status = StatusParcelaCartao.PENDENTE;

    public void cancelar() {
        status = StatusParcelaCartao.CANCELADA;
    }

    public void marcarPaga() {
        status = StatusParcelaCartao.PAGA;
    }

    public void reabrirAposCancelamento() {
        if (status == StatusParcelaCartao.PAGA) {
            status = StatusParcelaCartao.PENDENTE;
        }
    }

    public Long getId() { return id; }
    public Long getVersion() { return version; }
    public CompraCartao getCompra() { return compra; }
    public void setCompra(CompraCartao compra) { this.compra = compra; }
    public CartaoCredito getCartao() { return cartao; }
    public void setCartao(CartaoCredito cartao) { this.cartao = cartao; }
    public FaturaCartao getFatura() { return fatura; }
    public void setFatura(FaturaCartao fatura) { this.fatura = fatura; }
    public Integer getNumeroParcela() { return numeroParcela; }
    public void setNumeroParcela(Integer numeroParcela) { this.numeroParcela = numeroParcela; }
    public Integer getTotalParcelas() { return totalParcelas; }
    public void setTotalParcelas(Integer totalParcelas) { this.totalParcelas = totalParcelas; }
    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }
    public LocalDate getDataVencimento() { return dataVencimento; }
    public void setDataVencimento(LocalDate dataVencimento) { this.dataVencimento = dataVencimento; }
    public StatusParcelaCartao getStatus() { return status; }
}
