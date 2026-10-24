package com.investmind.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "desafios_autenticacao")
public class DesafioAutenticacao {

    @Id
    @Column(length = 36)
    private String id;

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

    @Column(
            name = "data_criacao",
            nullable = false
    )
    private LocalDateTime dataCriacao;

    @Column(
            name = "ultimo_envio",
            nullable = false
    )
    private LocalDateTime ultimoEnvio;

    @Column(nullable = false)
    private Integer tentativas = 0;

    @Column(nullable = false)
    private Boolean usado = false;

    @PrePersist
    public void prePersist() {

        if (id == null) {
            id = UUID.randomUUID().toString();
        }

        if (dataCriacao == null) {
            dataCriacao = LocalDateTime.now();
        }

        if (ultimoEnvio == null) {
            ultimoEnvio = LocalDateTime.now();
        }

        if (tentativas == null) {
            tentativas = 0;
        }

        if (usado == null) {
            usado = false;
        }
    }

    public String getId() {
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

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }

    public LocalDateTime getUltimoEnvio() {
        return ultimoEnvio;
    }

    public void setUltimoEnvio(LocalDateTime ultimoEnvio) {
        this.ultimoEnvio = ultimoEnvio;
    }

    public Integer getTentativas() {
        return tentativas;
    }

    public void setTentativas(Integer tentativas) {
        this.tentativas = tentativas;
    }

    public Boolean getUsado() {
        return usado;
    }

    public void setUsado(Boolean usado) {
        this.usado = usado;
    }
}
