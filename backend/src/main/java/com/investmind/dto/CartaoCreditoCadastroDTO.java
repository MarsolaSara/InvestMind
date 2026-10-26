package com.investmind.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public class CartaoCreditoCadastroDTO {

    @NotBlank(message = "O nome do cartão é obrigatório")
    @Size(max = 100, message = "O nome deve possuir no máximo 100 caracteres")
    private String nome;

    @Size(max = 100, message = "A instituição deve possuir no máximo 100 caracteres")
    private String instituicao;

    @Pattern(regexp = "\\d{4}", message = "O final do cartão deve possuir 4 números")
    private String finalCartao;

    @NotNull(message = "O limite é obrigatório")
    @DecimalMin(value = "0.01", message = "O limite deve ser maior que zero")
    @Digits(integer = 17, fraction = 2, message = "O limite possui formato inválido")
    private BigDecimal limiteTotal;

    @NotNull(message = "O dia de fechamento é obrigatório")
    @Min(1) @Max(28)
    private Integer diaFechamento;

    @NotNull(message = "O dia de vencimento é obrigatório")
    @Min(1) @Max(28)
    private Integer diaVencimento;

    private Long contaPagamentoPadraoId;
    private Boolean incluirPatrimonio = true;

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getInstituicao() { return instituicao; }
    public void setInstituicao(String instituicao) { this.instituicao = instituicao; }
    public String getFinalCartao() { return finalCartao; }
    public void setFinalCartao(String finalCartao) { this.finalCartao = finalCartao; }
    public BigDecimal getLimiteTotal() { return limiteTotal; }
    public void setLimiteTotal(BigDecimal limiteTotal) { this.limiteTotal = limiteTotal; }
    public Integer getDiaFechamento() { return diaFechamento; }
    public void setDiaFechamento(Integer diaFechamento) { this.diaFechamento = diaFechamento; }
    public Integer getDiaVencimento() { return diaVencimento; }
    public void setDiaVencimento(Integer diaVencimento) { this.diaVencimento = diaVencimento; }
    public Long getContaPagamentoPadraoId() { return contaPagamentoPadraoId; }
    public void setContaPagamentoPadraoId(Long id) { this.contaPagamentoPadraoId = id; }
    public Boolean getIncluirPatrimonio() { return incluirPatrimonio; }
    public void setIncluirPatrimonio(Boolean incluirPatrimonio) { this.incluirPatrimonio = incluirPatrimonio; }
}
