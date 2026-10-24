package com.investmind.dto;

import com.investmind.enums.TipoContaFinanceira;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ContaFinanceiraAtualizacaoDTO {

    @NotBlank(message = "O nome da conta é obrigatório")
    @Size(max = 100, message = "O nome deve possuir no máximo 100 caracteres")
    private String nome;

    @NotNull(message = "O tipo da conta é obrigatório")
    private TipoContaFinanceira tipo;

    @Size(max = 100, message = "A instituição deve possuir no máximo 100 caracteres")
    private String instituicao;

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

    public Boolean getIncluirPatrimonio() {
        return incluirPatrimonio;
    }

    public void setIncluirPatrimonio(Boolean incluirPatrimonio) {
        this.incluirPatrimonio = incluirPatrimonio;
    }
}
