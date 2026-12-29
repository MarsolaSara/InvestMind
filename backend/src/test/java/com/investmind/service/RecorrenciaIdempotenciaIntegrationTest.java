package com.investmind.service;

import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.RecorrenciaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoContaFinanceira;
import com.investmind.enums.TipoLancamento;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.RecorrenciaFinanceiraRepository;
import com.investmind.repository.UsuarioRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// H2 exclusivo para não disputar create-drop com os demais contextos em cache.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-recorrencia-idempotencia;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RecorrenciaIdempotenciaIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private ContaFinanceiraRepository contaRepository;
    @Autowired private RecorrenciaFinanceiraRepository recorrenciaRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private ContaFinanceiraService contaService;
    @Autowired private RecorrenciaFinanceiraService recorrenciaService;

    @ParameterizedTest
    @EnumSource(value = StatusLancamento.class,
            names = {"EFETIVADO", "CANCELADO"})
    void cursorAtrasadoNaoRecriaOcorrenciaVinculadaSemReferencia(
            StatusLancamento status
    ) {
        LocalDate data = LocalDate.of(2026, 1, 15);
        Usuario usuario = new Usuario();
        usuario.setNome("Titular sintético");
        usuario.setEmail("recorrencia-" + status + "@email.test");
        usuario.setSenha("hash-de-teste");
        usuario.setEmailVerificado(true);
        usuario = usuarioRepository.saveAndFlush(usuario);

        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(usuario);
        conta.setNome("Conta sintética");
        conta.setTipo(TipoContaFinanceira.CORRENTE);
        conta.setSaldoInicial(new BigDecimal("10.00"));
        conta.setDataSaldoInicial(LocalDate.of(2025, 12, 1));
        conta = contaRepository.saveAndFlush(conta);

        RecorrenciaFinanceira recorrencia = new RecorrenciaFinanceira();
        recorrencia.setUsuario(usuario);
        recorrencia.setConta(conta);
        recorrencia.setTipo(TipoLancamento.RECEITA);
        recorrencia.setCategoria(CategoriaFinanceira.SALARIO);
        recorrencia.setDescricao("Receita sintética");
        recorrencia.setValor(new BigDecimal("2.00"));
        recorrencia.setDiaDoMes(15);
        recorrencia.setDataInicio(LocalDate.of(2026, 1, 1));
        recorrencia.setProximaDataGeracao(data);
        recorrencia = recorrenciaRepository.saveAndFlush(recorrencia);

        LancamentoFinanceiro existente = new LancamentoFinanceiro();
        existente.setUsuario(usuario);
        existente.setConta(conta);
        existente.setRecorrencia(recorrencia);
        existente.setTipo(TipoLancamento.RECEITA);
        existente.setCategoria(CategoriaFinanceira.SALARIO);
        existente.setDescricao("Linha sintética vinculada");
        existente.setValor(new BigDecimal("2.00"));
        existente.setDataLancamento(data);
        // Simula registro antigo incoerente apenas no H2; vínculo e data persistem.
        existente.setOrigem(OrigemLancamento.MANUAL);
        if (status == StatusLancamento.CANCELADO) {
            existente.cancelar();
        }
        existente = lancamentoRepository.saveAndFlush(existente);
        long linhasAntes = lancamentoRepository.count();
        BigDecimal saldoAntes = contaService.calcularSaldoAtual(conta);
        assertEquals(status == StatusLancamento.EFETIVADO
                        ? new BigDecimal("12.00") : new BigDecimal("10.00"),
                saldoAntes);

        ResultadoLoteProcessamento resultado = recorrenciaService
                .gerarLotePendenteAte(data, 0L, 10);

        assertEquals(1, resultado.itensProcessados());
        assertEquals(0, resultado.resultados());
        assertEquals(recorrencia.getId().longValue(), resultado.ultimoId());
        RecorrenciaFinanceira avancada = recorrenciaRepository.findByIdAndUsuarioId(
                recorrencia.getId(), usuario.getId()).orElseThrow();
        assertEquals(LocalDate.of(2026, 2, 15), avancada.getProximaDataGeracao());
        assertTrue(avancada.getAtiva());
        assertNull(avancada.getDataDesativacao());
        LancamentoFinanceiro persistido = lancamentoRepository.findByIdAndUsuarioId(
                existente.getId(), usuario.getId()).orElseThrow();
        assertEquals(status, persistido.getStatus());
        assertEquals(OrigemLancamento.MANUAL, persistido.getOrigem());
        assertNull(persistido.getReferenciaExterna());
        assertEquals(linhasAntes, lancamentoRepository.count());
        assertEquals(saldoAntes, contaService.calcularSaldoAtual(conta));

        ResultadoLoteProcessamento segunda = recorrenciaService
                .gerarLotePendenteAte(data, 0L, 10);
        assertEquals(0, segunda.itensProcessados());
        assertEquals(0, segunda.resultados());
        assertEquals(linhasAntes, lancamentoRepository.count());
    }
}
