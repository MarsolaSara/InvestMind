package com.investmind.service;

import com.investmind.dto.CarteiraResumoDTO;
import com.investmind.dto.MovimentacaoCadastroDTO;
import com.investmind.dto.MovimentacaoResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Investimento;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoAtivo;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.exception.QuantidadePosicaoExcedidaException;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LucroRealizadoCentavosIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private InvestimentoRepository investimentoRepository;
    @Autowired private MovimentacaoRepository movimentacaoRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private MovimentacaoService movimentacaoService;
    @Autowired private InvestimentoService investimentoService;
    @Autowired private CarteiraService carteiraService;
    @Autowired private DashboardService dashboardService;
    @Autowired private ContaFinanceiraService contaService;

    @Test
    void carteiraSomaLucrosExibidosPorVendaSemConfundirComFluxoDoOutroTitular() {
        Usuario titular = usuario("lucro-centavos@email.test");
        ContaFinanceira conta = conta(titular);
        Investimento investimento = investimento(titular, "CDB-TESTE");

        registrar(titular, investimento, conta, TipoMovimentacao.COMPRA,
                "2.00000000", "1.0000", 10);
        MovimentacaoResponseDTO primeira = registrar(titular, investimento,
                conta, TipoMovimentacao.VENDA, "1.00000000", "1.0050", 11);
        MovimentacaoResponseDTO segunda = registrar(titular, investimento,
                conta, TipoMovimentacao.VENDA, "1.00000000", "1.0050", 12);
        assertEquals(new BigDecimal("0.01"), primeira.getLucroRealizado());
        assertEquals(new BigDecimal("0.01"), segunda.getLucroRealizado());
        assertEquals(new BigDecimal("1.01"), primeira.getValorTotal());
        assertEquals(new BigDecimal("1.01"), segunda.getValorTotal());
        assertEquals(0, investimento.getPrecoMedio().compareTo(BigDecimal.ZERO));
        investimentoService.deletar(titular.getEmail(), investimento.getId());

        Usuario outro = usuario("perda-centavos@email.test");
        ContaFinanceira contaAlheia = conta(outro);
        Investimento investimentoAlheio = investimento(outro, "CDB-OUTRO");
        registrar(outro, investimentoAlheio, contaAlheia,
                TipoMovimentacao.COMPRA, "2.00000000", "1.0000", 10);
        registrar(outro, investimentoAlheio, contaAlheia,
                TipoMovimentacao.VENDA, "1.00000000", "0.9950", 11);
        registrar(outro, investimentoAlheio, contaAlheia,
                TipoMovimentacao.VENDA, "1.00000000", "0.9950", 12);

        movimentacaoRepository.flush();
        CarteiraResumoDTO resumo = carteiraService.calcularResumo(
                titular.getEmail()
        );
        assertEquals(new BigDecimal("0.02"), resumo.getLucroRealizado());
        assertEquals(new BigDecimal("0.02"), resumo.getLucroPrejuizo());
        assertEquals(new BigDecimal("0.00"), resumo.getLucroNaoRealizado());
        assertFalse(resumo.isRentabilidadeCalculavel());
        assertFalse(dashboardService.carregar(
                titular.getEmail()
        ).isRentabilidadeCalculavel());
        assertEquals(new BigDecimal("1000.02"), contaService.calcularSaldoAtual(conta));
        assertEquals(new BigDecimal("2.02"),
                lancamentoRepository.somarPorContaETiposNoPeriodo(
                        conta.getId(), StatusLancamento.EFETIVADO,
                        List.of(TipoLancamento.RESGATE),
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)
                ));
        assertEquals(new BigDecimal("-0.02"), carteiraService.calcularResumo(
                outro.getEmail()
        ).getLucroRealizado());
        // O lucro usa o preço médio, não se declara aqui como saldo de caixa:
        // o outro titular recebeu dois créditos de 1,00 após arredondamento.
        assertEquals(new BigDecimal("1000.00"),
                contaService.calcularSaldoAtual(contaAlheia));
    }

    @Test
    void compraAlemDoLimiteNaoGravaMovimentoOuLancamentoNoH2() {
        Usuario titular = usuario("limite-posicao@email.test");
        ContaFinanceira conta = conta(titular);
        conta.setSaldoInicial(new BigDecimal("100000000000.00"));
        contaRepository.saveAndFlush(conta);
        Investimento investimento = investimento(titular, "CDB-LIMITE");
        registrar(titular, investimento, conta, TipoMovimentacao.COMPRA,
                "99999999999.00000000", "1.0000", 10);
        registrar(titular, investimento, conta, TipoMovimentacao.COMPRA,
                "0.99999999", "1.0000", 11);
        assertEquals(new BigDecimal("99999999999.99999999"),
                investimento.getQuantidade());

        assertThrows(QuantidadePosicaoExcedidaException.class, () -> registrar(
                titular, investimento, conta, TipoMovimentacao.COMPRA,
                "0.00000001", "1000000.0000", 12
        ));

        assertEquals(new BigDecimal("99999999999.99999999"),
                investimento.getQuantidade());
        assertEquals(new BigDecimal("1.0000"), investimento.getPrecoMedio());
        assertEquals(2, movimentacaoRepository
                .findByInvestimentoIdOrderByDataMovimentacaoDesc(investimento.getId())
                .size());
        assertEquals(new BigDecimal("100000000000.00"),
                lancamentoRepository.somarPorContaETiposNoPeriodo(
                        conta.getId(), StatusLancamento.EFETIVADO,
                        List.of(TipoLancamento.INVESTIMENTO),
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)
                ));
        assertEquals(new BigDecimal("0.00"),
                contaService.calcularSaldoAtual(conta));
    }

    private Usuario usuario(String email) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário sintético");
        usuario.setEmail(email);
        usuario.setSenha("hash-de-teste");
        usuario.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(usuario);
    }

    private ContaFinanceira conta(Usuario usuario) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(usuario);
        conta.setNome("Conta de teste");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal("1000.00"));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contaRepository.saveAndFlush(conta);
    }

    private Investimento investimento(Usuario usuario, String ticker) {
        Investimento investimento = new Investimento();
        investimento.setUsuario(usuario);
        investimento.setNome(ticker);
        investimento.setTicker(ticker);
        investimento.setTipoAtivo(TipoAtivo.RENDA_FIXA);
        investimento.setQuantidade(BigDecimal.ZERO);
        investimento.setPrecoMedio(BigDecimal.ZERO);
        investimento.setDataCompra(LocalDate.of(2026, 1, 10));
        return investimentoRepository.saveAndFlush(investimento);
    }

    private MovimentacaoResponseDTO registrar(
            Usuario usuario,
            Investimento investimento,
            ContaFinanceira conta,
            TipoMovimentacao tipo,
            String quantidade,
            String preco,
            int dia
    ) {
        MovimentacaoCadastroDTO dto = new MovimentacaoCadastroDTO();
        dto.setTipo(tipo);
        dto.setQuantidade(new BigDecimal(quantidade));
        dto.setPrecoUnitario(new BigDecimal(preco));
        dto.setContaId(conta.getId());
        dto.setDataMovimentacao(LocalDateTime.of(2026, 1, dia, 12, 0));
        return movimentacaoService.registrar(
                usuario.getEmail(), investimento.getId(), dto
        );
    }
}
