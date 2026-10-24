package com.investmind.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public class MetaFinanceiraCadastroDTO {

    @NotBlank(message = "O nome da meta é obrigatório")
    private String nome;

    @NotNull(message = "O valor alvo é obrigatório")
    @DecimalMin(
            value = "0.01",
            message = "O valor alvo deve ser maior que zero"
    )
    private BigDecimal valorAlvo;

    @NotNull(message = "O valor atual é obrigatório")
    @DecimalMin(
            value = "0.00",
            message = "O valor atual não pode ser negativo"
    )
    private BigDecimal valorAtual;

    @NotNull(message = "A data limite é obrigatória")
    @Future(message = "A data limite precisa estar no futuro")
    private LocalDate dataLimite;

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public BigDecimal getValorAlvo() {
        return valorAlvo;
    }

    public void setValorAlvo(BigDecimal valorAlvo) {
        this.valorAlvo = valorAlvo;
    }

    public BigDecimal getValorAtual() {
        return valorAtual;
    }

    public void setValorAtual(BigDecimal valorAtual) {
        this.valorAtual = valorAtual;
    }

    public LocalDate getDataLimite() {
        return dataLimite;
    }

    public void setDataLimite(LocalDate dataLimite) {
        this.dataLimite = dataLimite;
    }
}