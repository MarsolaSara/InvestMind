package com.investmind.dto;

import com.investmind.enums.TipoContaFinanceira;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public class ContaFinanceiraCadastroDTO {

    @NotBlank(message = "O nome da conta é obrigatório")
    @Size(max = 100, message = "O nome deve possuir no máximo 100 caracteres")
    private String nome;

    @NotNull(message = "O tipo da conta é obrigatório")
    private TipoContaFinanceira tipo;

    @Size(max = 100, message = "A instituição deve possuir no máximo 100 caracteres")
    private String instituicao;

    @NotNull(message = "O saldo inicial é obrigatório")
    @Digits(integer = 17, fraction = 2, message = "O saldo inicial possui formato inválido")
    private BigDecimal saldoInicial;

    @NotNull(message = "A data do saldo inicial é obrigatória")
    @PastOrPresent(message = "A data do saldo inicial não pode estar no futuro")
    private LocalDate dataSaldoInicial;

    private Boolean incluirPatrimonio = true;

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public TipoContaFinanceira getTipo() {
        return tipo;
    }

    public void setTipo(TipoContaFinanceira tipo) {
        this.tipo = tipo;
    }

    public String getInstituicao() {
        return instituicao;
    }

    public void setInstituicao(String instituicao) {
        this.instituicao = instituicao;
    }

    public BigDecimal getSaldoInicial() {
        return saldoInicial;
    }

    public void setSaldoInicial(BigDecimal saldoInicial) {
        this.saldoInicial = saldoInicial;
    }

    public LocalDate getDataSaldoInicial() {
        return dataSaldoInicial;
    }

    public void setDataSaldoInicial(LocalDate dataSaldoInicial) {
        this.dataSaldoInicial = dataSaldoInicial;
    }

    public Boolean getIncluirPatrimonio() {
        return incluirPatrimonio;
    }

    public void setIncluirPatrimonio(Boolean incluirPatrimonio) {
        this.incluirPatrimonio = incluirPatrimonio;
    }
}
