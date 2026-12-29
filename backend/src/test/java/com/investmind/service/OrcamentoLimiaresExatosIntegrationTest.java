package com.investmind.service;

import com.investmind.dto.LancamentoFinanceiroCadastroDTO;
import com.investmind.dto.OrcamentoMensalCadastroDTO;
import com.investmind.dto.OrcamentoMensalResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusOrcamentoMensal;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.NotificacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Sem transação no teste e sem mock de avisos: estado e notificações são reais no H2.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-orcamento-limiares;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class OrcamentoLimiaresExatosIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private NotificacaoRepository notificacaoRepository;
    @Autowired private OrcamentoMensalService orcamentoService;
    @Autowired private LancamentoFinanceiroService lancamentoService;
    @Autowired private ContaFinanceiraService contaService;

    @Test
    void centavoAbaixoDosLimiaresNaoAntecipaStatusOuAviso() {
        Usuario titular = usuario("orcamento-limiares-arredondados@email.test");
        ContaFinanceira conta = conta(titular);
        Long orcamentoId = orcamento(titular, "1000.01").id();

        despesa(titular, conta, "800.00", 10);
        OrcamentoMensalResponseDTO abaixoDeOitenta = estado(titular, orcamentoId);
        assertEquals(new BigDecimal("800.00"), abaixoDeOitenta.valorConsumido());
        assertEquals(new BigDecimal("200.01"), abaixoDeOitenta.valorDisponivel());
        assertEquals(new BigDecimal("80.00"), abaixoDeOitenta.percentualConsumido());
        assertEquals(StatusOrcamentoMensal.DENTRO_DO_LIMITE,
                abaixoDeOitenta.status());
        assertTrue(notificacaoRepository.findByUsuarioIdOrderByDataCriacaoDesc(
                titular.getId()).isEmpty());

        despesa(titular, conta, "200.00", 11);
        OrcamentoMensalResponseDTO abaixoDeCem = estado(titular, orcamentoId);
        assertEquals(new BigDecimal("1000.00"), abaixoDeCem.valorConsumido());
        assertEquals(new BigDecimal("0.01"), abaixoDeCem.valorDisponivel());
        assertEquals(new BigDecimal("100.00"), abaixoDeCem.percentualConsumido());
        assertEquals(StatusOrcamentoMensal.ALERTA, abaixoDeCem.status());
        assertTrue(temAviso(titular, orcamentoId, "80"));
        assertFalse(temAviso(titular, orcamentoId, "100"));
        assertEquals(1, notificacaoRepository.findByUsuarioIdOrderByDataCriacaoDesc(
                titular.getId()).size());

        despesa(titular, conta, "0.01", 12);
        OrcamentoMensalResponseDTO noLimite = estado(titular, orcamentoId);
        assertEquals(new BigDecimal("1000.01"), noLimite.valorConsumido());
        assertEquals(new BigDecimal("0.00"), noLimite.valorDisponivel());
        assertEquals(StatusOrcamentoMensal.EXCEDIDO, noLimite.status());
        assertTrue(temAviso(titular, orcamentoId, "100"));
        assertEquals(2, notificacaoRepository.findByUsuarioIdOrderByDataCriacaoDesc(
                titular.getId()).size());
        assertEquals(new BigDecimal("499.99"), contaService.calcularSaldoAtual(conta));
    }

    @Test
    void centavoDisponivelNaoGeraRiscoAoArredondarPercentualParaCem() {
        Usuario titular = usuario("orcamento-limite-quase-excedido@email.test");
        ContaFinanceira conta = conta(titular);
        Long orcamentoId = orcamento(titular, "1000.01").id();

        despesa(titular, conta, "1000.00", 10);
        OrcamentoMensalResponseDTO abaixoDoLimite = estado(titular, orcamentoId);
        assertEquals(new BigDecimal("0.01"), abaixoDoLimite.valorDisponivel());
        assertEquals(new BigDecimal("100.00"), abaixoDoLimite.percentualConsumido());
        assertEquals(StatusOrcamentoMensal.ALERTA, abaixoDoLimite.status());
        assertTrue(temAviso(titular, orcamentoId, "80"));
        assertFalse(temAviso(titular, orcamentoId, "100"));
        assertEquals(1, notificacaoRepository.findByUsuarioIdOrderByDataCriacaoDesc(
                titular.getId()).size());
        String mensagem = notificacaoRepository.findByUsuarioIdOrderByDataCriacaoDesc(
                titular.getId()).getFirst().getMensagem();
        assertTrue(mensagem.contains("100.00% (arredondado)"));
        assertTrue(mensagem.contains("R$ 1000.00 de R$ 1000.01"));
        assertEquals(new BigDecimal("500.00"), contaService.calcularSaldoAtual(conta));
    }

    @Test
    void limiaresExatosContinuamDisparandoNosValoresCorretos() {
        Usuario titular = usuario("orcamento-limiares-exatos@email.test");
        ContaFinanceira conta = conta(titular);
        Long orcamentoId = orcamento(titular, "1000.00").id();

        despesa(titular, conta, "800.00", 10);
        assertEquals(StatusOrcamentoMensal.ALERTA,
                estado(titular, orcamentoId).status());
        assertTrue(temAviso(titular, orcamentoId, "80"));
        assertFalse(temAviso(titular, orcamentoId, "100"));

        despesa(titular, conta, "200.00", 11);
        assertEquals(StatusOrcamentoMensal.EXCEDIDO,
                estado(titular, orcamentoId).status());
        assertTrue(temAviso(titular, orcamentoId, "100"));
        assertEquals(2, notificacaoRepository.findByUsuarioIdOrderByDataCriacaoDesc(
                titular.getId()).size());
        assertEquals(new BigDecimal("500.00"), contaService.calcularSaldoAtual(conta));
    }

    private OrcamentoMensalResponseDTO estado(Usuario titular, Long orcamentoId) {
        OrcamentoMensalResponseDTO consulta = orcamentoService.buscar(
                titular.getEmail(), orcamentoId);
        OrcamentoMensalResponseDTO lista = orcamentoService.listar(
                titular.getEmail(), 2026, 1).getFirst();
        assertEquals(consulta.status(), lista.status());
        assertEquals(consulta.valorConsumido(), lista.valorConsumido());
        return consulta;
    }

    private boolean temAviso(Usuario titular, Long orcamentoId, String nivel) {
        return notificacaoRepository.existsByUsuarioIdAndCodigoReferencia(
                titular.getId(), "ORCAMENTO:" + orcamentoId + ":" + nivel);
    }

    private Usuario usuario(String email) {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail(email);
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private ContaFinanceira conta(Usuario titular) {
        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(titular);
        conta.setNome("Conta sintética");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal("1500.00"));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        return contaRepository.saveAndFlush(conta);
    }

    private OrcamentoMensalResponseDTO orcamento(Usuario titular, String limite) {
        OrcamentoMensalCadastroDTO dto = new OrcamentoMensalCadastroDTO();
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setAno(2026);
        dto.setMes(1);
        dto.setValorLimite(new BigDecimal(limite));
        return orcamentoService.cadastrar(titular.getEmail(), dto);
    }

    private void despesa(
            Usuario titular, ContaFinanceira conta, String valor, int dia
    ) {
        LancamentoFinanceiroCadastroDTO dto = new LancamentoFinanceiroCadastroDTO();
        dto.setContaId(conta.getId());
        dto.setTipo(TipoLancamento.DESPESA);
        dto.setCategoria(CategoriaFinanceira.EDUCACAO);
        dto.setDescricao("Despesa sintética");
        dto.setValor(new BigDecimal(valor));
        dto.setDataLancamento(LocalDate.of(2026, 1, dia));
        lancamentoService.cadastrar(titular.getEmail(), dto);
    }
}
