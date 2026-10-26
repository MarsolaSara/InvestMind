package com.investmind.service;

import com.investmind.dto.CarteiraResumoDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Investimento;
import com.investmind.entity.Movimentacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.enums.TipoAtivo;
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
        Movimentacao venda = new Movimentacao();
        venda.setLucroRealizado(new BigDecimal("30.0000"));
        BrapiCotacaoDataDTO cotacao = new BrapiCotacaoDataDTO();
        cotacao.setRegularMarketPrice(new BigDecimal("12.0000"));

        when(usuarioRepository.findByEmail("sara@email.com"))
                .thenReturn(Optional.of(usuario));
        when(investimentoRepository.findByUsuarioIdAndAtivoTrue(1L))
                .thenReturn(List.of(acao, rendaFixa));
        when(brapiClient.buscarCotacoes(List.of("PETR4")))
                .thenReturn(Map.of("PETR4", cotacao));
        when(movimentacaoRepository.findByInvestimentoUsuarioId(1L))
                .thenReturn(List.of(venda));
        when(contaRepository
                .findByUsuarioIdAndAtivaTrueAndIncluirPatrimonioTrueOrderByNomeAsc(1L))
                .thenReturn(List.of(contaNegativa, contaPositiva));
        when(contaService.calcularSaldoAtual(contaPositiva))
                .thenReturn(new BigDecimal("1000.00"));
        when(contaService.calcularSaldoAtual(contaNegativa))
                .thenReturn(new BigDecimal("-100.00"));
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
        when(movimentacaoRepository.findByInvestimentoUsuarioId(1L))
                .thenReturn(List.of());
        when(contaRepository
                .findByUsuarioIdAndAtivaTrueAndIncluirPatrimonioTrueOrderByNomeAsc(1L))
                .thenReturn(List.of(conta));
        when(contaService.calcularSaldoAtual(conta))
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

        verify(brapiClient).buscarCotacoes(List.of());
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
