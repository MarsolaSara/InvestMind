package com.investmind.entity;

import com.investmind.enums.TipoContaFinanceira;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "contas_financeiras",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_conta_usuario_nome",
                columnNames = {"usuario_id", "nome"}
        )
)
public class ContaFinanceira {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 100)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoContaFinanceira tipo;

    @Column(length = 100)
    private String instituicao;

    @Column(
            name = "saldo_inicial",
            nullable = false,
            precision = 19,
            scale = 2
    )
    private BigDecimal saldoInicial = BigDecimal.ZERO;

    @Column(name = "data_saldo_inicial", nullable = false)
    private LocalDate dataSaldoInicial;

    @Column(nullable = false)
    private Boolean ativa = true;

    @Column(name = "incluir_patrimonio", nullable = false)
    private Boolean incluirPatrimonio = true;

    @Column(name = "data_criacao", nullable = false)
    private LocalDateTime dataCriacao;

    @Column(name = "data_atualizacao", nullable = false)
    private LocalDateTime dataAtualizacao;

    @Column(name = "data_exclusao")
    private LocalDateTime dataExclusao;

    @PrePersist
    public void prePersist() {
        LocalDateTime agora = LocalDateTime.now();

        if (saldoInicial == null) {
            saldoInicial = BigDecimal.ZERO;
        }
        if (dataSaldoInicial == null) {
            dataSaldoInicial = LocalDate.now();
        }
        if (ativa == null) {
            ativa = true;
        }
        if (incluirPatrimonio == null) {
            incluirPatrimonio = true;
        }

        dataCriacao = agora;
        dataAtualizacao = agora;
    }

    @PreUpdate
    public void preUpdate() {
        dataAtualizacao = LocalDateTime.now();
    }

    public void desativar() {
        ativa = false;
        dataExclusao = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getVersion() {
        return version;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public TipoContaFinanceira getTipo() {
        return tipo;
    }

    public void setTipo(TipoContaFinanceira tipo) {
        this.tipo = tipo;
    }

    public String getInstituicao() {
        return instituicao;
    }

    public void setInstituicao(String instituicao) {
        this.instituicao = instituicao;
    }

    public BigDecimal getSaldoInicial() {
        return saldoInicial;
    }

    public void setSaldoInicial(BigDecimal saldoInicial) {
        this.saldoInicial = saldoInicial;
    }

    public LocalDate getDataSaldoInicial() {
        return dataSaldoInicial;
    }

    public void setDataSaldoInicial(LocalDate dataSaldoInicial) {
        this.dataSaldoInicial = dataSaldoInicial;
    }

    public Boolean getAtiva() {
        return ativa;
    }

    public Boolean getIncluirPatrimonio() {
        return incluirPatrimonio;
    }

    public void setIncluirPatrimonio(Boolean incluirPatrimonio) {
        this.incluirPatrimonio = incluirPatrimonio;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }

    public LocalDateTime getDataAtualizacao() {
        return dataAtualizacao;
    }

    public LocalDateTime getDataExclusao() {
        return dataExclusao;
    }
}
