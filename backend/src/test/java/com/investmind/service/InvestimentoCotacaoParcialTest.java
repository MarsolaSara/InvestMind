package com.investmind.service;

import com.investmind.dto.InvestimentoAtualizacaoDTO;
import com.investmind.dto.InvestimentoResponseDTO;
import com.investmind.entity.Investimento;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoAtivo;
import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

// Resposta parcial sintética do mercado: nenhum preço externo ou banco real.
@ExtendWith(MockitoExtension.class)
class InvestimentoCotacaoParcialTest {

    @Mock private InvestimentoRepository investimentoRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private BrapiClient brapiClient;
    @Mock private MovimentacaoService movimentacaoService;

    private InvestimentoService service;
    private Investimento investimento;

    @BeforeEach
    void setUp() {
        service = new InvestimentoService(investimentoRepository,
                usuarioRepository, brapiClient, movimentacaoService);
        Usuario titular = new Usuario();
        titular.setId(1L);
        investimento = new Investimento();
        ReflectionTestUtils.setField(investimento, "id", 10L);
        investimento.setUsuario(titular);
        investimento.setTicker("PETR4");
        investimento.setNome("PETR4");
        investimento.setTipoAtivo(TipoAtivo.ACAO);
        investimento.setQuantidade(new BigDecimal("2.00000000"));
        investimento.setPrecoMedio(new BigDecimal("100.0000"));
        when(usuarioRepository.findByEmail("titular@email.test"))
                .thenReturn(Optional.of(titular));
    }

    @Test
    void detalheEListaNaoTransformamCotacaoSemPrecoEmValorZero() {
        BrapiCotacaoDataDTO cotacaoSemPreco = new BrapiCotacaoDataDTO();
        when(investimentoRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L))
                .thenReturn(Optional.of(investimento));
        when(investimentoRepository.findByUsuarioIdAndAtivoTrue(1L))
                .thenReturn(List.of(investimento));
        when(brapiClient.buscarCotacao("PETR4")).thenReturn(cotacaoSemPreco);
        when(brapiClient.buscarCotacoes(List.of("PETR4")))
                .thenReturn(Map.of("PETR4", cotacaoSemPreco));

        InvestimentoResponseDTO detalhe = service.buscarPorId(
                "titular@email.test", 10L);
        InvestimentoResponseDTO item = service.listar(
                "titular@email.test").getFirst();

        assertReferenciaInformada(detalhe);
        assertReferenciaInformada(item);
        assertEquals(item.getValorAtual(), detalhe.getValorAtual());
    }

    @Test
    void respostaDaAtualizacaoTambemConservaPrecoInformadoSemCotacao() {
        BrapiCotacaoDataDTO cotacaoSemPreco = new BrapiCotacaoDataDTO();
        InvestimentoAtualizacaoDTO dto = new InvestimentoAtualizacaoDTO();
        dto.setTipoAtivo(TipoAtivo.ACAO);
        when(investimentoRepository.buscarAtivoParaAtualizacao(10L, 1L))
                .thenReturn(Optional.of(investimento));
        when(investimentoRepository.save(investimento)).thenReturn(investimento);
        when(brapiClient.buscarCotacao("PETR4")).thenReturn(cotacaoSemPreco);

        InvestimentoResponseDTO atualizado = service.atualizar(
                "titular@email.test", 10L, dto);

        assertReferenciaInformada(atualizado);
        assertEquals(TipoAtivo.ACAO, investimento.getTipoAtivo());
    }

    @Test
    void cotacaoComPrecoMantemValorDeMercadoNoDetalhe() {
        BrapiCotacaoDataDTO cotacao = new BrapiCotacaoDataDTO();
        cotacao.setRegularMarketPrice(new BigDecimal("120.0000"));
        when(investimentoRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L))
                .thenReturn(Optional.of(investimento));
        when(brapiClient.buscarCotacao("PETR4")).thenReturn(cotacao);

        InvestimentoResponseDTO detalhe = service.buscarPorId(
                "titular@email.test", 10L);

        assertTrue(detalhe.isCotacaoAtualDisponivel());
        assertEquals(new BigDecimal("120.0000"), detalhe.getPrecoAtual());
        assertEquals(new BigDecimal("240.00"), detalhe.getValorAtual());
        assertEquals(new BigDecimal("40.00"), detalhe.getLucroPrejuizo());
        assertEquals(new BigDecimal("20.00"), detalhe.getRentabilidadePercentual());
    }

    private void assertReferenciaInformada(InvestimentoResponseDTO resposta) {
        assertFalse(resposta.isCotacaoAtualDisponivel());
        assertEquals(new BigDecimal("100.0000"), resposta.getPrecoMedio());
        assertEquals(new BigDecimal("100.0000"), resposta.getPrecoAtual());
        assertEquals(new BigDecimal("200.00"), resposta.getValorInvestido());
        assertEquals(new BigDecimal("200.00"), resposta.getValorAtual());
        assertEquals(new BigDecimal("0.00"), resposta.getLucroPrejuizo());
        assertEquals(new BigDecimal("0.00"), resposta.getRentabilidadePercentual());
    }
}
