package com.investmind.entity;

import com.investmind.enums.TipoPerfilInvestidor;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "perfis_investidor")
public class PerfilInvestidor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(
            name = "usuario_id",
            nullable = false,
            unique = true
    )
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoPerfilInvestidor tipoPerfil;

    @Column(nullable = false)
    private Integer pontuacao;

    @Column(nullable = false)
    private LocalDateTime dataCalculo;

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public TipoPerfilInvestidor getTipoPerfil() {
        return tipoPerfil;
    }

    public void setTipoPerfil(TipoPerfilInvestidor tipoPerfil) {
        this.tipoPerfil = tipoPerfil;
    }

    public Integer getPontuacao() {
        return pontuacao;
    }

    public void setPontuacao(Integer pontuacao) {
        this.pontuacao = pontuacao;
    }

    public LocalDateTime getDataCalculo() {
        return dataCalculo;
    }

    public void setDataCalculo(LocalDateTime dataCalculo) {
        this.dataCalculo = dataCalculo;
    }
}
