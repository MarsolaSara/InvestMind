package com.investmind.service;

import com.investmind.dto.FaturaCartaoResponseDTO;
import com.investmind.dto.FaturasEmAbertoResumoDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.FaturaCartao;
import com.investmind.entity.ParcelaCartao;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.exception.FaturaJaPagaException;
import com.investmind.repository.FaturaCartaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @Test
    void deveCarregarParcelasDeTodasAsFaturasEmUmaConsulta() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        CartaoCredito cartao = new CartaoCredito();
        ReflectionTestUtils.setField(cartao, "id", 10L);
        cartao.setNome("Cartão principal");

        FaturaCartao janeiro = fatura(20L, cartao, 1);
        FaturaCartao fevereiro = fatura(21L, cartao, 2);
        ParcelaCartao primeira = parcela(30L, janeiro, "60.00");
        ParcelaCartao segunda = parcela(31L, janeiro, "40.00");

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(faturaRepository.findByCartaoUsuarioIdOrderByAnoDescMesDesc(1L))
                .thenReturn(List.of(fevereiro, janeiro));
        when(parcelaRepository.buscarAtivasPorFaturas(
                List.of(21L, 20L),
                StatusParcelaCartao.CANCELADA
        )).thenReturn(List.of(primeira, segunda));

        List<FaturaCartaoResponseDTO> resposta = service.listar(
                "sara@email.com"
        );

        assertEquals(2, resposta.size());
        assertEquals(BigDecimal.ZERO, resposta.get(0).valorTotal());
        assertEquals(new BigDecimal("100.00"), resposta.get(1).valorTotal());
        verify(parcelaRepository, times(1)).buscarAtivasPorFaturas(
                List.of(21L, 20L),
                StatusParcelaCartao.CANCELADA
        );
        verify(parcelaRepository, never())
                .somarTotalFatura(anyLong(), any());
        verify(parcelaRepository, never())
                .findByFaturaIdAndStatusNotOrderByNumeroParcela(
                        anyLong(),
                        any()
                );
    }

    @Test
    void devePreservarMetadadosECarregarParcelasEmLoteAoPaginar() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        CartaoCredito cartao = new CartaoCredito();
        ReflectionTestUtils.setField(cartao, "id", 10L);
        cartao.setNome("Cartão principal");
        FaturaCartao janeiro = fatura(20L, cartao, 1);
        ParcelaCartao parcela = parcela(30L, janeiro, "75.00");
        PageRequest pageable = PageRequest.of(0, 1);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(faturaRepository
                .findByCartaoUsuarioIdOrderByAnoDescMesDescIdDesc(
                        1L,
                        pageable
                ))
                .thenReturn(new SliceImpl<>(
                        List.of(janeiro),
                        pageable,
                        true
                ));
        when(parcelaRepository.buscarAtivasPorFaturas(
                List.of(20L),
                StatusParcelaCartao.CANCELADA
        )).thenReturn(List.of(parcela));

        Slice<FaturaCartaoResponseDTO> resposta = service.listar(
                "sara@email.com",
                pageable
        );

        assertEquals(1, resposta.getNumberOfElements());
        assertEquals(true, resposta.hasNext());
        assertEquals(
                new BigDecimal("75.00"),
                resposta.getContent().get(0).valorTotal()
        );
        verify(parcelaRepository, times(1)).buscarAtivasPorFaturas(
                List.of(20L),
                StatusParcelaCartao.CANCELADA
        );
    }

    @Test
    void deveResumirTodasAsFaturasNaoPagasDoTitularSemUsarPagina() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(faturaRepository.countByCartaoUsuarioIdAndStatusNot(
                1L, StatusFaturaCartao.PAGA
        )).thenReturn(3L);
        when(parcelaRepository.somarParcelasDeFaturasEmAberto(
                1L, StatusFaturaCartao.PAGA, StatusParcelaCartao.CANCELADA
        )).thenReturn(new BigDecimal("125.50"));

        FaturasEmAbertoResumoDTO resumo = service.resumirEmAberto(
                "sara@email.com"
        );

        assertEquals(3L, resumo.quantidade());
        assertEquals(new BigDecimal("125.50"), resumo.valorTotal());
        verify(faturaRepository, never())
                .findByCartaoUsuarioIdOrderByAnoDescMesDesc(anyLong());
        verify(faturaRepository, never())
                .findByCartaoUsuarioIdOrderByAnoDescMesDescIdDesc(
                        anyLong(), any(Pageable.class)
                );
    }

    @Test
    void semFaturasEmAbertoDevolveZerosSomenteAposConsulta() {
        Usuario usuario = new Usuario();
        usuario.setId(2L);
        when(usuarioRepository.findByEmail("sem-fatura@email.com"))
                .thenReturn(Optional.of(usuario));
        when(faturaRepository.countByCartaoUsuarioIdAndStatusNot(
                2L, StatusFaturaCartao.PAGA
        )).thenReturn(0L);
        when(parcelaRepository.somarParcelasDeFaturasEmAberto(
                2L, StatusFaturaCartao.PAGA, StatusParcelaCartao.CANCELADA
        )).thenReturn(BigDecimal.ZERO);

        assertEquals(
                new FaturasEmAbertoResumoDTO(0, BigDecimal.ZERO),
                service.resumirEmAberto("sem-fatura@email.com")
        );
    }

    private FaturaCartao fatura(
            Long id,
            CartaoCredito cartao,
            int mes
    ) {
        FaturaCartao fatura = new FaturaCartao();
        ReflectionTestUtils.setField(fatura, "id", id);
        fatura.setCartao(cartao);
        fatura.setAno(2026);
        fatura.setMes(mes);
        fatura.setDataFechamento(LocalDate.of(2026, mes, 10));
        fatura.setDataVencimento(LocalDate.of(2026, mes, 20));
        return fatura;
    }

    private ParcelaCartao parcela(
            Long id,
            FaturaCartao fatura,
            String valor
    ) {
        ParcelaCartao parcela = new ParcelaCartao();
        ReflectionTestUtils.setField(parcela, "id", id);
        parcela.setFatura(fatura);
        parcela.setNumeroParcela(1);
        parcela.setTotalParcelas(1);
        parcela.setValor(new BigDecimal(valor));
        parcela.setDataVencimento(fatura.getDataVencimento());
        return parcela;
    }
}
