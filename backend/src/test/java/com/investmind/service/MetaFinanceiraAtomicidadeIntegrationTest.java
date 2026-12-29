package com.investmind.service;

import com.investmind.dto.MetaFinanceiraCadastroDTO;
import com.investmind.dto.MetaFinanceiraResponseDTO;
import com.investmind.entity.MetaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoNotificacao;
import com.investmind.repository.MetaFinanceiraRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// Sem transação externa: cada consulta posterior observa o estado persistido.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-meta-atomicidade;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MetaFinanceiraAtomicidadeIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private MetaFinanceiraRepository metaRepository;
    @Autowired private MetaFinanceiraService metaService;

    @MockitoBean private NotificacaoService notificacaoService;

    @Test
    void falhaNoAvisoDeConclusaoReverteCriacaoDaMeta() {
        Usuario titular = usuario("meta-criacao-rollback@email.test");
        MetaFinanceiraCadastroDTO dto = pedido("100.00");

        doAnswer(invocation -> {
                    MetaFinanceira gravada = metaRepository
                            .findByUsuarioIdOrderByDataLimiteAsc(titular.getId())
                            .getFirst();
                    assertEquals(new BigDecimal("100.00"), gravada.getValorAtual());
                    assertTrue(gravada.getConcluida());
                    throw new IllegalStateException("Falha sintética no aviso da meta nova");
                })
                .doNothing()
                .when(notificacaoService)
                .criarSeNaoExistir(any(Usuario.class), anyString(), anyString(),
                        eq(TipoNotificacao.META), anyString());

        assertEquals("Falha sintética no aviso da meta nova",
                assertThrows(IllegalStateException.class,
                        () -> metaService.cadastrar(titular.getEmail(), dto))
                        .getMessage());

        assertTrue(metaRepository.findByUsuarioIdOrderByDataLimiteAsc(
                titular.getId()).isEmpty());

        // Pedido explícito só após confirmar que não ficou meta no H2.
        MetaFinanceiraResponseDTO confirmada = metaService.cadastrar(
                titular.getEmail(), dto);
        assertTrue(confirmada.getConcluida());
        assertEquals(new BigDecimal("100.00"), confirmada.getValorAtual());
        assertEquals(1, metaRepository.findByUsuarioIdOrderByDataLimiteAsc(
                titular.getId()).size());
        verify(notificacaoService, times(2)).criarSeNaoExistir(
                any(Usuario.class), anyString(), anyString(),
                eq(TipoNotificacao.META), anyString());
    }

    @Test
    void falhaNoAvisoDeConclusaoReverteAtualizacaoDoValor() {
        Usuario titular = usuario("meta-atualizacao-rollback@email.test");
        MetaFinanceiraResponseDTO inicial = metaService.cadastrar(
                titular.getEmail(), pedido("20.00"));
        assertFalse(inicial.getConcluida());
        assertEquals(new BigDecimal("20.00"), inicial.getValorAtual());

        doAnswer(invocation -> {
                    MetaFinanceira emAtualizacao = metaRepository
                            .findByIdAndUsuarioId(inicial.getId(), titular.getId())
                            .orElseThrow();
                    assertEquals(new BigDecimal("100.00"), emAtualizacao.getValorAtual());
                    assertTrue(emAtualizacao.getConcluida());
                    throw new IllegalStateException("Falha sintética no aviso de atualização");
                })
                .doNothing()
                .when(notificacaoService)
                .criarSeNaoExistir(any(Usuario.class), anyString(), anyString(),
                        eq(TipoNotificacao.META), anyString());

        assertEquals("Falha sintética no aviso de atualização",
                assertThrows(IllegalStateException.class,
                        () -> metaService.atualizarValor(titular.getEmail(), inicial.getId(),
                                new BigDecimal("100.00")))
                        .getMessage());

        MetaFinanceira preservada = metaRepository
                .findByIdAndUsuarioId(inicial.getId(), titular.getId()).orElseThrow();
        assertEquals(new BigDecimal("20.00"), preservada.getValorAtual());
        assertFalse(preservada.getConcluida());
        assertEquals(1, metaRepository.findByUsuarioIdOrderByDataLimiteAsc(
                titular.getId()).size());

        // Nova atualização explícita somente depois de conferir o valor anterior.
        MetaFinanceiraResponseDTO confirmada = metaService.atualizarValor(
                titular.getEmail(), inicial.getId(), new BigDecimal("100.00"));
        assertEquals(inicial.getId(), confirmada.getId());
        assertEquals(new BigDecimal("100.00"), confirmada.getValorAtual());
        assertTrue(confirmada.getConcluida());
        assertEquals(1, metaRepository.findByUsuarioIdOrderByDataLimiteAsc(
                titular.getId()).size());
        verify(notificacaoService, times(2)).criarSeNaoExistir(
                any(Usuario.class), anyString(), anyString(),
                eq(TipoNotificacao.META), anyString());
    }

    private Usuario usuario(String email) {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail(email);
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private MetaFinanceiraCadastroDTO pedido(String valorAtual) {
        MetaFinanceiraCadastroDTO dto = new MetaFinanceiraCadastroDTO();
        dto.setNome("Meta sintética");
        dto.setValorAlvo(new BigDecimal("100.00"));
        dto.setValorAtual(new BigDecimal(valorAtual));
        dto.setDataLimite(LocalDate.now().plusDays(90));
        return dto;
    }
}
