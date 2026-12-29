package com.investmind.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssistentePerguntaDTO(
        @NotBlank(message = "A pergunta é obrigatória")
        @Size(
                max = 500,
                message = "A pergunta deve ter no máximo 500 caracteres"
        )
        String mensagem
) {
}
