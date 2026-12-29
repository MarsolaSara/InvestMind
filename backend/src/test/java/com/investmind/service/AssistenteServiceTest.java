package com.investmind.service;

import com.investmind.dto.AssistentePerguntaDTO;
import com.investmind.entity.ConsentimentoAssistente;
import com.investmind.entity.Usuario;
import com.investmind.exception.ConsentimentoAssistenteObrigatorioException;
import com.investmind.integration.ai.AssistenteAiProvider;
import com.investmind.integration.ai.AssistenteContextoMinimizado;
import com.investmind.repository.ConsentimentoAssistenteRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.security.AssistentePromptGuard;
import com.investmind.security.AssistenteRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssistenteServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ConsentimentoAssistenteRepository consentimentoRepository;

    @Mock
    private AssistenteContextoService contextoService;

    @Mock
    private AssistenteInsightService insightService;

    @Mock
    private AssistenteAiProvider aiProvider;

    @Mock
    private AssistenteRateLimiter rateLimiter;

    private AssistenteService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        service = new AssistenteService(
                usuarioRepository,
                consentimentoRepository,
                contextoService,
                insightService,
                aiProvider,
                new AssistentePromptGuard(),
                rateLimiter,
                "1.0"
        );
        usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail("sara@email.com");
    }

    @Test
    void deveExigirConsentimentoAntesDeMontarContexto() {
        when(usuarioRepository.findByEmailIgnoreCase("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(consentimentoRepository.findByUsuarioId(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                ConsentimentoAssistenteObrigatorioException.class,
                () -> service.gerarInsights("sara@email.com")
        );
        verifyNoInteractions(contextoService, insightService);
    }

    @Test
    void deveResponderLocalmenteSemEnviarContextoAoProvider() {
        ConsentimentoAssistente consentimento = new ConsentimentoAssistente();
        consentimento.setUsuario(usuario);
        consentimento.aceitar("1.0");
        when(usuarioRepository.findByEmailIgnoreCase("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(consentimentoRepository.findByUsuarioId(1L))
                .thenReturn(Optional.of(consentimento));
        when(aiProvider.disponivel()).thenReturn(false);
        when(rateLimiter.consumir(1L)).thenReturn(
                new AssistenteRateLimiter.RateLimitDecision(
                        true,
                        10,
                        9,
                        3600
                )
        );
        AssistenteContextoMinimizado contexto = contexto();
        when(contextoService.montar("sara@email.com", 1L))
                .thenReturn(contexto);
        when(insightService.responderLocal("Como está meu mês?", contexto))
                .thenReturn("Seu saldo livre é positivo.");

        var resposta = service.responder(
                "sara@email.com",
                new AssistentePerguntaDTO("Como está meu mês?")
        );

        assertEquals("Seu saldo livre é positivo.", resposta.resposta());
        assertEquals("LOCAL", resposta.provedor());
        assertFalse(resposta.persistida());
        verify(aiProvider, never()).responder(any());
    }

    @Test
    void deveInformarModoLocalSemConsentimento() {
        when(usuarioRepository.findByEmailIgnoreCase("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(consentimentoRepository.findByUsuarioId(1L))
                .thenReturn(Optional.empty());
        when(aiProvider.nome()).thenReturn("DESABILITADO");
        when(rateLimiter.getMaxRequests()).thenReturn(10);
        when(rateLimiter.getWindowSeconds()).thenReturn(3600L);

        var status = service.status("sara@email.com");

        assertFalse(status.consentimentoAtivo());
        assertFalse(status.respostasGenerativasDisponiveis());
        assertTrue(status.perguntasLocaisDisponiveis());
        assertFalse(status.conversasPersistidas());
    }

    private AssistenteContextoMinimizado contexto() {
        return new AssistenteContextoMinimizado(
                "2026-11",
                null,
                new BigDecimal("5000.00"),
                new BigDecimal("3000.00"),
                new BigDecimal("2500.00"),
                new BigDecimal("2000.00"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("10000.00"),
                new BigDecimal("8000.00"),
                new BigDecimal("2000.00"),
                BigDecimal.ZERO,
                2,
                1L,
                0L,
                new BigDecimal("500.00"),
                1,
                0,
                0
        );
    }
}
