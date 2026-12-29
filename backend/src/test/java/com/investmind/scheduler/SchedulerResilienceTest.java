package com.investmind.scheduler;

import com.investmind.entity.MetaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.repository.MetaFinanceiraRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.service.FaturaCartaoService;
import com.investmind.service.MetaAutomacaoService;
import com.investmind.service.OrcamentoMensalService;
import com.investmind.service.RecorrenciaFinanceiraService;
import com.investmind.service.RegraCarteiraService;
import com.investmind.service.SnapshotCarteiraService;
import org.springframework.data.domain.Pageable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SchedulerResilienceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RegraCarteiraService regraCarteiraService;

    @Mock
    private SnapshotCarteiraService snapshotCarteiraService;

    @Mock
    private MetaFinanceiraRepository metaRepository;

    @Mock
    private MetaAutomacaoService metaAutomacaoService;

    @Mock
    private RecorrenciaFinanceiraService recorrenciaService;

    @Mock
    private FaturaCartaoService faturaService;

    @Mock
    private OrcamentoMensalService orcamentoService;

    @Test
    void carteiraDeveContinuarAposFalhaDeUmUsuario() {
        Usuario primeiro = usuario(1L, true);
        Usuario segundo = usuario(2L, true);
        Usuario inativo = usuario(3L, false);
        when(usuarioRepository.buscarAtivosAposId(eq(0L), any(Pageable.class))).thenReturn(
                List.of(primeiro, segundo, inativo)
        );
        doThrow(new IllegalStateException("falha simulada"))
                .when(regraCarteiraService)
                .analisarCarteira(primeiro);

        CarteiraScheduler scheduler = new CarteiraScheduler(
                usuarioRepository,
                regraCarteiraService
        );

        assertDoesNotThrow(scheduler::analisarCarteiras);
        verify(regraCarteiraService).analisarCarteira(primeiro);
        verify(regraCarteiraService).analisarCarteira(segundo);
        verify(regraCarteiraService, never()).analisarCarteira(inativo);
    }

    @Test
    void snapshotDeveContinuarAposFalhaDeUmUsuario() {
        Usuario primeiro = usuario(1L, true);
        Usuario segundo = usuario(2L, true);
        when(usuarioRepository.buscarAtivosAposId(eq(0L), any(Pageable.class))).thenReturn(
                List.of(primeiro, segundo)
        );
        doThrow(new IllegalStateException("falha simulada"))
                .when(snapshotCarteiraService)
                .gerarSnapshot(primeiro);

        SnapshotCarteiraScheduler scheduler =
                new SnapshotCarteiraScheduler(
                        usuarioRepository,
                        snapshotCarteiraService
                );

        assertDoesNotThrow(scheduler::gerarSnapshots);
        verify(snapshotCarteiraService).gerarSnapshot(primeiro);
        verify(snapshotCarteiraService).gerarSnapshot(segundo);
    }

    @Test
    void metasDevemContinuarAposFalhaDeUmaMeta() {
        MetaFinanceira primeira = meta(10L, usuario(1L, true));
        MetaFinanceira segunda = meta(20L, usuario(2L, true));
        when(metaRepository.buscarPendentesDeUsuariosAtivosAposId(
                eq(0L),
                any(Pageable.class)
        )).thenReturn(
                List.of(primeira, segunda)
        );
        doThrow(new IllegalStateException("falha simulada"))
                .when(metaAutomacaoService)
                .analisarMeta(primeira);

        MetaFinanceiraScheduler scheduler = new MetaFinanceiraScheduler(
                metaRepository,
                metaAutomacaoService
        );

        assertDoesNotThrow(scheduler::verificarMetas);
        verify(metaAutomacaoService).analisarMeta(primeira);
        verify(metaAutomacaoService).analisarMeta(segunda);
    }

    @Test
    void recorrenciasDevemRegistrarFalhaSemPropagarExcecao() {
        when(recorrenciaService.gerarLotePendenteAte(
                any(LocalDate.class),
                eq(0L),
                eq(50)
        ))
                .thenThrow(new IllegalStateException("falha simulada"));

        RecorrenciaFinanceiraScheduler scheduler =
                new RecorrenciaFinanceiraScheduler(recorrenciaService);

        assertDoesNotThrow(scheduler::gerarLancamentosPendentes);
        verify(recorrenciaService).gerarLotePendenteAte(
                any(LocalDate.class),
                eq(0L),
                eq(50)
        );
    }

    @Test
    void faturasDevemRegistrarFalhaSemPropagarExcecao() {
        when(faturaService.fecharLotePendente(
                any(LocalDate.class),
                eq(0L),
                eq(50)
        ))
                .thenThrow(new IllegalStateException("falha simulada"));

        FaturaCartaoScheduler scheduler = new FaturaCartaoScheduler(
                faturaService
        );

        assertDoesNotThrow(scheduler::fecharFaturas);
        verify(faturaService).fecharLotePendente(
                any(LocalDate.class),
                eq(0L),
                eq(50)
        );
    }

    @Test
    void orcamentosDevemRegistrarFalhaSemPropagarExcecao() {
        when(orcamentoService.avaliarLoteCompetencia(
                any(YearMonth.class),
                eq(0L),
                eq(50)
        ))
                .thenThrow(new IllegalStateException("falha simulada"));

        OrcamentoMensalScheduler scheduler = new OrcamentoMensalScheduler(
                orcamentoService
        );

        assertDoesNotThrow(scheduler::avaliarOrcamentosAtuais);
        verify(orcamentoService).avaliarLoteCompetencia(
                any(YearMonth.class),
                eq(0L),
                eq(50)
        );
    }

    @Test
    void carteiraDeveAvancarPorCursorEntreLotes() {
        Usuario primeiro = usuario(1L, true);
        Usuario segundo = usuario(2L, true);
        Usuario terceiro = usuario(3L, true);
        when(usuarioRepository.buscarAtivosAposId(
                eq(0L),
                any(Pageable.class)
        )).thenReturn(List.of(primeiro, segundo));
        when(usuarioRepository.buscarAtivosAposId(
                eq(2L),
                any(Pageable.class)
        )).thenReturn(List.of(terceiro));

        CarteiraScheduler scheduler = new CarteiraScheduler(
                usuarioRepository,
                regraCarteiraService
        );
        ReflectionTestUtils.setField(scheduler, "tamanhoLote", 2);

        scheduler.analisarCarteiras();

        verify(regraCarteiraService).analisarCarteira(primeiro);
        verify(regraCarteiraService).analisarCarteira(segundo);
        verify(regraCarteiraService).analisarCarteira(terceiro);
        verify(usuarioRepository, times(2)).buscarAtivosAposId(
                anyLong(),
                any(Pageable.class)
        );
    }

    private Usuario usuario(Long id, boolean ativo) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setAtivo(ativo);
        return usuario;
    }

    private MetaFinanceira meta(Long id, Usuario usuario) {
        MetaFinanceira meta = new MetaFinanceira();
        ReflectionTestUtils.setField(meta, "id", id);
        meta.setUsuario(usuario);
        return meta;
    }
}
