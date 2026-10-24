package com.investmind.dto;

import com.investmind.enums.TipoNotificacao;

import java.time.LocalDateTime;

public class NotificacaoResponseDTO {

    private Long id;
    private String titulo;
    private String mensagem;
    private Boolean lida;
    private LocalDateTime dataCriacao;
    private TipoNotificacao tipo;

    public NotificacaoResponseDTO(
            Long id,
            String titulo,
            String mensagem,
            TipoNotificacao tipo,
            Boolean lida,
            LocalDateTime dataCriacao
    ) {
        this.id = id;
        this.titulo = titulo;
        this.mensagem = mensagem;
        this.tipo = tipo;
        this.lida = lida;
        this.dataCriacao = dataCriacao;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getMensagem() {
        return mensagem;
    }

    public Boolean getLida() {
        return lida;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }

    public TipoNotificacao getTipo() {
        return tipo;
    }
}
