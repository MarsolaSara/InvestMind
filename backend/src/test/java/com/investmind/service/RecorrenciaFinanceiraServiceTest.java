package com.investmind.service;

import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.RecorrenciaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.TipoLancamento;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.RecorrenciaFinanceiraRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecorrenciaFinanceiraServiceTest {

    @Mock
    private RecorrenciaFinanceiraRepository recorrenciaRepository;

    @Mock
    private LancamentoFinanceiroRepository lancamentoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ContaFinanceiraService contaService;

    @Mock
    private OrcamentoMensalService orcamentoService;

    private RecorrenciaFinanceiraService service;

    @BeforeEach
    void setUp() {
        service = new RecorrenciaFinanceiraService(
                recorrenciaRepository,
                lancamentoRepository,
                usuarioRepository,
                contaService,
                orcamentoService
        );
    }

    @Test
    void deveAjustarDia31ParaUltimoDiaDoMes() {
        LocalDate primeira = service.calcularPrimeiraData(
                LocalDate.of(2026, 2, 1),
                31,
                LocalDate.of(2026, 2, 1)
        );

        assertEquals(LocalDate.of(2026, 2, 28), primeira);
    }

    @Test
    void deveMoverParaMesSeguinteQuandoDiaAtualJaPassou() {
        LocalDate primeira = service.calcularPrimeiraData(
                LocalDate.of(2026, 1, 1),
                10,
                LocalDate.of(2026, 1, 20)
        );

        assertEquals(LocalDate.of(2026, 2, 10), primeira);
    }

    @Test
    void deveRecuperarOcorrenciasPendentesSemDuplicar() {
        RecorrenciaFinanceira recorrencia = criarRecorrencia(
                LocalDate.of(2026, 1, 31),
                31
        );

        when(recorrenciaRepository.buscarPendentesParaAtualizacao(
                LocalDate.of(2026, 3, 31)
        )).thenReturn(List.of(recorrencia));
        when(lancamentoRepository.existsByOrigemAndReferenciaExterna(
                eq(OrigemLancamento.RECORRENCIA),
                anyString()
        )).thenReturn(false);
        when(contaService.calcularSaldoAtual(recorrencia.getConta()))
                .thenReturn(new BigDecimal("700.00"));

        int geradas = service.gerarPendentesAte(
                LocalDate.of(2026, 3, 31)
        );

        assertEquals(3, geradas);
        assertEquals(
                LocalDate.of(2026, 4, 30),
                recorrencia.getProximaDataGeracao()
        );

        ArgumentCaptor<LancamentoFinanceiro> captor =
                ArgumentCaptor.forClass(LancamentoFinanceiro.class);
        verify(lancamentoRepository, times(3)).save(captor.capture());

        List<String> referencias = captor.getAllValues()
                .stream()
                .map(LancamentoFinanceiro::getReferenciaExterna)
                .toList();

        assertEquals(List.of(
                "RECORRENCIA:40:2026-01-31",
                "RECORRENCIA:40:2026-02-28",
                "RECORRENCIA:40:2026-03-31"
        ), referencias);
        verify(orcamentoService).avaliar(
                1L,
                CategoriaFinanceira.ASSINATURAS,
                YearMonth.of(2026, 1)
        );
        verify(orcamentoService).avaliar(
                1L,
                CategoriaFinanceira.ASSINATURAS,
                YearMonth.of(2026, 2)
        );
        verify(orcamentoService).avaliar(
                1L,
                CategoriaFinanceira.ASSINATURAS,
                YearMonth.of(2026, 3)
        );
    }

    @Test
    void deveAvancarMesmoQuandoOcorrenciaJaExiste() {
        RecorrenciaFinanceira recorrencia = criarRecorrencia(
                LocalDate.of(2026, 1, 15),
                15
        );

        when(recorrenciaRepository.buscarPendentesParaAtualizacao(
                LocalDate.of(2026, 1, 15)
        )).thenReturn(List.of(recorrencia));
        when(lancamentoRepository.existsByOrigemAndReferenciaExterna(
                OrigemLancamento.RECORRENCIA,
                "RECORRENCIA:40:2026-01-15"
        )).thenReturn(true);

        int geradas = service.gerarPendentesAte(
                LocalDate.of(2026, 1, 15)
        );

        assertEquals(0, geradas);
        assertEquals(
                LocalDate.of(2026, 2, 15),
                recorrencia.getProximaDataGeracao()
        );
        verify(lancamentoRepository).existsByOrigemAndReferenciaExterna(
                OrigemLancamento.RECORRENCIA,
                "RECORRENCIA:40:2026-01-15"
        );
        verify(lancamentoRepository, never()).save(any());
        verify(contaService, never()).calcularSaldoAtual(any());
    }

    @Test
    void deveAvancarSemDuplicarQuandoVinculoEDataJaExistem() {
        LocalDate data = LocalDate.of(2026, 1, 15);
        RecorrenciaFinanceira recorrencia = criarRecorrencia(data, 15);
        when(recorrenciaRepository.buscarPendentesParaAtualizacao(data))
                .thenReturn(List.of(recorrencia));
        when(lancamentoRepository.existsByRecorrenciaIdAndDataLancamento(40L, data))
                .thenReturn(true);

        assertEquals(0, service.gerarPendentesAte(data));

        assertEquals(LocalDate.of(2026, 2, 15),
                recorrencia.getProximaDataGeracao());
        verify(recorrenciaRepository).save(recorrencia);
        verify(lancamentoRepository, never()).existsByOrigemAndReferenciaExterna(
                any(), anyString());
        verify(lancamentoRepository, never()).save(any());
        verifyNoInteractions(orcamentoService, contaService);
    }

    @Test
    void deveDesativarRecorrenciaDeContaInativa() {
        RecorrenciaFinanceira recorrencia = criarRecorrencia(
                LocalDate.of(2026, 1, 15),
                15
        );
        recorrencia.getConta().desativar();

        when(recorrenciaRepository.buscarPendentesParaAtualizacao(
                LocalDate.of(2026, 1, 15)
        )).thenReturn(List.of(recorrencia));

        int geradas = service.gerarPendentesAte(
                LocalDate.of(2026, 1, 15)
        );

        assertEquals(0, geradas);
        assertFalse(recorrencia.getAtiva());
        verify(lancamentoRepository, never()).save(any());
    }

    private RecorrenciaFinanceira criarRecorrencia(
            LocalDate proximaData,
            int diaDoMes
    ) {
        Usuario usuario = new Usuario();
        usuario.setId(1L);

        ContaFinanceira conta = new ContaFinanceira();
        ReflectionTestUtils.setField(conta, "id", 10L);
        conta.setUsuario(usuario);
        conta.setNome("Conta principal");
        conta.setDataSaldoInicial(LocalDate.of(2026, 1, 1));

        RecorrenciaFinanceira recorrencia = new RecorrenciaFinanceira();
        ReflectionTestUtils.setField(recorrencia, "id", 40L);
        recorrencia.setUsuario(usuario);
        recorrencia.setConta(conta);
        recorrencia.setTipo(TipoLancamento.DESPESA);
        recorrencia.setCategoria(CategoriaFinanceira.ASSINATURAS);
        recorrencia.setDescricao("Streaming");
        recorrencia.setValor(new BigDecimal("50.00"));
        recorrencia.setDiaDoMes(diaDoMes);
        recorrencia.setDataInicio(LocalDate.of(2026, 1, 1));
        recorrencia.setProximaDataGeracao(proximaData);
        return recorrencia;
    }
}
