package com.investmind.integration.ai;

public record AssistenteAiProviderRequest(
        String instrucoesSistema,
        String pergunta,
        AssistenteContextoMinimizado contexto
) {
}
