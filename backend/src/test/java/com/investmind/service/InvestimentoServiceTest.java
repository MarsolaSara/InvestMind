package com.investmind.service;

import com.investmind.dto.InvestimentoCadastroDTO;
import com.investmind.dto.InvestimentoResponseDTO;
import com.investmind.dto.MovimentacaoCadastroDTO;
import com.investmind.entity.Investimento;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoAtivo;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.exception.BrapiNaoAutorizadoException;
import com.investmind.exception.InvestimentoComSaldoException;
import com.investmind.integration.BrapiClient;
import com.investmind.repository.InvestimentoRepository;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvestimentoServiceTest {

    @Mock
    private InvestimentoRepository investimentoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private BrapiClient brapiClient;

    @Mock
    private MovimentacaoService movimentacaoService;

    private InvestimentoService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        service = new InvestimentoService(
                investimentoRepository,
                usuarioRepository,
                brapiClient,
                movimentacaoService
        );

        usuario = new Usuario();
        usuario.setId(1L);
    }

    @Test
    void deveCadastrarPosicaoInicialComoMovimentacaoComConta() {
        InvestimentoCadastroDTO dto = criarDto();
        Investimento atualizado = criarInvestimento(
                10L,
                new BigDecimal("10.00000000")
        );
        atualizado.setPrecoMedio(new BigDecimal("100.0000"));

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndTickerAndAtivoTrue(
                1L,
                "CDB-BANCO"
        )).thenReturn(Optional.empty());
        when(investimentoRepository.save(any(Investimento.class)))
                .thenAnswer(invocation -> {
                    Investimento investimento = invocation.getArgument(0);
                    ReflectionTestUtils.setField(investimento, "id", 10L);
                    return investimento;
                });
        when(investimentoRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L))
                .thenReturn(Optional.of(atualizado));

        InvestimentoResponseDTO resposta = service.cadastrar(
                "sara@email.com",
                dto
        );

        assertEquals(new BigDecimal("10.00000000"), resposta.getQuantidade());
        assertEquals(new BigDecimal("1000.00"), resposta.getValorInvestido());

        ArgumentCaptor<MovimentacaoCadastroDTO> captor =
                ArgumentCaptor.forClass(MovimentacaoCadastroDTO.class);
        verify(movimentacaoService).registrar(
                eq("sara@email.com"),
                eq(10L),
                captor.capture(),
                isNull()
        );
        MovimentacaoCadastroDTO movimentacao = captor.getValue();
        assertEquals(TipoMovimentacao.COMPRA, movimentacao.getTipo());
        assertEquals(30L, movimentacao.getContaId());
        assertEquals(
                LocalDateTime.of(2026, 1, 10, 0, 0),
                movimentacao.getDataMovimentacao()
        );
        verifyNoInteractions(brapiClient);
    }

    @Test
    void deveCadastrarAcaoSemDependerDaCotacaoAtual() {
        InvestimentoCadastroDTO dto = criarDto();
        dto.setTicker(" petr4 ");
        dto.setTipoAtivo(TipoAtivo.ACAO);
        Investimento atualizado = criarInvestimento(
                10L,
                new BigDecimal("10.00000000")
        );
        atualizado.setTicker("PETR4");
        atualizado.setNome("PETR4");
        atualizado.setTipoAtivo(TipoAtivo.ACAO);

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndTickerAndAtivoTrue(
                1L,
                "PETR4"
        )).thenReturn(Optional.empty());
        when(investimentoRepository.save(any(Investimento.class)))
                .thenAnswer(invocation -> {
                    Investimento investimento = invocation.getArgument(0);
                    ReflectionTestUtils.setField(investimento, "id", 10L);
                    return investimento;
                });
        when(investimentoRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L))
                .thenReturn(Optional.of(atualizado));

        InvestimentoResponseDTO resposta = service.cadastrar(
                "sara@email.com",
                dto,
                "cadastro-acao-123"
        );

        assertEquals(new BigDecimal("100.0000"), resposta.getPrecoAtual());
        verifyNoInteractions(brapiClient);
    }

    @Test
    void deveListarAcaoPeloPrecoMedioQuandoCotacaoEstaIndisponivel() {
        Investimento investimento = criarInvestimento(
                10L,
                new BigDecimal("10.00000000")
        );
        investimento.setTicker("PETR4");
        investimento.setTipoAtivo(TipoAtivo.ACAO);
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndAtivoTrue(1L))
                .thenReturn(List.of(investimento));
        when(brapiClient.buscarCotacoes(List.of("PETR4")))
                .thenThrow(new BrapiNaoAutorizadoException());

        List<InvestimentoResponseDTO> resposta = service.listar(
                "sara@email.com"
        );

        assertEquals(1, resposta.size());
        assertEquals(new BigDecimal("100.0000"), resposta.getFirst().getPrecoAtual());
        assertFalse(resposta.getFirst().isCotacaoAtualDisponivel());
        assertEquals(new BigDecimal("1000.00"), resposta.getFirst().getValorAtual());
    }

    @Test
    void deveReutilizarCadastroComMesmaChaveIdempotente() {
        InvestimentoCadastroDTO dto = criarDto();
        Investimento existente = criarInvestimento(
                10L,
                new BigDecimal("10.00000000")
        );
        existente.setChaveIdempotencia("cadastro-123");
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndChaveIdempotencia(
                1L,
                "cadastro-123"
        )).thenReturn(Optional.of(existente));

        InvestimentoResponseDTO resposta = service.cadastrar(
                "sara@email.com",
                dto,
                "cadastro-123"
        );

        assertEquals(10L, resposta.getId());
        verify(movimentacaoService).registrar(
                eq("sara@email.com"),
                eq(10L),
                any(MovimentacaoCadastroDTO.class),
                eq("cadastro-123")
        );
        verify(investimentoRepository, never()).save(any());
        verifyNoInteractions(brapiClient);
    }

    @Test
    void deveImpedirExclusaoComPosicaoAberta() {
        Investimento investimento = criarInvestimento(
                10L,
                new BigDecimal("1.00000000")
        );
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.buscarAtivoParaAtualizacao(10L, 1L))
                .thenReturn(Optional.of(investimento));

        assertThrows(
                InvestimentoComSaldoException.class,
                () -> service.deletar("sara@email.com", 10L)
        );

        verify(investimentoRepository, never()).save(any());
        verify(investimentoRepository, never()).delete(any());
    }

    @Test
    void deveExcluirLogicamentePosicaoZerada() {
        Investimento investimento = criarInvestimento(10L, BigDecimal.ZERO);
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.buscarAtivoParaAtualizacao(10L, 1L))
                .thenReturn(Optional.of(investimento));

        service.deletar("sara@email.com", 10L);

        assertFalse(investimento.getAtivo());
        verify(investimentoRepository).save(investimento);
        verify(investimentoRepository, never()).delete(any());
    }

    private InvestimentoCadastroDTO criarDto() {
        InvestimentoCadastroDTO dto = new InvestimentoCadastroDTO();
        dto.setTicker(" cdb-banco ");
        dto.setTipoAtivo(TipoAtivo.RENDA_FIXA);
        dto.setQuantidade(new BigDecimal("10.00000000"));
        dto.setPrecoMedio(new BigDecimal("100.0000"));
        dto.setDataCompra(LocalDate.of(2026, 1, 10));
        dto.setContaId(30L);
        return dto;
    }

    private Investimento criarInvestimento(Long id, BigDecimal quantidade) {
        Investimento investimento = new Investimento();
        ReflectionTestUtils.setField(investimento, "id", id);
        investimento.setUsuario(usuario);
        investimento.setTicker("CDB-BANCO");
        investimento.setNome("CDB-BANCO");
        investimento.setTipoAtivo(TipoAtivo.RENDA_FIXA);
        investimento.setQuantidade(quantidade);
        investimento.setPrecoMedio(new BigDecimal("100.0000"));
        investimento.setDataCompra(LocalDate.of(2026, 1, 10));
        return investimento;
    }
}
