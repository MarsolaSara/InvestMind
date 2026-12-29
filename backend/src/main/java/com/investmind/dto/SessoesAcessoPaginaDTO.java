package com.investmind.dto;

import java.util.List;

public record SessoesAcessoPaginaDTO(
        List<SessaoAcessoResponseDTO> sessoes,
        int pagina,
        boolean temProxima
) {
}
