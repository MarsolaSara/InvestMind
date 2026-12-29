package com.investmind.service;

import com.investmind.dto.CarteiraResumoDTO;
import com.investmind.dto.InvestimentoCadastroDTO;
import com.investmind.dto.InvestimentoResponseDTO;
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
import com.investmind.enums.TipoNotificacao;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// O contexto com @MockitoBean precisa de um H2 próprio: create-drop no banco
// compartilhado apagaria as tabelas de outros contextos ainda em cache.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-rollback-pos-lancamento;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MovimentacaoRollbackAposLancamentoIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private InvestimentoRepository investimentoRepository;
    @Autowired private MovimentacaoRepository movimentacaoRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private CarteiraService carteiraService;
    @Autowired private ContaFinanceiraService contaService;
    @Autowired private InvestimentoService investimentoService;
    @Autowired private MovimentacaoService movimentacaoService;

    @MockitoBean private NotificacaoService notificacaoService;

    @Test
    void falhaDeNotificacaoDepoisDoLancamentoReverteCompraEPermiteRetryExplicito() {
        Usuario titular = usuario("rollback-pos-ledger@email.test");
        ContaFinanceira conta = conta(titular, "1.00");
        InvestimentoResponseDTO posicao = cadastrar(
                titular, conta, "CDB-ROLLBACK", "posicao-rollback-123"
        );
        assertEquals(new BigDecimal("0.00"), contaService.calcularSaldoAtual(conta));

        MovimentacaoCadastroDTO compra = movimentacao(
                conta, TipoMovimentacao.COMPRA, "1.00000000", "1.0000", 11
        );
        String chave = "compra-rollback-123";
        doThrow(new IllegalStateException("Falha sintética após o lançamento"))
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));

        Usuario dono = titular;
        assertThrows(IllegalStateException.class, () -> movimentacaoService.registrar(
                dono.getEmail(), posicao.getId(), compra, chave
        ));

        Investimento gravada = investimentoRepository.findByIdAndUsuarioIdAndAtivoTrue(
                posicao.getId(), dono.getId()).orElseThrow();
        assertEquals(new BigDecimal("1.00000000"), gravada.getQuantidade());
        assertEquals(new BigDecimal("1.0000"), gravada.getPrecoMedio());
        assertEquals(1, movimentacaoRepository.findByInvestimentoUsuarioId(
                dono.getId()).size());
        assertFalse(movimentacaoRepository.findByInvestimentoIdAndChaveIdempotencia(
                posicao.getId(), chave).isPresent());
        assertEquals(1, quantidadeLancamentos(dono));
        assertEquals(new BigDecimal("0.00"), contaService.calcularSaldoAtual(conta));

        // Repetição consciente do mesmo pedido e chave, não um retry automático.
        movimentacaoService.registrar(dono.getEmail(), posicao.getId(), compra, chave);

        gravada = investimentoRepository.findByIdAndUsuarioIdAndAtivoTrue(
                posicao.getId(), dono.getId()).orElseThrow();
        assertEquals(new BigDecimal("2.00000000"), gravada.getQuantidade());
        assertEquals(2, movimentacaoRepository.findByInvestimentoUsuarioId(
                dono.getId()).size());
        assertEquals(2, quantidadeLancamentos(dono));
        assertEquals(new BigDecimal("-1.00"), contaService.calcularSaldoAtual(conta));
        verify(notificacaoService, times(2)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA)
        );
    }

    @Test
    void falhaDeNotificacaoAposResgateReverteVendaLucroECustoMedio() {
        Usuario titular = usuario("rollback-venda-ledger@email.test");
        ContaFinanceira conta = conta(titular, "-1.00");
        InvestimentoResponseDTO posicao = cadastrar(
                titular, conta, "CDB-VENDA-ROLLBACK", "posicao-venda-rollback-123"
        );
        assertEquals(new BigDecimal("-2.00"), contaService.calcularSaldoAtual(conta));
        clearInvocations(notificacaoService);

        MovimentacaoCadastroDTO venda = movimentacao(
                conta, TipoMovimentacao.VENDA, "1.00000000", "1.0050", 11
        );
        String chave = "venda-rollback-123";
        doThrow(new IllegalStateException("Falha sintética após resgate"))
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));

        assertThrows(IllegalStateException.class, () -> movimentacaoService.registrar(
                titular.getEmail(), posicao.getId(), venda, chave
        ));

        Investimento gravada = investimentoRepository.findByIdAndUsuarioIdAndAtivoTrue(
                posicao.getId(), titular.getId()).orElseThrow();
        assertEquals(new BigDecimal("1.00000000"), gravada.getQuantidade());
        assertEquals(new BigDecimal("1.0000"), gravada.getPrecoMedio());
        assertEquals(1, movimentacaoRepository.findByInvestimentoUsuarioId(
                titular.getId()).size());
        assertFalse(movimentacaoRepository.findByInvestimentoIdAndChaveIdempotencia(
                posicao.getId(), chave).isPresent());
        assertEquals(1, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("-2.00"), contaService.calcularSaldoAtual(conta));
        assertEquals(new BigDecimal("0.00"), carteiraService.calcularResumo(
                titular.getEmail()).getLucroRealizado());

        // Retry consciente após conferência: a falha sintética já foi consumida.
        MovimentacaoResponseDTO confirmada = movimentacaoService.registrar(
                titular.getEmail(), posicao.getId(), venda, chave
        );
        MovimentacaoResponseDTO repetida = movimentacaoService.registrar(
                titular.getEmail(), posicao.getId(), venda, chave
        );

        assertEquals(confirmada.getId(), repetida.getId());
        assertEquals(new BigDecimal("1.01"), confirmada.getValorTotal());
        assertEquals(new BigDecimal("0.01"), confirmada.getLucroRealizado());
        gravada = investimentoRepository.findByIdAndUsuarioIdAndAtivoTrue(
                posicao.getId(), titular.getId()).orElseThrow();
        assertEquals(0, gravada.getQuantidade().compareTo(BigDecimal.ZERO));
        assertEquals(0, gravada.getPrecoMedio().compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("0.0050"), movimentacaoRepository
                .findByInvestimentoIdAndChaveIdempotencia(posicao.getId(), chave)
                .orElseThrow().getLucroRealizado());
        assertEquals(2, movimentacaoRepository.findByInvestimentoUsuarioId(
                titular.getId()).size());
        assertEquals(2, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("1.01"),
                lancamentoRepository.somarPorContaETiposNoPeriodo(
                        conta.getId(), StatusLancamento.EFETIVADO,
                        List.of(TipoLancamento.RESGATE),
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)
                ));
        assertEquals(new BigDecimal("-0.99"), contaService.calcularSaldoAtual(conta));
        CarteiraResumoDTO resumo = carteiraService.calcularResumo(titular.getEmail());
        assertEquals(new BigDecimal("0.01"), resumo.getLucroRealizado());
        assertFalse(resumo.isRentabilidadeCalculavel());
        verify(notificacaoService, times(2)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA)
        );
    }

    @Test
    void falhaAposLancamentoInicialReverteCadastroEPermiteRetryExplicito() {
        Usuario titular = usuario("rollback-cadastro-inicial@email.test");
        ContaFinanceira conta = conta(titular, "0.00");
        String ticker = "CDB-INICIAL-FALHA";
        String chave = "posicao-inicial-falha-123";
        doThrow(new IllegalStateException("Falha sintética após compra inicial"))
                .doNothing()
                .when(notificacaoService)
                .criar(any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA));

        assertThrows(IllegalStateException.class, () -> cadastrar(
                titular, conta, ticker, chave
        ));

        assertFalse(investimentoRepository.findByUsuarioIdAndTickerAndAtivoTrue(
                titular.getId(), ticker).isPresent());
        assertFalse(investimentoRepository.findByUsuarioIdAndChaveIdempotencia(
                titular.getId(), chave).isPresent());
        assertTrue(movimentacaoRepository.findByInvestimentoUsuarioId(
                titular.getId()).isEmpty());
        assertEquals(0, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("0.00"), contaService.calcularSaldoAtual(conta));

        // A falha foi consumida; repetição consciente do mesmo cadastro e chave.
        InvestimentoResponseDTO confirmada = cadastrar(
                titular, conta, ticker, chave
        );
        InvestimentoResponseDTO repetida = cadastrar(
                titular, conta, ticker, chave
        );

        assertEquals(confirmada.getId(), repetida.getId());
        assertEquals(new BigDecimal("1.00000000"), confirmada.getQuantidade());
        Investimento gravada = investimentoRepository.findByUsuarioIdAndChaveIdempotencia(
                titular.getId(), chave).orElseThrow();
        assertEquals(confirmada.getId(), gravada.getId());
        assertEquals(new BigDecimal("1.0000"), gravada.getPrecoMedio());
        assertTrue(movimentacaoRepository.findByInvestimentoIdAndChaveIdempotencia(
                gravada.getId(), chave).isPresent());
        assertEquals(1, movimentacaoRepository.findByInvestimentoUsuarioId(
                titular.getId()).size());
        assertEquals(1, quantidadeLancamentos(titular));
        assertEquals(new BigDecimal("-1.00"), contaService.calcularSaldoAtual(conta));
        verify(notificacaoService, times(2)).criar(
                any(Usuario.class), anyString(), anyString(), eq(TipoNotificacao.ALERTA)
        );
    }

    private Usuario usuario(String email) {
        Usuario titular = new Usuario();
        titular.setNome("Usuário sintético");
        titular.setEmail(email);
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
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

    private InvestimentoResponseDTO cadastrar(
            Usuario titular, ContaFinanceira conta, String ticker, String chave
    ) {
        InvestimentoCadastroDTO inicial = new InvestimentoCadastroDTO();
        inicial.setTicker(ticker);
        inicial.setTipoAtivo(TipoAtivo.RENDA_FIXA);
        inicial.setQuantidade(new BigDecimal("1.00000000"));
        inicial.setPrecoMedio(new BigDecimal("1.0000"));
        inicial.setContaId(conta.getId());
        inicial.setDataCompra(LocalDate.of(2026, 1, 10));
        return investimentoService.cadastrar(titular.getEmail(), inicial, chave);
    }

    private MovimentacaoCadastroDTO movimentacao(
            ContaFinanceira conta, TipoMovimentacao tipo,
            String quantidade, String precoUnitario, int dia
    ) {
        MovimentacaoCadastroDTO dto = new MovimentacaoCadastroDTO();
        dto.setTipo(tipo);
        dto.setQuantidade(new BigDecimal(quantidade));
        dto.setPrecoUnitario(new BigDecimal(precoUnitario));
        dto.setContaId(conta.getId());
        dto.setDataMovimentacao(LocalDateTime.of(2026, 1, dia, 12, 0));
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
