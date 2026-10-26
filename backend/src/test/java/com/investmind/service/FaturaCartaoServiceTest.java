package com.investmind.service;

import com.investmind.entity.CartaoCredito;
import com.investmind.entity.FaturaCartao;
import com.investmind.exception.FaturaJaPagaException;
import com.investmind.repository.FaturaCartaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FaturaCartaoServiceTest {

    @Mock
    private FaturaCartaoRepository faturaRepository;

    @Mock
    private ParcelaCartaoRepository parcelaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private FaturaCartaoService service;

    @BeforeEach
    void setUp() {
        service = new FaturaCartaoService(
                faturaRepository,
                parcelaRepository,
                usuarioRepository
        );
    }

    @Test
    void deveImpedirNovaParcelaEmFaturaPaga() {
        CartaoCredito cartao = new CartaoCredito();
        ReflectionTestUtils.setField(cartao, "id", 10L);

        FaturaCartao fatura = new FaturaCartao();
        ReflectionTestUtils.setField(fatura, "id", 20L);
        fatura.setCartao(cartao);
        fatura.marcarPaga();

        when(faturaRepository.buscarPorCartaoECompetenciaParaAtualizacao(
                10L,
                2026,
                2
        )).thenReturn(Optional.of(fatura));

        assertThrows(
                FaturaJaPagaException.class,
                () -> service.obterOuCriar(
                        cartao,
                        LocalDate.of(2026, 2, 10),
                        LocalDate.of(2026, 2, 20)
                )
        );

        verify(faturaRepository, never()).save(any());
    }
}
