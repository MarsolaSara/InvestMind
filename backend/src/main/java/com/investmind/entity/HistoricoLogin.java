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

    // getters e setters
}
