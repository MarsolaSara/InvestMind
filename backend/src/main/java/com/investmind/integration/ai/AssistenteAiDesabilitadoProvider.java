package com.investmind.integration.ai;

import com.investmind.exception.AssistenteIndisponivelException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "app.ai.provider",
        havingValue = "disabled",
        matchIfMissing = true
)
public class AssistenteAiDesabilitadoProvider
        implements AssistenteAiProvider {

    @Override
    public String nome() {
        return "DESABILITADO";
    }

    @Override
    public boolean disponivel() {
        return false;
    }

    @Override
    public AssistenteAiProviderResponse responder(
            AssistenteAiProviderRequest request
    ) {
        throw new AssistenteIndisponivelException(
                "As respostas generativas estão desabilitadas neste ambiente"
        );
    }
}
