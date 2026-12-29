package com.investmind.integration.ai;

public interface AssistenteAiProvider {

    String nome();

    boolean disponivel();

    AssistenteAiProviderResponse responder(
            AssistenteAiProviderRequest request
    );
}
