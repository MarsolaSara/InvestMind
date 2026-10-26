package com.investmind.service;

import com.investmind.dto.CompraCartaoCadastroDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.CompraCartao;
import com.investmind.entity.FaturaCartao;
import com.investmind.entity.ParcelaCartao;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.exception.CompraComParcelaPagaException;
import com.investmind.exception.LimiteCartaoExcedidoException;
import com.investmind.repository.CompraCartaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompraCartaoServiceTest {

    @Mock
    private CompraCartaoRepository compraRepository;

    @Mock
    private ParcelaCartaoRepository parcelaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private CartaoCreditoService cartaoService;

    @Mock
    private FaturaCartaoService faturaService;

    @Mock
    private OrcamentoMensalService orcamentoService;

    private CompraCartaoService service;
    private Usuario usuario;
    private CartaoCredito cartao;

    @BeforeEach
    void setUp() {
        service = new CompraCartaoService(
                compraRepository,
                parcelaRepository,
                usuarioRepository,
                cartaoService,
                faturaService,
                orcamentoService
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
    void deveUsarFaturaDoMesmoMesAntesDoFechamento() {
        CompraCartaoService.CicloFatura ciclo = service.calcularPrimeiroCiclo(
                cartao,
                LocalDate.of(2026, 1, 8)
        );

        assertEquals(LocalDate.of(2026, 1, 10), ciclo.dataFechamento());
        assertEquals(LocalDate.of(2026, 1, 20), ciclo.dataVencimento());
    }

    @Test
    void deveUsarFaturaSeguinteDepoisDoFechamento() {
        CompraCartaoService.CicloFatura ciclo = service.calcularPrimeiroCiclo(
                cartao,
                LocalDate.of(2026, 1, 11)
        );

        assertEquals(LocalDate.of(2026, 2, 10), ciclo.dataFechamento());
        assertEquals(LocalDate.of(2026, 2, 20), ciclo.dataVencimento());
    }

    @Test
    void deveVencerNoMesSeguinteQuandoVencimentoAntecedeFechamento() {
        cartao.setDiaFechamento(20);
        cartao.setDiaVencimento(5);

        CompraCartaoService.CicloFatura ciclo = service.calcularPrimeiroCiclo(
                cartao,
                LocalDate.of(2026, 1, 21)
        );

        assertEquals(LocalDate.of(2026, 2, 20), ciclo.dataFechamento());
        assertEquals(LocalDate.of(2026, 3, 5), ciclo.dataVencimento());
    }

    @Test
    void deveDistribuirCentavosEGerarTodasAsParcelas() {
        CompraCartaoCadastroDTO dto = criarDto(
                new BigDecimal("100.00"),
                3
        );

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(cartaoService.buscarAtivoParaAtualizacao(1L, 10L))
                .thenReturn(cartao);
        when(cartaoService.calcularLimiteUtilizado(10L))
                .thenReturn(new BigDecimal("250.00"));
        when(compraRepository.save(any(CompraCartao.class)))
                .thenAnswer(invocation -> {
                    CompraCartao compra = invocation.getArgument(0);
                    ReflectionTestUtils.setField(compra, "id", 30L);
                    return compra;
                });
        when(faturaService.obterOuCriar(
                eq(cartao),
                any(LocalDate.class),
                any(LocalDate.class)
        )).thenAnswer(invocation -> criarFatura(invocation.getArgument(2)));
        when(parcelaRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.cadastrar("sara@email.com", dto);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ParcelaCartao>> captor =
                ArgumentCaptor.forClass(List.class);
        verify(parcelaRepository).saveAll(captor.capture());

        List<ParcelaCartao> parcelas = captor.getValue();
        assertEquals(3, parcelas.size());
        assertEquals(new BigDecimal("33.34"), parcelas.get(0).getValor());
        assertEquals(new BigDecimal("33.33"), parcelas.get(1).getValor());
        assertEquals(new BigDecimal("33.33"), parcelas.get(2).getValor());
        assertEquals(
                new BigDecimal("100.00"),
                parcelas.stream()
                        .map(ParcelaCartao::getValor)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
        );
        assertEquals(
                List.of(
                        LocalDate.of(2026, 1, 20),
                        LocalDate.of(2026, 2, 20),
                        LocalDate.of(2026, 3, 20)
                ),
                parcelas.stream()
                        .map(ParcelaCartao::getDataVencimento)
                        .toList()
        );
        verify(orcamentoService).avaliar(
                1L,
                CategoriaFinanceira.EDUCACAO,
                YearMonth.of(2026, 1)
        );
        verify(orcamentoService).avaliar(
                1L,
                CategoriaFinanceira.EDUCACAO,
                YearMonth.of(2026, 2)
        );
        verify(orcamentoService).avaliar(
                1L,
                CategoriaFinanceira.EDUCACAO,
                YearMonth.of(2026, 3)
        );
    }

    @Test
    void deveRejeitarCompraAcimaDoLimiteDisponivel() {
        CompraCartaoCadastroDTO dto = criarDto(
                new BigDecimal("100.01"),
                1
        );

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(cartaoService.buscarAtivoParaAtualizacao(1L, 10L))
                .thenReturn(cartao);
        when(cartaoService.calcularLimiteUtilizado(10L))
                .thenReturn(new BigDecimal("900.00"));

        assertThrows(
                LimiteCartaoExcedidoException.class,
                () -> service.cadastrar("sara@email.com", dto)
        );

        verify(compraRepository, never()).save(any());
        verifyNoInteractions(faturaService);
    }

    @Test
    void deveBloquearCancelamentoQuandoHaParcelaPaga() {
        CompraCartao compra = new CompraCartao();
        ReflectionTestUtils.setField(compra, "id", 30L);
        compra.setCartao(cartao);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(compraRepository.findByIdAndCartaoUsuarioId(30L, 1L))
                .thenReturn(Optional.of(compra));
        when(parcelaRepository.existsByCompraIdAndStatus(
                30L,
                StatusParcelaCartao.PAGA
        )).thenReturn(true);

        assertThrows(
                CompraComParcelaPagaException.class,
                () -> service.cancelar("sara@email.com", 30L)
        );

        verify(parcelaRepository, never())
                .findByCompraIdOrderByNumeroParcela(anyLong());
        verify(compraRepository, never()).save(any());
    }

    private CompraCartaoCadastroDTO criarDto(
            BigDecimal valor,
            int parcelas
    ) {
        CompraCartaoCadastroDTO dto = new CompraCartaoCadastroDTO();
        dto.setCartaoId(10L);
        dto.setDescricao("Notebook");
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setValorTotal(valor);
        dto.setDataCompra(LocalDate.of(2026, 1, 8));
        dto.setQuantidadeParcelas(parcelas);
        return dto;
    }

    private FaturaCartao criarFatura(LocalDate vencimento) {
        FaturaCartao fatura = new FaturaCartao();
        ReflectionTestUtils.setField(
                fatura,
                "id",
                (long) vencimento.getMonthValue()
        );
        fatura.setCartao(cartao);
        fatura.setAno(vencimento.getYear());
        fatura.setMes(vencimento.getMonthValue());
        fatura.setDataVencimento(vencimento);
        return fatura;
    }
}
