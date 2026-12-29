package com.investmind.service;

import com.investmind.dto.CarteiraResumoDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Investimento;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.enums.TipoAtivo;
import com.investmind.exception.BrapiNaoAutorizadoException;
import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CarteiraServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private InvestimentoRepository investimentoRepository;

    @Mock
    private MovimentacaoRepository movimentacaoRepository;

    @Mock
    private ContaFinanceiraRepository contaRepository;

    @Mock
    private ParcelaCartaoRepository parcelaRepository;

    @Mock
    private ContaFinanceiraService contaService;

    @Mock
    private BrapiClient brapiClient;

    private CarteiraService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        service = new CarteiraService(
                usuarioRepository,
                investimentoRepository,
                movimentacaoRepository,
                contaRepository,
                parcelaRepository,
                contaService,
                brapiClient
        );

        usuario = new Usuario();
        usuario.setId(1L);
    }

    @Test
    void deveCalcularPatrimonioGlobalSemDuplaContagem() {
        ContaFinanceira contaPositiva = criarConta("Conta corrente");
        ContaFinanceira contaNegativa = criarConta("Caixa");
        Investimento acao = criarInvestimento(
                "PETR4",
                TipoAtivo.ACAO,
                "10.00000000",
                "10.0000"
        );
        Investimento rendaFixa = criarInvestimento(
                "CDB-BANCO",
                TipoAtivo.RENDA_FIXA,
                "2.00000000",
                "100.0000"
        );
        BrapiCotacaoDataDTO cotacao = new BrapiCotacaoDataDTO();
        cotacao.setRegularMarketPrice(new BigDecimal("12.0000"));

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndAtivoTrue(1L))
                .thenReturn(List.of(acao, rendaFixa));
        when(brapiClient.buscarCotacoes(List.of("PETR4")))
                .thenReturn(Map.of("PETR4", cotacao));
        when(movimentacaoRepository.somarLucroRealizadoPorUsuario(1L))
                .thenReturn(new BigDecimal("30.0000"));
        when(contaRepository
                .findByUsuarioIdAndAtivaTrueAndIncluirPatrimonioTrueOrderByNomeAsc(1L))
                .thenReturn(List.of(contaNegativa, contaPositiva));
        when(contaService.calcularSaldoTotalAtual(
                List.of(contaNegativa, contaPositiva)
        )).thenReturn(new BigDecimal("900.00"));
        when(parcelaRepository.somarDividaPatrimonialDoUsuario(
                1L,
                StatusParcelaCartao.PENDENTE,
                List.of(StatusFaturaCartao.ABERTA, StatusFaturaCartao.FECHADA)
        )).thenReturn(new BigDecimal("250.00"));

        CarteiraResumoDTO resumo = service.calcularResumo("sara@email.com");

        assertEquals(new BigDecimal("970.00"), resumo.getPatrimonioTotal());
        assertEquals(new BigDecimal("900.00"), resumo.getSaldoContas());
        assertEquals(
                new BigDecimal("320.00"),
                resumo.getValorAtualInvestimentos()
        );
        assertEquals(new BigDecimal("250.00"), resumo.getFaturasEmAberto());
        assertEquals(new BigDecimal("300.00"), resumo.getValorInvestido());
        assertEquals(new BigDecimal("50.00"), resumo.getLucroPrejuizo());
        assertEquals(new BigDecimal("30.00"), resumo.getLucroRealizado());
        assertEquals(new BigDecimal("20.00"), resumo.getLucroNaoRealizado());
        assertEquals(new BigDecimal("16.67"), resumo.getRentabilidadePercentual());
        assertTrue(resumo.isRentabilidadeCalculavel());
        assertEquals(2, resumo.getQuantidadeAtivos());
    }

    @Test
    void deveCalcularPatrimonioSomenteComContas() {
        ContaFinanceira conta = criarConta("Conta corrente");

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndAtivoTrue(1L))
                .thenReturn(List.of());
        when(brapiClient.buscarCotacoes(List.of())).thenReturn(Map.of());
        when(contaRepository
                .findByUsuarioIdAndAtivaTrueAndIncluirPatrimonioTrueOrderByNomeAsc(1L))
                .thenReturn(List.of(conta));
        when(contaService.calcularSaldoTotalAtual(List.of(conta)))
                .thenReturn(new BigDecimal("500.00"));
        when(parcelaRepository.somarDividaPatrimonialDoUsuario(
                1L,
                StatusParcelaCartao.PENDENTE,
                List.of(StatusFaturaCartao.ABERTA, StatusFaturaCartao.FECHADA)
        )).thenReturn(null);

        CarteiraResumoDTO resumo = service.calcularResumo("sara@email.com");

        assertEquals(new BigDecimal("500.00"), resumo.getPatrimonioTotal());
        assertEquals(new BigDecimal("500.00"), resumo.getSaldoContas());
        assertEquals(
                new BigDecimal("0.00"),
                resumo.getValorAtualInvestimentos()
        );
        assertEquals(new BigDecimal("0.00"), resumo.getFaturasEmAberto());
        assertEquals(new BigDecimal("0.00"), resumo.getValorInvestido());
        assertEquals(new BigDecimal("0.00"), resumo.getLucroPrejuizo());
        assertEquals(new BigDecimal("0.00"), resumo.getRentabilidadePercentual());
        assertFalse(resumo.isRentabilidadeCalculavel());

        verify(brapiClient).buscarCotacoes(List.of());
    }

    @Test
    void naoConfundeLucroDeVendaIntegralComRentabilidadeZeroCalculada() {
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndAtivoTrue(1L))
                .thenReturn(List.of());
        when(contaService.calcularSaldoTotalAtual(List.of()))
                .thenReturn(new BigDecimal("1002.00"));
        when(movimentacaoRepository.somarLucroRealizadoPorUsuario(1L))
                .thenReturn(new BigDecimal("2.00"));

        CarteiraResumoDTO resumo = service.calcularResumo("sara@email.com");

        assertEquals(new BigDecimal("2.00"), resumo.getLucroRealizado());
        assertEquals(new BigDecimal("2.00"), resumo.getLucroPrejuizo());
        assertEquals(new BigDecimal("0.00"), resumo.getValorInvestido());
        assertEquals(new BigDecimal("0.00"), resumo.getRentabilidadePercentual());
        assertFalse(resumo.isRentabilidadeCalculavel());
    }

    @Test
    void custoAbertoMenorQueUmCentavoContinuaSendoDenominadorPositivo() {
        Investimento minimo = criarInvestimento(
                "TESTE", TipoAtivo.RENDA_FIXA, "0.00000001", "1.0000"
        );
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndAtivoTrue(1L))
                .thenReturn(List.of(minimo));
        when(contaService.calcularSaldoTotalAtual(List.of()))
                .thenReturn(BigDecimal.ZERO);

        CarteiraResumoDTO resumo = service.calcularResumo("sara@email.com");

        assertEquals(new BigDecimal("0.00"), resumo.getValorInvestido());
        assertTrue(resumo.isRentabilidadeCalculavel());
        assertEquals(new BigDecimal("0.00"), resumo.getRentabilidadePercentual());
    }

    @Test
    void deveUsarPrecoMedioQuandoCotacaoB3EstaIndisponivel() {
        Investimento acao = criarInvestimento(
                "PETR4",
                TipoAtivo.ACAO,
                "10.00000000",
                "10.0000"
        );
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndAtivoTrue(1L))
                .thenReturn(List.of(acao));
        when(brapiClient.buscarCotacoes(List.of("PETR4")))
                .thenThrow(new BrapiNaoAutorizadoException());
        when(contaRepository
                .findByUsuarioIdAndAtivaTrueAndIncluirPatrimonioTrueOrderByNomeAsc(1L))
                .thenReturn(List.of());
        when(contaService.calcularSaldoTotalAtual(List.of()))
                .thenReturn(BigDecimal.ZERO);

        CarteiraResumoDTO resumo = service.calcularResumo("sara@email.com");

        assertEquals(new BigDecimal("100.00"), resumo.getValorAtualInvestimentos());
        assertEquals(new BigDecimal("100.00"), resumo.getValorInvestido());
        assertEquals(new BigDecimal("0.00"), resumo.getLucroNaoRealizado());
    }

    @Test
    void resultadoDaCarteiraSomaComponentesJaExibidosEmCentavos() {
        Investimento acao = criarInvestimento(
                "PETR4", TipoAtivo.ACAO, "1.00000000", "1.0000"
        );
        BrapiCotacaoDataDTO cotacao = new BrapiCotacaoDataDTO();
        cotacao.setRegularMarketPrice(new BigDecimal("1.0050"));
        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndAtivoTrue(1L))
                .thenReturn(List.of(acao));
        when(brapiClient.buscarCotacoes(List.of("PETR4")))
                .thenReturn(Map.of("PETR4", cotacao));
        when(contaService.calcularSaldoTotalAtual(List.of()))
                .thenReturn(BigDecimal.ZERO);
        when(movimentacaoRepository.somarLucroRealizadoPorUsuario(1L))
                .thenReturn(new BigDecimal("-0.01"));

        CarteiraResumoDTO resumo = service.calcularResumo("sara@email.com");

        assertEquals(new BigDecimal("0.01"), resumo.getLucroNaoRealizado());
        assertEquals(new BigDecimal("-0.01"), resumo.getLucroRealizado());
        assertEquals(new BigDecimal("0.00"), resumo.getLucroPrejuizo());
        assertEquals(new BigDecimal("0.00"), resumo.getRentabilidadePercentual());
    }

    private ContaFinanceira criarConta(String nome) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(usuario);
        conta.setNome(nome);
        return conta;
    }

    private Investimento criarInvestimento(
            String ticker,
            TipoAtivo tipo,
            String quantidade,
            String precoMedio
    ) {
        Investimento investimento = new Investimento();
        investimento.setUsuario(usuario);
        investimento.setTicker(ticker);
        investimento.setTipoAtivo(tipo);
        investimento.setQuantidade(new BigDecimal(quantidade));
        investimento.setPrecoMedio(new BigDecimal(precoMedio));
        return investimento;
    }
}
