package com.investmind.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AssistenteStatusDTO(
        boolean consentimentoAtivo,
        boolean requerNovoConsentimento,
        String versaoTermos,
        LocalDateTime consentidoEm,
        LocalDateTime revogadoEm,
        String modo,
        boolean respostasGenerativasDisponiveis,
        boolean perguntasLocaisDisponiveis,
        String provedor,
        int limitePerguntas,
        long janelaLimiteSegundos,
        boolean conversasPersistidas,
        List<String> dadosAnalisados
) {
}
