package com.investmind.controller;

import com.investmind.controller.support.PaginacaoHttp;
import com.investmind.dto.LancamentoFinanceiroResponseDTO;
import com.investmind.service.LancamentoFinanceiroService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FinanceiroControllerTest {

    @Mock
    private LancamentoFinanceiroService financeiroService;

    @Mock
    private Authentication authentication;

    private FinanceiroController controller;

    @BeforeEach
    void setUp() {
        controller = new FinanceiroController(financeiroService);
        when(authentication.getName()).thenReturn("sara@email.com");
    }

    @Test
    void deveManterContratoLegadoSemParametrosDePaginacao() {
        when(financeiroService.listarMes("sara@email.com", 2026, 1))
                .thenReturn(List.of());

        ResponseEntity<List<LancamentoFinanceiroResponseDTO>> resposta =
                controller.listarMes(
                        authentication,
                        2026,
                        1,
                        null,
                        null
                );

        assertEquals(List.of(), resposta.getBody());
        assertFalse(resposta.getHeaders().containsHeader(
                PaginacaoHttp.HEADER_NUMERO
        ));
        verify(financeiroService).listarMes("sara@email.com", 2026, 1);
        verify(financeiroService, never()).listarMes(
                any(),
                anyInt(),
                anyInt(),
                any(Pageable.class)
        );
    }

    @Test
    void devePaginarSemEnveloparOArrayDeResposta() {
        Slice<LancamentoFinanceiroResponseDTO> pagina = new SliceImpl<>(
                List.of(),
                PageRequest.of(2, 15),
                true
        );
        when(financeiroService.listarMes(
                "sara@email.com",
                2026,
                1,
                PageRequest.of(2, 15)
        )).thenReturn(pagina);

        ResponseEntity<List<LancamentoFinanceiroResponseDTO>> resposta =
                controller.listarMes(authentication, 2026, 1, 2, 15);

        assertEquals(List.of(), resposta.getBody());
        assertEquals(
                "2",
                resposta.getHeaders().getFirst(PaginacaoHttp.HEADER_NUMERO)
        );
        assertEquals(
                "15",
                resposta.getHeaders().getFirst(PaginacaoHttp.HEADER_TAMANHO)
        );
        assertEquals(
                "true",
                resposta.getHeaders().getFirst(
                        PaginacaoHttp.HEADER_TEM_PROXIMA
                )
        );
        verify(financeiroService, never()).listarMes(
                "sara@email.com",
                2026,
                1
        );
    }
}
