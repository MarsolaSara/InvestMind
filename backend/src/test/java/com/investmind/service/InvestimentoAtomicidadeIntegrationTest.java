package com.investmind.service;

import com.investmind.dto.InvestimentoCadastroDTO;
import com.investmind.dto.InvestimentoResponseDTO;
import com.investmind.dto.MovimentacaoCadastroDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Investimento;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoAtivo;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.exception.QuantidadePosicaoExcedidaException;
import com.investmind.exception.ValorMovimentacaoInvalidoException;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class InvestimentoAtomicidadeIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private InvestimentoRepository investimentoRepository;
    @Autowired private MovimentacaoRepository movimentacaoRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private ContaFinanceiraService contaService;
    @Autowired private InvestimentoService investimentoService;
    @Autowired private MovimentacaoService movimentacaoService;

    @Test
    void cadastroInicialRejeitadoRevertePosicaoEPermiteCorrecaoComMesmaChave() {
        Usuario titular = usuario("cadastro-revertido@email.test");
        ContaFinanceira conta = conta(titular, "1000.00");
        InvestimentoCadastroDTO pedido = cadastro(
                conta, "CDB-REVERSAO", "0.00000001", "0.0001"
        );
        String chave = "criacao-atomica-123";

        assertThrows(ValorMovimentacaoInvalidoException.class,
                () -> investimentoService.cadastrar(titular.getEmail(), pedido, chave));

        assertFalse(investimentoRepository.findByUsuarioIdAndTickerAndAtivoTrue(
                titular.getId(), "CDB-REVERSAO").isPresent());
        assertFalse(investimentoRepository.findByUsuarioIdAndChaveIdempotencia(
                titular.getId(), chave).isPresent());
        assertTrue(movimentacaoRepository.findByInvestimentoUsuarioId(
                titular.getId()).isEmpty());
        assertEquals(0, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("1000.00"), contaService.calcularSaldoAtual(conta));

        pedido.setQuantidade(new BigDecimal("1.00000000"));
        pedido.setPrecoMedio(new BigDecimal("1.0000"));
        InvestimentoResponseDTO confirmado = investimentoService.cadastrar(
                titular.getEmail(), pedido, chave
        );

        assertEquals(0, confirmado.getQuantidade().compareTo(BigDecimal.ONE));
        assertEquals(1, movimentacaoRepository.findByInvestimentoUsuarioId(
                titular.getId()).size());
        assertEquals(1, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("999.00"), contaService.calcularSaldoAtual(conta));
    }

    @Test
    void compraAcimaDaCapacidadeReverteTransacaoEConservaPosicaoConfirmada() {
        Usuario titular = usuario("compra-revertida@email.test");
        ContaFinanceira conta = conta(titular, "100000000000.00");
        InvestimentoCadastroDTO inicial = cadastro(
                conta, "CDB-CAPACIDADE", "99999999999.99999999", "1.0000"
        );
        InvestimentoResponseDTO confirmado = investimentoService.cadastrar(
                titular.getEmail(), inicial, "inicial-capacidade-123"
        );
        MovimentacaoCadastroDTO compra = new MovimentacaoCadastroDTO();
        compra.setTipo(TipoMovimentacao.COMPRA);
        compra.setQuantidade(new BigDecimal("0.00000001"));
        compra.setPrecoUnitario(new BigDecimal("1000000.0000"));
        compra.setContaId(conta.getId());
        compra.setDataMovimentacao(LocalDateTime.of(2026, 1, 11, 12, 0));

        assertThrows(QuantidadePosicaoExcedidaException.class,
                () -> movimentacaoService.registrar(
                        titular.getEmail(), confirmado.getId(), compra,
                        "compra-capacidade-123"));

        Investimento posicao = investimentoRepository.findByIdAndUsuarioIdAndAtivoTrue(
                confirmado.getId(), titular.getId()).orElseThrow();
        assertEquals(new BigDecimal("99999999999.99999999"),
                posicao.getQuantidade());
        assertEquals(new BigDecimal("1.0000"), posicao.getPrecoMedio());
        assertEquals(1, movimentacaoRepository.findByInvestimentoUsuarioId(
                titular.getId()).size());
        assertEquals(1, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("0.00"), contaService.calcularSaldoAtual(conta));
    }

    private Usuario usuario(String email) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário sintético");
        usuario.setEmail(email);
        usuario.setSenha("hash-de-teste");
        usuario.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(usuario);
    }

    private ContaFinanceira conta(Usuario titular, String saldoInicial) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(titular);
        conta.setNome("Conta sintética");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal(saldoInicial));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contaRepository.saveAndFlush(conta);
    }

    private InvestimentoCadastroDTO cadastro(
            ContaFinanceira conta,
            String ticker,
            String quantidade,
            String preco
    ) {
        InvestimentoCadastroDTO dto = new InvestimentoCadastroDTO();
        dto.setTicker(ticker);
        dto.setTipoAtivo(TipoAtivo.RENDA_FIXA);
        dto.setQuantidade(new BigDecimal(quantidade));
        dto.setPrecoMedio(new BigDecimal(preco));
        dto.setContaId(conta.getId());
        dto.setDataCompra(LocalDate.of(2026, 1, 10));
        return dto;
    }

    private int quantidadeLancamentos(Usuario titular) {
        return lancamentoRepository
                .findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                        titular.getId(), StatusLancamento.CANCELADO,
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)
                ).size();
    }
}
