package com.investmind.entity;

import com.investmind.enums.ResultadoLogin;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "historico_login")
public class HistoricoLogin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(length = 100)
    private String ip;

    @Column(
            name = "user_agent",
            length = 500
    )
    private String userAgent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ResultadoLogin resultado;

    @Column(nullable = false)
    private LocalDateTime data;

    @PrePersist
    public void prePersist() {
        data = LocalDateTime.now();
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

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    public ResultadoLogin getResultado() {
        return resultado;
    }

    public void setResultado(ResultadoLogin resultado) {
        this.resultado = resultado;
    }

    public LocalDateTime getData() {
        return data;
    }
}
