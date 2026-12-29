package com.investmind.service;

import com.investmind.dto.MetaFinanceiraCadastroDTO;
import com.investmind.dto.MetaFinanceiraResponseDTO;
import com.investmind.entity.Usuario;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.MetaFinanceiraRepository;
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

// Metas são planejamento manual: os valores sintéticos ficam apenas neste H2.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:investmind-meta-valor-mensal;MODE=Oracle;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=true")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MetaFinanceiraValorMensalIntegrationTest {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private MetaFinanceiraRepository metaRepository;
    @Autowired private LancamentoFinanceiroRepository lancamentoRepository;
    @Autowired private MetaFinanceiraService metaService;

    @Test
    void sugestaoMensalDeveCobrirCentavoRestanteNaCriacaoEAtualizacao() {
        Usuario titular = usuario("meta-mensal-tres-meses@email.test");
        MetaFinanceiraResponseDTO criada = metaService.cadastrar(
                titular.getEmail(), pedido("100.00", "0.00", 3));

        assertFalse(criada.getConcluida());
        assertEquals(3L, criada.getMesesRestantes());
        assertEquals(new BigDecimal("100.00"), criada.getValorRestante());
        assertEquals(new BigDecimal("33.34"), criada.getValorMensalNecessario());
        assertTrue(criada.getValorMensalNecessario()
                .multiply(BigDecimal.valueOf(criada.getMesesRestantes()))
                .compareTo(criada.getValorRestante()) >= 0);
        assertEquals(criada.getValorMensalNecessario(), metaService
                .buscarPorId(titular.getEmail(), criada.getId())
                .getValorMensalNecessario());

        MetaFinanceiraResponseDTO atualizada = metaService.atualizarValor(
                titular.getEmail(), criada.getId(), new BigDecimal("30.00"));
        assertFalse(atualizada.getConcluida());
        assertEquals(new BigDecimal("70.00"), atualizada.getValorRestante());
        assertEquals(new BigDecimal("23.34"), atualizada.getValorMensalNecessario());
        assertTrue(atualizada.getValorMensalNecessario()
                .multiply(BigDecimal.valueOf(atualizada.getMesesRestantes()))
                .compareTo(atualizada.getValorRestante()) >= 0);
        assertEquals(atualizada.getValorMensalNecessario(), metaService
                .listar(titular.getEmail()).getFirst().getValorMensalNecessario());
        assertEquals(new BigDecimal("30.00"), metaRepository
                .findByIdAndUsuarioId(criada.getId(), titular.getId())
                .orElseThrow().getValorAtual());
        assertEquals(0L, lancamentoRepository.count());
    }

    @Test
    void metaPendenteDeUmCentavoNaoSugereZeroPorMes() {
        Usuario titular = usuario("meta-mensal-um-centavo@email.test");
        MetaFinanceiraResponseDTO criada = metaService.cadastrar(
                titular.getEmail(), pedido("0.01", "0.00", 4));

        assertFalse(criada.getConcluida());
        assertEquals(4L, criada.getMesesRestantes());
        assertEquals(new BigDecimal("0.01"), criada.getValorRestante());
        assertEquals(new BigDecimal("0.01"), criada.getValorMensalNecessario());
        assertEquals(criada.getValorMensalNecessario(), metaService
                .buscarPorId(titular.getEmail(), criada.getId())
                .getValorMensalNecessario());
        assertEquals(0L, lancamentoRepository.count());
    }

    @Test
    void divisaoExataEObjetivoConcluidoPreservamZeroESemArredondamentoExtra() {
        Usuario titular = usuario("meta-mensal-divisao-exata@email.test");
        MetaFinanceiraResponseDTO criada = metaService.cadastrar(
                titular.getEmail(), pedido("100.00", "0.00", 4));

        assertEquals(new BigDecimal("25.00"), criada.getValorMensalNecessario());
        assertFalse(criada.getConcluida());

        MetaFinanceiraResponseDTO concluida = metaService.atualizarValor(
                titular.getEmail(), criada.getId(), new BigDecimal("100.00"));
        assertTrue(concluida.getConcluida());
        assertEquals(new BigDecimal("0.00"), concluida.getValorRestante());
        assertEquals(new BigDecimal("0.00"), concluida.getValorMensalNecessario());
        assertEquals(0L, lancamentoRepository.count());
    }

    private Usuario usuario(String email) {
        Usuario titular = new Usuario();
        titular.setNome("Titular sintético");
        titular.setEmail(email);
        titular.setSenha("hash-de-teste");
        titular.setEmailVerificado(true);
        return usuarioRepository.saveAndFlush(titular);
    }

    private MetaFinanceiraCadastroDTO pedido(
            String alvo, String atual, int meses
    ) {
        MetaFinanceiraCadastroDTO dto = new MetaFinanceiraCadastroDTO();
        dto.setNome("Meta sintética");
        dto.setValorAlvo(new BigDecimal(alvo));
        dto.setValorAtual(new BigDecimal(atual));
        dto.setDataLimite(LocalDate.now().withDayOfMonth(1).plusMonths(meses));
        return dto;
    }
}
