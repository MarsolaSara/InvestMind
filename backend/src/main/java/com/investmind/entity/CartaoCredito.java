package com.investmind.entity;

import com.investmind.enums.StatusCartao;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "cartoes_credito",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_cartao_usuario_nome",
                columnNames = {"usuario_id", "nome"}
        )
)
public class CartaoCredito {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conta_pagamento_padrao_id")
    private ContaFinanceira contaPagamentoPadrao;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(length = 100)
    private String instituicao;

    @Column(name = "final_cartao", length = 4)
    private String finalCartao;

    @Column(name = "limite_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal limiteTotal;

    @Column(name = "dia_fechamento", nullable = false)
    private Integer diaFechamento;

    @Column(name = "dia_vencimento", nullable = false)
    private Integer diaVencimento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusCartao status = StatusCartao.ATIVO;

    @Column(name = "incluir_patrimonio", nullable = false)
    private Boolean incluirPatrimonio = true;

    @Column(name = "data_criacao", nullable = false)
    private LocalDateTime dataCriacao;

    @Column(name = "data_atualizacao", nullable = false)
    private LocalDateTime dataAtualizacao;

    @Column(name = "data_desativacao")
    private LocalDateTime dataDesativacao;

    @PrePersist
    public void prePersist() {
        LocalDateTime agora = LocalDateTime.now();
        dataCriacao = agora;
        dataAtualizacao = agora;
        if (status == null) {
            status = StatusCartao.ATIVO;
        }
        if (incluirPatrimonio == null) {
            incluirPatrimonio = true;
        }
    }

    @PreUpdate
    public void preUpdate() {
        dataAtualizacao = LocalDateTime.now();
    }

    public void desativar() {
        status = StatusCartao.INATIVO;
        dataDesativacao = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getVersion() { return version; }
    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }
    public ContaFinanceira getContaPagamentoPadrao() { return contaPagamentoPadrao; }
    public void setContaPagamentoPadrao(ContaFinanceira conta) { this.contaPagamentoPadrao = conta; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getInstituicao() { return instituicao; }
    public void setInstituicao(String instituicao) { this.instituicao = instituicao; }
    public String getFinalCartao() { return finalCartao; }
    public void setFinalCartao(String finalCartao) { this.finalCartao = finalCartao; }
    public BigDecimal getLimiteTotal() { return limiteTotal; }
    public void setLimiteTotal(BigDecimal limiteTotal) { this.limiteTotal = limiteTotal; }
    public Integer getDiaFechamento() { return diaFechamento; }
    public void setDiaFechamento(Integer diaFechamento) { this.diaFechamento = diaFechamento; }
    public Integer getDiaVencimento() { return diaVencimento; }
    public void setDiaVencimento(Integer diaVencimento) { this.diaVencimento = diaVencimento; }
    public StatusCartao getStatus() { return status; }
    public Boolean getIncluirPatrimonio() { return incluirPatrimonio; }
    public void setIncluirPatrimonio(Boolean incluirPatrimonio) { this.incluirPatrimonio = incluirPatrimonio; }
    public LocalDateTime getDataCriacao() { return dataCriacao; }
    public LocalDateTime getDataAtualizacao() { return dataAtualizacao; }
    public LocalDateTime getDataDesativacao() { return dataDesativacao; }
}
