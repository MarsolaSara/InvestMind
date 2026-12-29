package com.investmind.service;

import com.investmind.entity.MetaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoNotificacao;
import com.investmind.repository.MetaFinanceiraRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.scheduler.MetaFinanceiraScheduler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// O job é chamado de fora de qualquer transação e o H2 tem URL exclusiva.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-meta-job-atomicidade;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MetaAutomacaoAtomicidadeIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private MetaFinanceiraRepository metaRepository;
    @Autowired private MetaFinanceiraScheduler scheduler;

    @MockitoBean private NotificacaoService notificacaoService;

    @Test
    void avisoFalhoNaoRemoveMetaDaProximaExecucaoDoJob() {
        Usuario titular = usuario();
        // Estado histórico sintético: valores atingiram o alvo, mas a conclusão
        // ainda não foi analisada. O endpoint de criação não produz esse estado.
        MetaFinanceira primeira = meta(titular, "Primeira meta sintética");
        MetaFinanceira segunda = meta(titular, "Segunda meta sintética");
        assertEquals(2L, metaRepository.countByUsuarioIdAndConcluidaFalse(
                titular.getId()));

        doAnswer(invocation -> {
                    assertEquals("META_CONCLUIDA_" + primeira.getId(),
                            invocation.getArgument(4));
                    assertTrue(metaRepository.findByIdAndUsuarioId(
                            primeira.getId(), titular.getId())
                            .orElseThrow().getConcluida());
                    throw new IllegalStateException("Falha sintética no primeiro aviso");
                })
                .doNothing()
                .when(notificacaoService)
                .criarSeNaoExistir(any(Usuario.class), anyString(), anyString(),
                        eq(TipoNotificacao.META), anyString());

        // O scheduler captura a falha por meta e prossegue com a seguinte.
        scheduler.verificarMetas();

        assertFalse(metaRepository.findByIdAndUsuarioId(primeira.getId(),
                titular.getId()).orElseThrow().getConcluida());
        assertTrue(metaRepository.findByIdAndUsuarioId(segunda.getId(),
                titular.getId()).orElseThrow().getConcluida());
        assertEquals(1L, metaRepository.countByUsuarioIdAndConcluidaFalse(
                titular.getId()));
        assertEquals(1L, metaRepository.countByUsuarioIdAndConcluidaTrue(
                titular.getId()));
        assertEquals(primeira.getId(), metaRepository
                .buscarPendentesDeUsuariosAtivosAposId(0L, PageRequest.of(0, 5))
                .getFirst().getId());

        // Nova execução explícita somente após confirmar a pendência no H2.
        scheduler.verificarMetas();

        assertTrue(metaRepository.findByIdAndUsuarioId(primeira.getId(),
                titular.getId()).orElseThrow().getConcluida());
        assertEquals(0L, metaRepository.countByUsuarioIdAndConcluidaFalse(
                titular.getId()));
        assertEquals(2L, metaRepository.countByUsuarioIdAndConcluidaTrue(
                titular.getId()));
        verify(notificacaoService, times(2)).criarSeNaoExistir(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.META),
                eq("META_CONCLUIDA_" + primeira.getId()));
        verify(notificacaoService, times(1)).criarSeNaoExistir(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.META),
                eq("META_CONCLUIDA_" + segunda.getId()));
    }

    private Usuario usuario() {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail("meta-job-rollback@email.test");
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private MetaFinanceira meta(Usuario titular, String nome) {
        MetaFinanceira meta = new MetaFinanceira();
        meta.setUsuario(titular);
        meta.setNome(nome);
        meta.setValorAlvo(new BigDecimal("100.00"));
        meta.setValorAtual(new BigDecimal("100.00"));
        meta.setDataLimite(LocalDate.now().plusDays(90));
        meta.setConcluida(false);
        return metaRepository.saveAndFlush(meta);
    }
}
