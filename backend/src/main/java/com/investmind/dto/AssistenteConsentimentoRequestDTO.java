package com.investmind.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AssistenteConsentimentoRequestDTO(
        @NotNull(message = "A confirmação do consentimento é obrigatória")
        @AssertTrue(message = "O consentimento deve ser confirmado")
        Boolean aceito,

        @NotBlank(message = "A versão dos termos é obrigatória")
        @Size(max = 20, message = "A versão dos termos deve ter até 20 caracteres")
        String versaoTermos
) {
}
