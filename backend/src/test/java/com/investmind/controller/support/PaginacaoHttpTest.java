package com.investmind.controller.support;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaginacaoHttpTest {

    @Test
    void deveManterListagemLegadaQuandoParametrosNaoForemInformados() {
        assertFalse(PaginacaoHttp.solicitada(null, null));
        assertTrue(PaginacaoHttp.solicitada(0, null));
        assertTrue(PaginacaoHttp.solicitada(null, 20));
    }

    @Test
    void deveAplicarValoresPadraoAParametroAusente() {
        Pageable apenasPagina = PaginacaoHttp.criar(2, null);
        Pageable apenasTamanho = PaginacaoHttp.criar(null, 25);

        assertEquals(2, apenasPagina.getPageNumber());
        assertEquals(50, apenasPagina.getPageSize());
        assertEquals(0, apenasTamanho.getPageNumber());
        assertEquals(25, apenasTamanho.getPageSize());
    }

    @Test
    void deveRejeitarPaginaOuTamanhoForaDosLimites() {
        assertThrows(
                IllegalArgumentException.class,
                () -> PaginacaoHttp.criar(-1, 20)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> PaginacaoHttp.criar(0, 0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> PaginacaoHttp.criar(0, 101)
        );
    }

    @Test
    void devePreservarArrayNoCorpoEEnviarMetadadosNosHeaders() {
        Slice<String> pagina = new SliceImpl<>(
                List.of("primeiro", "segundo"),
                PageRequest.of(3, 20),
                true
        );

        ResponseEntity<List<String>> resposta =
                PaginacaoHttp.responder(pagina);

        assertEquals(List.of("primeiro", "segundo"), resposta.getBody());
        assertEquals(
                "3",
                resposta.getHeaders().getFirst(PaginacaoHttp.HEADER_NUMERO)
        );
        assertEquals(
                "20",
                resposta.getHeaders().getFirst(PaginacaoHttp.HEADER_TAMANHO)
        );
        assertEquals(
                "true",
                resposta.getHeaders().getFirst(PaginacaoHttp.HEADER_TEM_PROXIMA)
        );
    }
}
