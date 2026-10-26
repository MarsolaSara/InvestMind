package com.investmind.dto;

import com.investmind.enums.CategoriaFinanceira;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public class CompraCartaoCadastroDTO {
    @NotNull(message = "O cartão é obrigatório")
    private Long cartaoId;
    @NotBlank(message = "A descrição é obrigatória")
    @Size(max = 200)
    private String descricao;
    @NotNull(message = "A categoria é obrigatória")
    private CategoriaFinanceira categoria;
    @NotNull(message = "O valor é obrigatório")
    @DecimalMin(value = "0.01")
    @Digits(integer = 17, fraction = 2)
    private BigDecimal valorTotal;
    @NotNull(message = "A data da compra é obrigatória")
    @PastOrPresent(message = "A compra não pode estar no futuro")
    private LocalDate dataCompra;
    @NotNull(message = "A quantidade de parcelas é obrigatória")
    @Min(1) @Max(48)
    private Integer quantidadeParcelas;

    public Long getCartaoId() { return cartaoId; }
    public void setCartaoId(Long cartaoId) { this.cartaoId = cartaoId; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public CategoriaFinanceira getCategoria() { return categoria; }
    public void setCategoria(CategoriaFinanceira categoria) { this.categoria = categoria; }
    public BigDecimal getValorTotal() { return valorTotal; }
    public void setValorTotal(BigDecimal valorTotal) { this.valorTotal = valorTotal; }
    public LocalDate getDataCompra() { return dataCompra; }
    public void setDataCompra(LocalDate dataCompra) { this.dataCompra = dataCompra; }
    public Integer getQuantidadeParcelas() { return quantidadeParcelas; }
    public void setQuantidadeParcelas(Integer quantidadeParcelas) { this.quantidadeParcelas = quantidadeParcelas; }
}
