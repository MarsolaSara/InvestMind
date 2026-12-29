package com.investmind.service;

import com.investmind.dto.ResumoFinanceiroMensalDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.Usuario;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ResumoInvestimentoLedgerIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private LancamentoFinanceiroService service;

    @Test
    void resumoDaCompetenciaSomaCentavosLancadosSomenteDoTitular() {
        // Dados sintéticos no H2 descartável: duas operações com produto
        // bruto de 1,005 debitam 1,01 cada no ledger financeiro.
        Usuario titular = usuario("titular-ledger@email.test");
        Usuario outro = usuario("outro-ledger@email.test");
        ContaFinanceira conta = conta(titular);
        ContaFinanceira contaAlheia = conta(outro);
        lancamento(conta, TipoLancamento.INVESTIMENTO, "1.01",
                LocalDate.of(2026, 1, 10), false);
        lancamento(conta, TipoLancamento.INVESTIMENTO, "1.01",
                LocalDate.of(2026, 1, 11), false);
        lancamento(conta, TipoLancamento.RESGATE, "1.01",
                LocalDate.of(2026, 1, 12), false);
        lancamento(conta, TipoLancamento.RECEITA, "4.00",
                LocalDate.of(2026, 1, 13), false);
        lancamento(conta, TipoLancamento.DESPESA, "0.30",
                LocalDate.of(2026, 1, 14), false);
        lancamento(conta, TipoLancamento.INVESTIMENTO, "99.00",
                LocalDate.of(2026, 1, 15), true);
        lancamento(conta, TipoLancamento.INVESTIMENTO, "100.00",
                LocalDate.of(2026, 2, 1), false);
        lancamento(contaAlheia, TipoLancamento.INVESTIMENTO, "200.00",
                LocalDate.of(2026, 1, 10), false);
        lancamentoRepository.flush();

        ResumoFinanceiroMensalDTO janeiro = service.resumoMensal(
                titular.getEmail(), 2026, 1
        );
        assertEquals(new BigDecimal("2.02"), janeiro.getAportes());
        assertEquals(new BigDecimal("1.01"), janeiro.getResgates());
        assertEquals(new BigDecimal("1.01"), janeiro.getInvestimentoLiquido());
        assertEquals(new BigDecimal("2.69"), janeiro.getSaldoLivre());

        ResumoFinanceiroMensalDTO fevereiro = service.resumoMensal(
                titular.getEmail(), 2026, 2
        );
        assertEquals(new BigDecimal("100.00"), fevereiro.getAportes());
        assertEquals(BigDecimal.ZERO, fevereiro.getResgates());
    }

    private Usuario usuario(String email) {
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário de teste");
        usuario.setEmail(email);
        usuario.setSenha("hash-de-teste");
        usuario.setAtivo(true);
        usuario.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(usuario);
    }

    private ContaFinanceira conta(Usuario usuario) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(usuario);
        conta.setNome("Conta sintética");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contaRepository.saveAndFlush(conta);
    }

    private void lancamento(
            ContaFinanceira conta,
            TipoLancamento tipo,
            String valor,
            LocalDate data,
            boolean cancelado
    ) {
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setUsuario(conta.getUsuario());
        lancamento.setConta(conta);
        lancamento.setTipo(tipo);
        lancamento.setCategoria(null);
        lancamento.setDescricao("Registro sintético para conferência de centavos");
        lancamento.setValor(new BigDecimal(valor));
        lancamento.setDataLancamento(data);
        lancamento.setOrigem(tipo == TipoLancamento.RECEITA
                || tipo == TipoLancamento.DESPESA
                ? OrigemLancamento.MANUAL : OrigemLancamento.INVESTIMENTO);
        lancamento.setStatus(cancelado
                ? StatusLancamento.CANCELADO : StatusLancamento.EFETIVADO);
        lancamentoRepository.save(lancamento);
    }
}
