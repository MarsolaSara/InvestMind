package com.investmind.service;

import com.investmind.dto.OrcamentoMensalCadastroDTO;
import com.investmind.dto.OrcamentoMensalResponseDTO;
import com.investmind.entity.OrcamentoMensal;
import com.investmind.entity.Usuario;
import com.investmind.enums.*;
import com.investmind.exception.CategoriaIncompativelException;
import com.investmind.exception.OrcamentoMensalJaExisteException;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.OrcamentoMensalRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.repository.projection.ConsumoCategoriaUsuarioProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrcamentoMensalServiceTest {

    @Mock
    private OrcamentoMensalRepository orcamentoRepository;

    @Mock
    private LancamentoFinanceiroRepository lancamentoRepository;

    @Mock
    private ParcelaCartaoRepository parcelaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private NotificacaoService notificacaoService;

    private OrcamentoMensalService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        service = new OrcamentoMensalService(
                orcamentoRepository,
                lancamentoRepository,
                parcelaRepository,
                usuarioRepository,
                notificacaoService
        );

        usuario = new Usuario();
        usuario.setId(1L);
    }

    @Test
    void deveSomarLancamentosEParcelasEAlertarEmOitentaPorCento() {
        OrcamentoMensalCadastroDTO dto = criarDto(
                CategoriaFinanceira.MERCADO,
                new BigDecimal("1000.00")
        );
        prepararCadastro(dto);
        when(lancamentoRepository.somarPorUsuarioCategoriaTipoEPeriodo(
                1L,
                CategoriaFinanceira.MERCADO,
                TipoLancamento.DESPESA,
                StatusLancamento.EFETIVADO,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31)
        )).thenReturn(new BigDecimal("500.00"));
        when(parcelaRepository.somarPorUsuarioCategoriaEVencimento(
                1L,
                CategoriaFinanceira.MERCADO,
                StatusParcelaCartao.CANCELADA,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31)
        )).thenReturn(new BigDecimal("300.00"));

        OrcamentoMensalResponseDTO resposta = service.cadastrar(
                "sara@email.com",
                dto
        );

        assertEquals(new BigDecimal("800.00"), resposta.valorConsumido());
        assertEquals(new BigDecimal("200.00"), resposta.valorDisponivel());
        assertEquals(new BigDecimal("80.00"), resposta.percentualConsumido());
        assertEquals(StatusOrcamentoMensal.ALERTA, resposta.status());
        verify(notificacaoService).criarSeNaoExistir(
                eq(usuario),
                contains("próximo do limite"),
                contains("80.00%"),
                eq(TipoNotificacao.ALERTA),
                eq("ORCAMENTO:10:80")
        );
    }

    @Test
    void deveAlertarSomenteNivelExcedidoAoUltrapassarLimiteDiretamente() {
        OrcamentoMensalCadastroDTO dto = criarDto(
                CategoriaFinanceira.LAZER,
                new BigDecimal("500.00")
        );
        prepararCadastro(dto);
        when(lancamentoRepository.somarPorUsuarioCategoriaTipoEPeriodo(
                anyLong(),
                any(),
                any(),
                any(),
                any(),
                any()
        )).thenReturn(new BigDecimal("550.00"));
        when(parcelaRepository.somarPorUsuarioCategoriaEVencimento(
                anyLong(),
                any(),
                any(),
                any(),
                any()
        )).thenReturn(BigDecimal.ZERO);

        OrcamentoMensalResponseDTO resposta = service.cadastrar(
                "sara@email.com",
                dto
        );

        assertEquals(StatusOrcamentoMensal.EXCEDIDO, resposta.status());
        assertEquals(new BigDecimal("-50.00"), resposta.valorDisponivel());
        verify(notificacaoService).criarSeNaoExistir(
                eq(usuario),
                contains("excedido"),
                contains("550.00"),
                eq(TipoNotificacao.RISCO),
                eq("ORCAMENTO:10:100")
        );
        verify(notificacaoService, never()).criarSeNaoExistir(
                any(), anyString(), anyString(), any(), eq("ORCAMENTO:10:80")
        );
    }

    @Test
    void deveRejeitarCategoriaDeReceita() {
        OrcamentoMensalCadastroDTO dto = criarDto(
                CategoriaFinanceira.SALARIO,
                new BigDecimal("1000.00")
        );

        assertThrows(
                CategoriaIncompativelException.class,
                () -> service.cadastrar("sara@email.com", dto)
        );

        verifyNoInteractions(usuarioRepository);
        verifyNoInteractions(orcamentoRepository);
    }

    @Test
    void deveRejeitarOrcamentoAtivoDuplicado() {
        OrcamentoMensalCadastroDTO dto = criarDto(
                CategoriaFinanceira.MORADIA,
                new BigDecimal("2000.00")
        );
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(orcamentoRepository
                .existsByUsuarioIdAndCategoriaAndAnoAndMesAndAtivoTrue(
                        1L,
                        CategoriaFinanceira.MORADIA,
                        2026,
                        1
                )).thenReturn(true);

        assertThrows(
                OrcamentoMensalJaExisteException.class,
                () -> service.cadastrar("sara@email.com", dto)
        );

        verify(orcamentoRepository, never()).save(any());
        verifyNoInteractions(lancamentoRepository);
        verifyNoInteractions(parcelaRepository);
    }

    @Test
    void deveCalcularConsumosDaListaComDuasConsultasAgregadas() {
        OrcamentoMensal mercado = orcamento(
                10L,
                CategoriaFinanceira.MERCADO,
                "1000.00"
        );
        OrcamentoMensal lazer = orcamento(
                11L,
                CategoriaFinanceira.LAZER,
                "500.00"
        );
        ConsumoCategoriaUsuarioProjection lancamentos = consumo(
                CategoriaFinanceira.MERCADO,
                "300.00"
        );
        ConsumoCategoriaUsuarioProjection parcelas = consumo(
                CategoriaFinanceira.MERCADO,
                "200.00"
        );

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(orcamentoRepository
                .findByUsuarioIdAndAnoAndMesAndAtivoTrueOrderByCategoriaAsc(
                        1L,
                        2026,
                        1
                )).thenReturn(List.of(mercado, lazer));
        when(lancamentoRepository.resumirDespesasPorUsuariosECategorias(
                List.of(1L),
                TipoLancamento.DESPESA,
                StatusLancamento.EFETIVADO,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31)
        )).thenReturn(List.of(lancamentos));
        when(parcelaRepository.resumirPorUsuariosCategoriasEVencimento(
                List.of(1L),
                StatusParcelaCartao.CANCELADA,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31)
        )).thenReturn(List.of(parcelas));

        List<OrcamentoMensalResponseDTO> resposta = service.listar(
                "sara@email.com",
                2026,
                1
        );

        assertEquals(new BigDecimal("500.00"), resposta.get(0).valorConsumido());
        assertEquals(new BigDecimal("0.00"), resposta.get(1).valorConsumido());
        verify(lancamentoRepository, times(1))
                .resumirDespesasPorUsuariosECategorias(
                        anyCollection(),
                        any(),
                        any(),
                        any(),
                        any()
                );
        verify(parcelaRepository, times(1))
                .resumirPorUsuariosCategoriasEVencimento(
                        anyCollection(),
                        any(),
                        any(),
                        any()
                );
        verify(lancamentoRepository, never())
                .somarPorUsuarioCategoriaTipoEPeriodo(
                        anyLong(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any()
                );
    }

    private OrcamentoMensalCadastroDTO criarDto(
            CategoriaFinanceira categoria,
            BigDecimal limite
    ) {
        OrcamentoMensalCadastroDTO dto = new OrcamentoMensalCadastroDTO();
        dto.setCategoria(categoria);
        dto.setAno(2026);
        dto.setMes(1);
        dto.setValorLimite(limite);
        return dto;
    }

    private void prepararCadastro(OrcamentoMensalCadastroDTO dto) {
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(orcamentoRepository
                .existsByUsuarioIdAndCategoriaAndAnoAndMesAndAtivoTrue(
                        1L,
                        dto.getCategoria(),
                        2026,
                        1
                )).thenReturn(false);
        when(orcamentoRepository.save(any(OrcamentoMensal.class)))
                .thenAnswer(invocation -> {
                    OrcamentoMensal orcamento = invocation.getArgument(0);
                    ReflectionTestUtils.setField(orcamento, "id", 10L);
                    return orcamento;
                });
    }

    private OrcamentoMensal orcamento(
            Long id,
            CategoriaFinanceira categoria,
            String limite
    ) {
        OrcamentoMensal orcamento = new OrcamentoMensal();
        ReflectionTestUtils.setField(orcamento, "id", id);
        orcamento.setUsuario(usuario);
        orcamento.setCategoria(categoria);
        orcamento.setAno(2026);
        orcamento.setMes(1);
        orcamento.setValorLimite(new BigDecimal(limite));
        return orcamento;
    }

    private ConsumoCategoriaUsuarioProjection consumo(
            CategoriaFinanceira categoria,
            String valor
    ) {
        ConsumoCategoriaUsuarioProjection consumo =
                mock(ConsumoCategoriaUsuarioProjection.class);
        when(consumo.getUsuarioId()).thenReturn(1L);
        when(consumo.getCategoria()).thenReturn(categoria);
        when(consumo.getValor()).thenReturn(new BigDecimal(valor));
        return consumo;
    }
}
