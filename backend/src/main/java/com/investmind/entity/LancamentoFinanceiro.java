package com.investmind.entity;

import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoLancamento;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "lancamentos_financeiros")
public class LancamentoFinanceiro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "usuario_id",
            nullable = false
    )
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "conta_id",
            nullable = false
    )
    private ContaFinanceira conta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transferencia_id")
    private TransferenciaFinanceira transferencia;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorrencia_id")
    private RecorrenciaFinanceira recorrencia;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pagamento_fatura_id", unique = true)
    private PagamentoFatura pagamentoFatura;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "movimentacao_id", unique = true)
    private Movimentacao movimentacao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoLancamento tipo;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private CategoriaFinanceira categoria;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusLancamento status = StatusLancamento.EFETIVADO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrigemLancamento origem = OrigemLancamento.MANUAL;

    @Column(name = "referencia_externa", length = 100)
    private String referenciaExterna;

    @Column(nullable = false, length = 200)
    private String descricao;

    @Column(
            nullable = false,
            precision = 19,
            scale = 2
    )
    private BigDecimal valor;

    @Column(
            name = "data_lancamento",
            nullable = false
    )
    private LocalDate dataLancamento;

    @Column(
            name = "data_criacao",
            nullable = false
    )
    private LocalDateTime dataCriacao;

    @Column(name = "data_atualizacao", nullable = false)
    private LocalDateTime dataAtualizacao;

    @Column(name = "data_exclusao")
    private LocalDateTime dataExclusao;

    @PrePersist
    public void prePersist() {

        if (dataLancamento == null) {
            dataLancamento = LocalDate.now();
        }

        LocalDateTime agora = LocalDateTime.now();
        dataCriacao = agora;
        dataAtualizacao = agora;

        if (status == null) {
            status = StatusLancamento.EFETIVADO;
        }
        if (origem == null) {
            origem = OrigemLancamento.MANUAL;
        }
    }

    @PreUpdate
    public void preUpdate() {
        dataAtualizacao = LocalDateTime.now();
    }

    public void cancelar() {
        status = StatusLancamento.CANCELADO;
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

    public ContaFinanceira getConta() {
        return conta;
    }

    public void setConta(ContaFinanceira conta) {
        this.conta = conta;
    }

    public TransferenciaFinanceira getTransferencia() {
        return transferencia;
    }

    public void setTransferencia(
            TransferenciaFinanceira transferencia
    ) {
        this.transferencia = transferencia;
    }

    public RecorrenciaFinanceira getRecorrencia() {
        return recorrencia;
    }

    public void setRecorrencia(
            RecorrenciaFinanceira recorrencia
    ) {
        this.recorrencia = recorrencia;
    }

    public PagamentoFatura getPagamentoFatura() {
        return pagamentoFatura;
    }

    public void setPagamentoFatura(PagamentoFatura pagamentoFatura) {
        this.pagamentoFatura = pagamentoFatura;
    }

    public Movimentacao getMovimentacao() {
        return movimentacao;
    }

    public void setMovimentacao(Movimentacao movimentacao) {
        this.movimentacao = movimentacao;
    }

    public TipoLancamento getTipo() {
        return tipo;
    }

    public void setTipo(TipoLancamento tipo) {
        this.tipo = tipo;
    }

    public CategoriaFinanceira getCategoria() {
        return categoria;
    }

    public void setCategoria(CategoriaFinanceira categoria) {
        this.categoria = categoria;
    }

    public StatusLancamento getStatus() {
        return status;
    }

    public void setStatus(StatusLancamento status) {
        this.status = status;
    }

    public OrigemLancamento getOrigem() {
        return origem;
    }

    public void setOrigem(OrigemLancamento origem) {
        this.origem = origem;
    }

    public String getReferenciaExterna() {
        return referenciaExterna;
    }

    public void setReferenciaExterna(String referenciaExterna) {
        this.referenciaExterna = referenciaExterna;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    public LocalDate getDataLancamento() {
        return dataLancamento;
    }

    public void setDataLancamento(LocalDate dataLancamento) {
        this.dataLancamento = dataLancamento;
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
