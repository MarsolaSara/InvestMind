package com.investmind.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "snapshots_carteira",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_snapshot_usuario_data",
                        columnNames = {
                                "usuario_id",
                                "data_snapshot"
                        }
                )
        }
)
public class SnapshotCarteira {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "usuario_id",
            nullable = false
    )
    private Usuario usuario;

    @Column(
            name = "data_snapshot",
            nullable = false
    )
    private LocalDate dataSnapshot;

    @Column(
            name = "patrimonio_total",
            nullable = false,
            precision = 19,
            scale = 2
    )
    private BigDecimal patrimonioTotal;

    @Column(
            name = "valor_investido",
            nullable = false,
            precision = 19,
            scale = 2
    )
    private BigDecimal valorInvestido;

    @Column(
            name = "lucro_total",
            nullable = false,
            precision = 19,
            scale = 2
    )
    private BigDecimal lucroTotal;

    @Column(
            name = "rentabilidade_percentual",
            nullable = false,
            precision = 10,
            scale = 4
    )
    private BigDecimal rentabilidadePercentual;

    @Column(
            name = "data_criacao",
            nullable = false
    )
    private LocalDateTime dataCriacao;

    @PrePersist
    public void prePersist() {
        if (dataSnapshot == null) {
            dataSnapshot = LocalDate.now();
        }

        if (dataCriacao == null) {
            dataCriacao = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public LocalDate getDataSnapshot() {
        return dataSnapshot;
    }

    public void setDataSnapshot(LocalDate dataSnapshot) {
        this.dataSnapshot = dataSnapshot;
    }

    public BigDecimal getPatrimonioTotal() {
        return patrimonioTotal;
    }

    public void setPatrimonioTotal(BigDecimal patrimonioTotal) {
        this.patrimonioTotal = patrimonioTotal;
    }

    public BigDecimal getValorInvestido() {
        return valorInvestido;
    }

    public void setValorInvestido(BigDecimal valorInvestido) {
        this.valorInvestido = valorInvestido;
    }

    public BigDecimal getLucroTotal() {
        return lucroTotal;
    }

    public void setLucroTotal(BigDecimal lucroTotal) {
        this.lucroTotal = lucroTotal;
    }

    public BigDecimal getRentabilidadePercentual() {
        return rentabilidadePercentual;
    }

    public void setRentabilidadePercentual(
            BigDecimal rentabilidadePercentual
    ) {
        this.rentabilidadePercentual = rentabilidadePercentual;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }
}