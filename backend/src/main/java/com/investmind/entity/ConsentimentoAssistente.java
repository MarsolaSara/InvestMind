package com.investmind.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

@Entity
@Table(name = "consentimentos_ia")
public class ConsentimentoAssistente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @OneToOne
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;

    @Column(nullable = false)
    private Boolean consentido = true;

    @Column(name = "versao_termos", nullable = false, length = 20)
    private String versaoTermos;

    @Column(name = "data_consentimento", nullable = false)
    private LocalDateTime dataConsentimento;

    @Column(name = "data_revogacao")
    private LocalDateTime dataRevogacao;

    @Column(name = "data_atualizacao", nullable = false)
    private LocalDateTime dataAtualizacao;

    @PrePersist
    public void prePersist() {
        if (dataAtualizacao == null) {
            dataAtualizacao = LocalDateTime.now();
        }
    }

    @PreUpdate
    public void preUpdate() {
        dataAtualizacao = LocalDateTime.now();
    }

    public void aceitar(String versao) {
        LocalDateTime agora = LocalDateTime.now();
        consentido = true;
        versaoTermos = versao;
        dataConsentimento = agora;
        dataRevogacao = null;
        dataAtualizacao = agora;
    }

    public void revogar() {
        consentido = false;
        dataRevogacao = LocalDateTime.now();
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

    public Boolean getConsentido() {
        return consentido;
    }

    public String getVersaoTermos() {
        return versaoTermos;
    }

    public LocalDateTime getDataConsentimento() {
        return dataConsentimento;
    }

    public LocalDateTime getDataRevogacao() {
        return dataRevogacao;
    }

    public LocalDateTime getDataAtualizacao() {
        return dataAtualizacao;
    }
}
