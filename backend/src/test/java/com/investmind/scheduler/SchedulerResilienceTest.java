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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
        when(usuarioRepository.findAll()).thenReturn(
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
        when(usuarioRepository.findAll()).thenReturn(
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
        MetaFinanceira primeira = meta(usuario(1L, true));
        MetaFinanceira segunda = meta(usuario(2L, true));
        when(metaRepository.buscarPendentesDeUsuariosAtivos()).thenReturn(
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
        when(recorrenciaService.gerarPendentesAte(any(LocalDate.class)))
                .thenThrow(new IllegalStateException("falha simulada"));

        RecorrenciaFinanceiraScheduler scheduler =
                new RecorrenciaFinanceiraScheduler(recorrenciaService);

        assertDoesNotThrow(scheduler::gerarLancamentosPendentes);
        verify(recorrenciaService).gerarPendentesAte(any(LocalDate.class));
    }

    @Test
    void faturasDevemRegistrarFalhaSemPropagarExcecao() {
        when(faturaService.fecharPendentes(any(LocalDate.class)))
                .thenThrow(new IllegalStateException("falha simulada"));

        FaturaCartaoScheduler scheduler = new FaturaCartaoScheduler(
                faturaService
        );

        assertDoesNotThrow(scheduler::fecharFaturas);
        verify(faturaService).fecharPendentes(any(LocalDate.class));
    }

    @Test
    void orcamentosDevemRegistrarFalhaSemPropagarExcecao() {
        when(orcamentoService.avaliarCompetencia(any(YearMonth.class)))
                .thenThrow(new IllegalStateException("falha simulada"));

        OrcamentoMensalScheduler scheduler = new OrcamentoMensalScheduler(
                orcamentoService
        );

        assertDoesNotThrow(scheduler::avaliarOrcamentosAtuais);
        verify(orcamentoService).avaliarCompetencia(any(YearMonth.class));
    }

    private Usuario usuario(Long id, boolean ativo) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setAtivo(ativo);
        return usuario;
    }

    private MetaFinanceira meta(Usuario usuario) {
        MetaFinanceira meta = new MetaFinanceira();
        meta.setUsuario(usuario);
        return meta;
    }
}
