package com.investmind.service;

import com.investmind.dto.GastoCategoriaDTO;
import com.investmind.dto.LancamentoFinanceiroCadastroDTO;
import com.investmind.dto.LancamentoFinanceiroResponseDTO;
import com.investmind.dto.ResumoFinanceiroMensalDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.Movimentacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.exception.CategoriaIncompativelException;
import com.investmind.exception.LancamentoNaoEncontradoException;
import com.investmind.exception.LancamentoGerenciadoNaoPodeSerExcluidoException;
import com.investmind.exception.TipoLancamentoManualInvalidoException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class LancamentoFinanceiroService {

    private final LancamentoFinanceiroRepository lancamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final ContaFinanceiraService contaService;
    private final OrcamentoMensalService orcamentoService;

    public LancamentoFinanceiroService(
            LancamentoFinanceiroRepository lancamentoRepository,
            UsuarioRepository usuarioRepository,
            MovimentacaoRepository movimentacaoRepository,
            ContaFinanceiraService contaService,
            OrcamentoMensalService orcamentoService
    ) {
        this.lancamentoRepository = lancamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.contaService = contaService;
        this.orcamentoService = orcamentoService;
    }

    @Transactional
    public LancamentoFinanceiroResponseDTO cadastrar(
            String email,
            LancamentoFinanceiroCadastroDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);
        validarLancamentoManual(dto);

        ContaFinanceira conta = contaService.buscarContaDoUsuario(
                usuario.getId(),
                dto.getContaId()
        );

        contaService.validarDataLancamento(
                conta,
                dto.getDataLancamento()
        );

        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setUsuario(usuario);
        lancamento.setConta(conta);
        lancamento.setTipo(dto.getTipo());
        lancamento.setCategoria(dto.getCategoria());
        lancamento.setDescricao(dto.getDescricao().trim());
        lancamento.setValor(dto.getValor());
        lancamento.setDataLancamento(dto.getDataLancamento());
        lancamento.setStatus(StatusLancamento.EFETIVADO);
        lancamento.setOrigem(OrigemLancamento.MANUAL);

        LancamentoFinanceiro salvo = lancamentoRepository.save(lancamento);

        if (salvo.getTipo() == TipoLancamento.DESPESA) {
            orcamentoService.avaliar(
                    usuario.getId(),
                    salvo.getCategoria(),
                    YearMonth.from(salvo.getDataLancamento())
            );
        }

        BigDecimal saldoAtual = contaService.calcularSaldoAtual(conta);
        contaService.notificarSaldoNegativoSeNecessario(conta, saldoAtual);

        return converter(salvo);
    }

    @Transactional(readOnly = true)
    public List<LancamentoFinanceiroResponseDTO> listarMes(
            String email,
            int ano,
            int mes
    ) {
        Usuario usuario = buscarUsuario(email);
        PeriodoMensal periodo = criarPeriodo(ano, mes);

        return buscarLancamentosAtivos(usuario, periodo)
                .stream()
                .map(this::converter)
                .toList();
    }

    @Transactional
    public void excluir(
            String email,
            Long id
    ) {
        Usuario usuario = buscarUsuario(email);

        LancamentoFinanceiro lancamento = lancamentoRepository
                .findByIdAndUsuarioId(id, usuario.getId())
                .filter(item -> item.getStatus() != StatusLancamento.CANCELADO)
                .orElseThrow(() -> new LancamentoNaoEncontradoException(id));

        if (lancamento.getOrigem() != OrigemLancamento.MANUAL) {
            throw new LancamentoGerenciadoNaoPodeSerExcluidoException();
        }

        lancamento.cancelar();
        lancamentoRepository.save(lancamento);

        BigDecimal saldoAtual = contaService.calcularSaldoAtual(
                lancamento.getConta()
        );
        contaService.notificarSaldoNegativoSeNecessario(
                lancamento.getConta(),
                saldoAtual
        );
    }

    @Transactional(readOnly = true)
    public ResumoFinanceiroMensalDTO resumoMensal(
            String email,
            int ano,
            int mes
    ) {
        Usuario usuario = buscarUsuario(email);
        PeriodoMensal periodo = criarPeriodo(ano, mes);

        List<LancamentoFinanceiro> lancamentos =
                buscarLancamentosAtivos(usuario, periodo);

        BigDecimal receitas = somarLancamentosPorTipo(
                lancamentos,
                TipoLancamento.RECEITA
        );

        BigDecimal despesas = somarLancamentosPorTipo(
                lancamentos,
                TipoLancamento.DESPESA
        );

        LocalDateTime inicioHorario = periodo.inicio().atStartOfDay();
        LocalDateTime fimHorario = periodo.fim()
                .plusDays(1)
                .atStartOfDay()
                .minusNanos(1);

        BigDecimal aportes = somarMovimentacoes(
                usuario.getId(),
                TipoMovimentacao.COMPRA,
                inicioHorario,
                fimHorario
        );

        BigDecimal resgates = somarMovimentacoes(
                usuario.getId(),
                TipoMovimentacao.VENDA,
                inicioHorario,
                fimHorario
        );

        BigDecimal investimentoLiquido = aportes.subtract(resgates);
        BigDecimal saldoLivre = receitas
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

    @Transactional(readOnly = true)
    public List<GastoCategoriaDTO> gastosPorCategoria(
            String email,
            int ano,
            int mes
    ) {
        Usuario usuario = buscarUsuario(email);
        PeriodoMensal periodo = criarPeriodo(ano, mes);

        Map<CategoriaFinanceira, BigDecimal> gastos = new HashMap<>();

        for (LancamentoFinanceiro lancamento
                : buscarLancamentosAtivos(usuario, periodo)) {
            if (lancamento.getTipo() == TipoLancamento.DESPESA) {
                gastos.merge(
                        lancamento.getCategoria(),
                        lancamento.getValor(),
                        BigDecimal::add
                );
            }
        }

        return gastos.entrySet()
                .stream()
                .map(entry -> new GastoCategoriaDTO(
                        entry.getKey(),
                        entry.getValue()
                ))
                .toList();
    }

    private void validarLancamentoManual(
            LancamentoFinanceiroCadastroDTO dto
    ) {
        if (dto.getTipo() != TipoLancamento.RECEITA
                && dto.getTipo() != TipoLancamento.DESPESA) {
            throw new TipoLancamentoManualInvalidoException();
        }

        if (!dto.getCategoria().compativelCom(dto.getTipo())) {
            throw new CategoriaIncompativelException();
        }
    }

    private List<LancamentoFinanceiro> buscarLancamentosAtivos(
            Usuario usuario,
            PeriodoMensal periodo
    ) {
        return lancamentoRepository
                .findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDesc(
                        usuario.getId(),
                        StatusLancamento.CANCELADO,
                        periodo.inicio(),
                        periodo.fim()
                );
    }

    private BigDecimal somarLancamentosPorTipo(
            List<LancamentoFinanceiro> lancamentos,
            TipoLancamento tipo
    ) {
        return lancamentos.stream()
                .filter(lancamento -> lancamento.getTipo() == tipo)
                .map(LancamentoFinanceiro::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal somarMovimentacoes(
            Long usuarioId,
            TipoMovimentacao tipo,
            LocalDateTime inicio,
            LocalDateTime fim
    ) {
        List<Movimentacao> movimentacoes = movimentacaoRepository
                .findByInvestimentoUsuarioIdAndTipoAndDataMovimentacaoBetween(
                        usuarioId,
                        tipo,
                        inicio,
                        fim
                );

        return movimentacoes.stream()
                .map(movimentacao -> movimentacao
                        .getQuantidade()
                        .multiply(movimentacao.getPrecoUnitario()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository
                .findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    private LancamentoFinanceiroResponseDTO converter(
            LancamentoFinanceiro lancamento
    ) {
        return new LancamentoFinanceiroResponseDTO(
                lancamento.getId(),
                lancamento.getConta().getId(),
                lancamento.getConta().getNome(),
                lancamento.getTipo(),
                lancamento.getCategoria(),
                lancamento.getDescricao(),
                lancamento.getValor(),
                lancamento.getDataLancamento(),
                lancamento.getStatus(),
                lancamento.getOrigem()
        );
    }

    private PeriodoMensal criarPeriodo(int ano, int mes) {
        LocalDate inicio = LocalDate.of(ano, mes, 1);
        return new PeriodoMensal(
                inicio,
                inicio.withDayOfMonth(inicio.lengthOfMonth())
        );
    }

    private record PeriodoMensal(
            LocalDate inicio,
            LocalDate fim
    ) {
    }
}
