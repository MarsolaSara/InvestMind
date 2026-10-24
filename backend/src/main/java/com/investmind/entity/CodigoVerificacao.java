package com.investmind.entity;

import com.investmind.enums.TipoCodigoVerificacao;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "codigos_verificacao")
public class CodigoVerificacao {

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

    @Column(
            name = "codigo_hash",
            nullable = false,
            length = 100
    )
    private String codigoHash;

    @Column(
            name = "data_expiracao",
            nullable = false
    )
    private LocalDateTime dataExpiracao;

    @Column(nullable = false)
    private Boolean usado = false;

    @Column(
            name = "data_criacao",
            nullable = false
    )
    private LocalDateTime dataCriacao;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_codigo", nullable = false, length = 30)
    private TipoCodigoVerificacao tipoCodigo;

    @Column(nullable = false)
    private Integer tentativas = 0;

    @PrePersist
    public void prePersist() {
        dataCriacao = LocalDateTime.now();

        if (usado == null) {
            usado = false;
        }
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

    public String getCodigoHash() {
        return codigoHash;
    }

    public void setCodigoHash(String codigoHash) {
        this.codigoHash = codigoHash;
    }

    public LocalDateTime getDataExpiracao() {
        return dataExpiracao;
    }

    public void setDataExpiracao(LocalDateTime dataExpiracao) {
        this.dataExpiracao = dataExpiracao;
    }

    public Boolean getUsado() {
        return usado;
    }

    public void setUsado(Boolean usado) {
        this.usado = usado;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }

    public TipoCodigoVerificacao getTipoCodigo() {
        return tipoCodigo;
    }

    public void setTipoCodigo(TipoCodigoVerificacao tipoCodigo) {
        this.tipoCodigo = tipoCodigo;
    }

    public Integer getTentativas() {
        return tentativas;
    }

    public void setTentativas(Integer tentativas) {
        this.tentativas = tentativas;
    }
}
