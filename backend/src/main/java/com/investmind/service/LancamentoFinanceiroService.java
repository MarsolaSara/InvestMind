package com.investmind.service;

import com.investmind.dto.GastoCategoriaDTO;
import com.investmind.dto.LancamentoFinanceiroCadastroDTO;
import com.investmind.dto.LancamentoFinanceiroResponseDTO;
import com.investmind.dto.ResumoFinanceiroMensalDTO;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.Usuario;
import com.investmind.exception.LancamentoNaoEncontradoException;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import com.investmind.entity.Movimentacao;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.enums.CategoriaFinanceira;

import java.util.HashMap;
import java.util.Map;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;

@Service
public class LancamentoFinanceiroService {

    private final LancamentoFinanceiroRepository lancamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final MovimentacaoRepository movimentacaoRepository;

    public LancamentoFinanceiroService(
            LancamentoFinanceiroRepository lancamentoRepository,
            UsuarioRepository usuarioRepository,
            MovimentacaoRepository movimentacaoRepository
    ) {
        this.lancamentoRepository = lancamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.movimentacaoRepository = movimentacaoRepository;
    }

    public LancamentoFinanceiroResponseDTO cadastrar(
            String email,
            LancamentoFinanceiroCadastroDTO dto
    ) {

        Usuario usuario = buscarUsuario(email);

        LancamentoFinanceiro lancamento =
                new LancamentoFinanceiro();

        lancamento.setUsuario(usuario);
        lancamento.setTipo(dto.getTipo());
        lancamento.setCategoria(dto.getCategoria());
        lancamento.setDescricao(dto.getDescricao());
        lancamento.setValor(dto.getValor());
        lancamento.setDataLancamento(
                dto.getDataLancamento()
        );

        LancamentoFinanceiro salvo =
                lancamentoRepository.save(lancamento);

        return converter(salvo);
    }

    public List<LancamentoFinanceiroResponseDTO> listarMes(
            String email,
            int ano,
            int mes
    ) {

        Usuario usuario = buscarUsuario(email);

        LocalDate inicio =
                LocalDate.of(
                        ano,
                        mes,
                        1
                );

        LocalDate fim =
                inicio.withDayOfMonth(
                        inicio.lengthOfMonth()
                );

        return lancamentoRepository
                .findByUsuarioIdAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                        usuario.getId(),
                        inicio,
                        fim
                )
                .stream()
                .map(this::converter)
                .toList();
    }

    public void excluir(
            String email,
            Long id
    ) {

        Usuario usuario = buscarUsuario(email);

        LancamentoFinanceiro lancamento =
                lancamentoRepository
                        .findByIdAndUsuarioId(
                                id,
                                usuario.getId()
                        )
                        .orElseThrow(
                                () ->
                                        new LancamentoNaoEncontradoException(
                                                id
                                        )
                        );

        lancamentoRepository.delete(lancamento);
    }

    private Usuario buscarUsuario(String email) {

        return usuarioRepository
                .findByEmail(email)
                .orElseThrow(
                        () -> new RuntimeException(
                                "Usuário autenticado não encontrado"
                        )
                );
    }

    private LancamentoFinanceiroResponseDTO converter(
            LancamentoFinanceiro lancamento
    ) {

        return new LancamentoFinanceiroResponseDTO(
                lancamento.getId(),
                lancamento.getTipo(),
                lancamento.getCategoria(),
                lancamento.getDescricao(),
                lancamento.getValor(),
                lancamento.getDataLancamento()
        );
    }

    public ResumoFinanceiroMensalDTO resumoMensal(
            String email,
            int ano,
            int mes
    ) {

        Usuario usuario = buscarUsuario(email);

        LocalDate inicio =
                LocalDate.of(
                        ano,
                        mes,
                        1
                );

        LocalDate fim =
                inicio.withDayOfMonth(
                        inicio.lengthOfMonth()
                );

        List<LancamentoFinanceiro> lancamentos =
                lancamentoRepository
                        .findByUsuarioIdAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                                usuario.getId(),
                                inicio,
                                fim
                        );

        BigDecimal receitas =
                lancamentos
                        .stream()
                        .filter(l ->
                                l.getTipo()
                                        == TipoLancamento.RECEITA
                        )
                        .map(
                                LancamentoFinanceiro::getValor
                        )
                        .reduce(
                                BigDecimal.ZERO,
                                BigDecimal::add
                        );

        BigDecimal despesas =
                lancamentos
                        .stream()
                        .filter(l ->
                                l.getTipo()
                                        == TipoLancamento.DESPESA
                        )
                        .map(
                                LancamentoFinanceiro::getValor
                        )
                        .reduce(
                                BigDecimal.ZERO,
                                BigDecimal::add
                        );

        LocalDateTime inicioHorario =
                inicio.atStartOfDay();

        LocalDateTime fimHorario =
                fim.plusDays(1)
                        .atStartOfDay()
                        .minusNanos(1);

        List<Movimentacao> compras =
                movimentacaoRepository
                        .findByInvestimentoUsuarioIdAndTipoAndDataMovimentacaoBetween(
                                usuario.getId(),
                                TipoMovimentacao.COMPRA,
                                inicioHorario,
                                fimHorario
                        );

        BigDecimal aportes =
                compras
                        .stream()
                        .map(m ->
                                m.getQuantidade()
                                        .multiply(
                                                m.getPrecoUnitario()
                                        )
                        )
                        .reduce(
                                BigDecimal.ZERO,
                                BigDecimal::add
                        );

        List<Movimentacao> vendas =
                movimentacaoRepository
                        .findByInvestimentoUsuarioIdAndTipoAndDataMovimentacaoBetween(
                                usuario.getId(),
                                TipoMovimentacao.VENDA,
                                inicioHorario,
                                fimHorario
                        );

        BigDecimal resgates =
                vendas
                        .stream()
                        .map(m ->
                                m.getQuantidade()
                                        .multiply(
                                                m.getPrecoUnitario()
                                        )
                        )
                        .reduce(
                                BigDecimal.ZERO,
                                BigDecimal::add
                        );

        BigDecimal investimentoLiquido =
                aportes.subtract(
                        resgates
                );

        BigDecimal saldoLivre =
                receitas
                        .subtract(despesas)
                        .subtract(aportes)
                        .add(resgates);

        return new ResumoFinanceiroMensalDTO(
                ano,
                mes,
                receitas,
                despesas,
                aportes,
                resgates,
                investimentoLiquido,
                saldoLivre
        );

    }

    public List<GastoCategoriaDTO> gastosPorCategoria(
            String email,
            int ano,
            int mes
    ) {

        Usuario usuario = buscarUsuario(email);

        LocalDate inicio =
                LocalDate.of(
                        ano,
                        mes,
                        1
                );

        LocalDate fim =
                inicio.withDayOfMonth(
                        inicio.lengthOfMonth()
                );

        List<LancamentoFinanceiro> lancamentos =
                lancamentoRepository
                        .findByUsuarioIdAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                                usuario.getId(),
                                inicio,
                                fim
                        );

        Map<CategoriaFinanceira, BigDecimal> gastos =
                new HashMap<>();

        for (LancamentoFinanceiro lancamento : lancamentos) {

            if (
                    lancamento.getTipo()
                            == TipoLancamento.DESPESA
            ) {

                gastos.merge(
                        lancamento.getCategoria(),
                        lancamento.getValor(),
                        BigDecimal::add
                );
            }
        }

        return gastos
                .entrySet()
                .stream()
                .map(entry ->
                        new GastoCategoriaDTO(
                                entry.getKey(),
                                entry.getValue()
                        )
                )
                .toList();
    }
}