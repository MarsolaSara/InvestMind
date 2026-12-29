package com.investmind.service;

import com.investmind.dto.CartaoCreditoCadastroDTO;
import com.investmind.dto.CartaoCreditoResponseDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.exception.LimiteCartaoInvalidoException;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.repository.projection.ValorCartaoProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartaoCreditoServiceTest {

    @Mock
    private CartaoCreditoRepository cartaoRepository;

    @Mock
    private ParcelaCartaoRepository parcelaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ContaFinanceiraService contaService;

    private CartaoCreditoService service;
    private Usuario usuario;
    private CartaoCredito cartao;

    @BeforeEach
    void setUp() {
        service = new CartaoCreditoService(
                cartaoRepository,
                parcelaRepository,
                usuarioRepository,
                contaService
        );

        usuario = new Usuario();
        usuario.setId(1L);

        cartao = new CartaoCredito();
        ReflectionTestUtils.setField(cartao, "id", 10L);
        cartao.setUsuario(usuario);
        cartao.setNome("Cartão principal");
        cartao.setLimiteTotal(new BigDecimal("1000.00"));
        cartao.setDiaFechamento(10);
        cartao.setDiaVencimento(20);
    }

    @Test
    void deveBloquearReducaoDoLimiteAbaixoDoValorUtilizado() {
        CartaoCreditoCadastroDTO dto = new CartaoCreditoCadastroDTO();
        dto.setNome("Cartão principal");
        dto.setLimiteTotal(new BigDecimal("799.99"));
        dto.setDiaFechamento(10);
        dto.setDiaVencimento(20);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(cartaoRepository.buscarPorIdEUsuarioParaAtualizacao(10L, 1L))
                .thenReturn(Optional.of(cartao));
        when(parcelaRepository.somarLimiteUtilizado(
                10L,
                List.of(StatusParcelaCartao.PENDENTE)
        )).thenReturn(new BigDecimal("800.00"));

        assertThrows(
                LimiteCartaoInvalidoException.class,
                () -> service.atualizar("sara@email.com", 10L, dto)
        );

        verify(cartaoRepository, never()).save(any());
        verify(cartaoRepository).buscarPorIdEUsuarioParaAtualizacao(10L, 1L);
    }

    @Test
    void deveSomarLimitesDeTodosOsCartoesEmUmaConsulta() {
        CartaoCredito secundario = new CartaoCredito();
        ReflectionTestUtils.setField(secundario, "id", 11L);
        secundario.setUsuario(usuario);
        secundario.setNome("Cartão secundário");
        secundario.setLimiteTotal(new BigDecimal("500.00"));
        secundario.setDiaFechamento(5);
        secundario.setDiaVencimento(15);

        ValorCartaoProjection resumo = mock(ValorCartaoProjection.class);
        when(resumo.getCartaoId()).thenReturn(10L);
        when(resumo.getValor()).thenReturn(new BigDecimal("250.00"));
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(cartaoRepository.findByUsuarioIdAndStatusOrderByNomeAsc(
                1L,
                com.investmind.enums.StatusCartao.ATIVO
        )).thenReturn(List.of(cartao, secundario));
        when(parcelaRepository.somarLimiteUtilizadoPorCartoes(
                List.of(10L, 11L),
                List.of(StatusParcelaCartao.PENDENTE)
        )).thenReturn(List.of(resumo));

        List<CartaoCreditoResponseDTO> resposta = service.listar(
                "sara@email.com"
        );

        assertEquals(new BigDecimal("250.00"), resposta.get(0).limiteUtilizado());
        assertEquals(new BigDecimal("0.00"), resposta.get(1).limiteUtilizado());
        verify(parcelaRepository, times(1)).somarLimiteUtilizadoPorCartoes(
                List.of(10L, 11L),
                List.of(StatusParcelaCartao.PENDENTE)
        );
        verify(parcelaRepository, never())
                .somarLimiteUtilizado(anyLong(), anyCollection());
    }
}
