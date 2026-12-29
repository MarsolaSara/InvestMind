package com.investmind.controller.support;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.http.ResponseEntity;

import java.util.List;

public final class PaginacaoHttp {

    public static final String HEADER_NUMERO = "X-Page-Number";
    public static final String HEADER_TAMANHO = "X-Page-Size";
    public static final String HEADER_TEM_PROXIMA = "X-Has-Next";

    private static final int PAGINA_PADRAO = 0;
    private static final int TAMANHO_PADRAO = 50;
    private static final int TAMANHO_MAXIMO = 100;

    private PaginacaoHttp() {
    }

    public static boolean solicitada(Integer pagina, Integer tamanho) {
        return pagina != null || tamanho != null;
    }

    public static Pageable criar(Integer pagina, Integer tamanho) {
        int numeroPagina = pagina == null ? PAGINA_PADRAO : pagina;
        int tamanhoPagina = tamanho == null ? TAMANHO_PADRAO : tamanho;

        if (numeroPagina < 0) {
            throw new IllegalArgumentException(
                    "O número da página não pode ser negativo"
            );
        }
        if (tamanhoPagina < 1 || tamanhoPagina > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException(
                    "O tamanho da página deve estar entre 1 e 100"
            );
        }

        return PageRequest.of(numeroPagina, tamanhoPagina);
    }

    public static <T> ResponseEntity<List<T>> responder(Slice<T> pagina) {
        return ResponseEntity.ok()
                .header(HEADER_NUMERO, String.valueOf(pagina.getNumber()))
                .header(HEADER_TAMANHO, String.valueOf(pagina.getSize()))
                .header(
                        HEADER_TEM_PROXIMA,
                        String.valueOf(pagina.hasNext())
                )
                .body(pagina.getContent());
    }
}
