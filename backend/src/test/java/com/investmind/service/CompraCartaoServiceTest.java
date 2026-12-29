package com.investmind.service;

import com.investmind.dto.CompraCartaoCadastroDTO;
import com.investmind.dto.CompraCartaoResponseDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.CompraCartao;
import com.investmind.entity.FaturaCartao;
import com.investmind.entity.ParcelaCartao;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusCompraCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.exception.CompraCartaoInconsistenteException;
import com.investmind.exception.CompraComParcelaPagaException;
import com.investmind.exception.LimiteCartaoExcedidoException;
import com.investmind.repository.CompraCartaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    @Test
    void deveCancelarCompraComTodasAsParcelasPendentes() {
        CompraCartao compra = compra(30L, "Notebook");
        compra.setQuantidadeParcelas(2);
        List<ParcelaCartao> parcelas = parcelasPendentes(compra);
        prepararCancelamento(compra, parcelas);

        service.cancelar("sara@email.com", 30L);

        assertEquals(StatusCompraCartao.CANCELADA, compra.getStatus());
        assertNotNull(compra.getDataCancelamento());
        assertEquals(List.of(StatusParcelaCartao.CANCELADA,
                        StatusParcelaCartao.CANCELADA),
                parcelas.stream().map(ParcelaCartao::getStatus).toList());
        verify(parcelaRepository).saveAll(parcelas);
        verify(compraRepository).save(compra);
    }

    @ParameterizedTest
    @EnumSource(DesvioCompra.class)
    void deveRecusarCancelamentoComParcelasInconsistentes(DesvioCompra desvio) {
        CompraCartao compra = compra(30L, "Notebook");
        compra.setQuantidadeParcelas(2);
        List<ParcelaCartao> parcelas = parcelasPendentes(compra);
        switch (desvio) {
            case AUSENTE -> parcelas.remove(1);
            case VALOR -> parcelas.get(1).setValor(new BigDecimal("49.99"));
            case CANCELADA -> parcelas.get(1).cancelar();
            case NUMERO -> parcelas.get(1).setNumeroParcela(3);
            case TOTAL -> parcelas.get(1).setTotalParcelas(3);
            case CARTAO -> parcelas.get(1).setCartao(outroCartao());
            case FATURA_CARTAO -> parcelas.get(1).getFatura().setCartao(outroCartao());
            case FATURA_PAGA -> parcelas.get(1).getFatura().marcarPaga();
        }
        prepararCancelamento(compra, parcelas);
        List<StatusParcelaCartao> statusAntes = parcelas.stream()
                .map(ParcelaCartao::getStatus).toList();

        assertThrows(CompraCartaoInconsistenteException.class,
                () -> service.cancelar("sara@email.com", 30L));

        assertEquals(StatusCompraCartao.ATIVA, compra.getStatus());
        assertNull(compra.getDataCancelamento());
        assertEquals(statusAntes, parcelas.stream()
                .map(ParcelaCartao::getStatus).toList());
        verify(parcelaRepository, never()).saveAll(any());
        verify(compraRepository, never()).save(any());
    }

    @Test
    void deveRecusarParcelaPagaMesmoSeConsultaPreviaNaoEncontrar() {
        CompraCartao compra = compra(30L, "Notebook");
        compra.setQuantidadeParcelas(2);
        List<ParcelaCartao> parcelas = parcelasPendentes(compra);
        parcelas.get(1).marcarPaga();
        prepararCancelamento(compra, parcelas);

        assertThrows(CompraComParcelaPagaException.class,
                () -> service.cancelar("sara@email.com", 30L));

        assertEquals(StatusCompraCartao.ATIVA, compra.getStatus());
        assertEquals(StatusParcelaCartao.PENDENTE, parcelas.get(0).getStatus());
        assertEquals(StatusParcelaCartao.PAGA, parcelas.get(1).getStatus());
        verify(parcelaRepository, never()).saveAll(any());
        verify(compraRepository, never()).save(any());
    }

    @Test
    void deveCarregarParcelasDeTodasAsComprasEmUmaConsulta() {
        CompraCartao primeira = compra(30L, "Notebook");
        CompraCartao segunda = compra(31L, "Curso");
        ParcelaCartao parcela = new ParcelaCartao();
        parcela.setCompra(primeira);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(cartaoService.buscarAtivo(1L, 10L)).thenReturn(cartao);
        when(compraRepository.findByCartaoIdAndStatusNotOrderByDataCompraDesc(
                10L,
                com.investmind.enums.StatusCompraCartao.CANCELADA
        )).thenReturn(List.of(primeira, segunda));
        when(parcelaRepository.buscarPorCompras(List.of(30L, 31L)))
                .thenReturn(List.of(parcela));

        List<CompraCartaoResponseDTO> resposta = service.listar(
                "sara@email.com",
                10L
        );

        assertEquals(2, resposta.size());
        verify(parcelaRepository, times(1))
                .buscarPorCompras(List.of(30L, 31L));
        verify(parcelaRepository, never())
                .findByCompraIdOrderByNumeroParcela(anyLong());
    }

    @Test
    void devePaginarGlobalmenteAntesDeCarregarParcelasSemRestringirCartaoAtivo() {
        CompraCartao primeira = compra(31L, "Curso");
        CompraCartao segunda = compra(30L, "Notebook");
        ParcelaCartao parcela = new ParcelaCartao();
        parcela.setCompra(primeira);
        var pagina = PageRequest.of(1, 2);
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(compraRepository
                .findByCartaoUsuarioIdAndStatusNotOrderByDataCompraDescIdDesc(
                        1L, StatusCompraCartao.CANCELADA, pagina
                )).thenReturn(new SliceImpl<>(
                        List.of(primeira, segunda), pagina, true
                ));
        when(parcelaRepository.buscarPorCompras(List.of(31L, 30L)))
                .thenReturn(List.of(parcela));

        Slice<CompraCartaoResponseDTO> resposta = service.listarDoUsuario(
                "sara@email.com", pagina
        );

        assertEquals(List.of(31L, 30L), resposta.getContent().stream()
                .map(CompraCartaoResponseDTO::id).toList());
        assertEquals(1, resposta.getNumber());
        assertEquals(2, resposta.getSize());
        assertEquals(true, resposta.hasNext());
        verify(parcelaRepository).buscarPorCompras(List.of(31L, 30L));
        verifyNoInteractions(cartaoService);
        verify(parcelaRepository, never())
                .findByCompraIdOrderByNumeroParcela(anyLong());
    }

    @Test
    void paginaGlobalVaziaNaoConsultaParcelasNemOutrosCartoes() {
        var pagina = PageRequest.of(2, 25);
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(compraRepository
                .findByCartaoUsuarioIdAndStatusNotOrderByDataCompraDescIdDesc(
                        1L, StatusCompraCartao.CANCELADA, pagina
                )).thenReturn(new SliceImpl<>(List.of(), pagina, false));

        assertEquals(List.of(), service.listarDoUsuario(
                "sara@email.com", pagina
        ).getContent());
        verifyNoInteractions(parcelaRepository, cartaoService);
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

    private CompraCartao compra(Long id, String descricao) {
        CompraCartao compra = new CompraCartao();
        ReflectionTestUtils.setField(compra, "id", id);
        compra.setCartao(cartao);
        compra.setDescricao(descricao);
        compra.setCategoria(CategoriaFinanceira.EDUCACAO);
        compra.setValorTotal(new BigDecimal("100.00"));
        compra.setDataCompra(LocalDate.of(2026, 1, 8));
        compra.setQuantidadeParcelas(1);
        return compra;
    }

    private List<ParcelaCartao> parcelasPendentes(CompraCartao compra) {
        List<ParcelaCartao> parcelas = new ArrayList<>();
        for (int numero = 1; numero <= 2; numero++) {
            ParcelaCartao parcela = new ParcelaCartao();
            parcela.setCompra(compra);
            parcela.setCartao(cartao);
            parcela.setFatura(criarFatura(LocalDate.of(2026, numero, 20)));
            parcela.setNumeroParcela(numero);
            parcela.setTotalParcelas(2);
            parcela.setValor(new BigDecimal("50.00"));
            parcela.setDataVencimento(LocalDate.of(2026, numero, 20));
            parcelas.add(parcela);
        }
        return parcelas;
    }

    private CartaoCredito outroCartao() {
        CartaoCredito outro = new CartaoCredito();
        ReflectionTestUtils.setField(outro, "id", 11L);
        outro.setUsuario(usuario);
        return outro;
    }

    private void prepararCancelamento(
            CompraCartao compra, List<ParcelaCartao> parcelas
    ) {
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(compraRepository.findByIdAndCartaoUsuarioId(30L, 1L))
                .thenReturn(Optional.of(compra));
        when(parcelaRepository.findByCompraIdOrderByNumeroParcela(30L))
                .thenReturn(parcelas);
    }

    private enum DesvioCompra {
        AUSENTE, VALOR, CANCELADA, NUMERO, TOTAL, CARTAO, FATURA_CARTAO, FATURA_PAGA
    }
}
