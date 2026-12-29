package com.investmind.service;

import com.investmind.dto.GastoCategoriaDTO;
import com.investmind.dto.LancamentoFinanceiroCadastroDTO;
import com.investmind.dto.LancamentoFinanceiroResponseDTO;
import com.investmind.dto.ResumoFinanceiroMensalDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.Usuario;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.enums.TipoLancamento;
import com.investmind.exception.CategoriaIncompativelException;
import com.investmind.exception.LancamentoNaoEncontradoException;
import com.investmind.exception.LancamentoGerenciadoNaoPodeSerExcluidoException;
import com.investmind.exception.TipoLancamentoManualInvalidoException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.repository.projection.ConsumoCategoriaUsuarioProjection;
import com.investmind.repository.projection.ValorTipoLancamentoProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class LancamentoFinanceiroService {

    private final LancamentoFinanceiroRepository lancamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ParcelaCartaoRepository parcelaRepository;
    private final ContaFinanceiraService contaService;
    private final OrcamentoMensalService orcamentoService;

    public LancamentoFinanceiroService(
            LancamentoFinanceiroRepository lancamentoRepository,
            UsuarioRepository usuarioRepository,
            ParcelaCartaoRepository parcelaRepository,
            ContaFinanceiraService contaService,
            OrcamentoMensalService orcamentoService
    ) {
        this.lancamentoRepository = lancamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.parcelaRepository = parcelaRepository;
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

    @Transactional(readOnly = true)
    public Slice<LancamentoFinanceiroResponseDTO> listarMes(
            String email,
            int ano,
            int mes,
            Pageable pageable
    ) {
        Usuario usuario = buscarUsuario(email);
        PeriodoMensal periodo = criarPeriodo(ano, mes);

        return lancamentoRepository
                .findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDescIdDesc(
                        usuario.getId(),
                        StatusLancamento.CANCELADO,
                        periodo.inicio(),
                        periodo.fim(),
                        pageable
                )
                .map(this::converter);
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

        if (lancamento.getOrigem() != OrigemLancamento.MANUAL
                || (lancamento.getTipo() != TipoLancamento.RECEITA
                        && lancamento.getTipo() != TipoLancamento.DESPESA)
                || lancamento.getTransferencia() != null
                || lancamento.getRecorrencia() != null
                || lancamento.getPagamentoFatura() != null
                || lancamento.getMovimentacao() != null) {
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

        Map<TipoLancamento, BigDecimal> valoresPorTipo =
                new EnumMap<>(TipoLancamento.class);
        for (ValorTipoLancamentoProjection resumo
                : lancamentoRepository.resumirPorTiposNoPeriodo(
                        usuario.getId(),
                        StatusLancamento.EFETIVADO,
                        List.of(
                                TipoLancamento.RECEITA,
                                TipoLancamento.DESPESA,
                                TipoLancamento.INVESTIMENTO,
                                TipoLancamento.RESGATE
                        ),
                        periodo.inicio(),
                        periodo.fim()
                )) {
            valoresPorTipo.put(resumo.getTipo(), valorOuZero(resumo.getValor()));
        }

        BigDecimal receitas = valoresPorTipo.getOrDefault(
                TipoLancamento.RECEITA,
                BigDecimal.ZERO
        );
        BigDecimal despesasConta = valoresPorTipo.getOrDefault(
                TipoLancamento.DESPESA,
                BigDecimal.ZERO
        );

        BigDecimal despesasCartao = valorOuZero(
                parcelaRepository.somarPorUsuarioEVencimento(
                        usuario.getId(),
                        StatusParcelaCartao.CANCELADA,
                        periodo.inicio(),
                        periodo.fim()
                )
        );

        // A despesa do cartão é reconhecida pela competência da parcela.
        // O pagamento da fatura apenas liquida a conta e não é somado de novo.
        BigDecimal despesas = despesasConta.add(despesasCartao);

        // A movimentação grava um lançamento já arredondado a centavos.
        // Somar os produtos não arredondados diverge do saldo da conta.
        BigDecimal aportes = valoresPorTipo.getOrDefault(
                TipoLancamento.INVESTIMENTO,
                BigDecimal.ZERO
        );
        BigDecimal resgates = valoresPorTipo.getOrDefault(
                TipoLancamento.RESGATE,
                BigDecimal.ZERO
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
        adicionarGastos(
                gastos,
                lancamentoRepository.resumirDespesasPorUsuariosECategorias(
                        List.of(usuario.getId()),
                        TipoLancamento.DESPESA,
                        StatusLancamento.EFETIVADO,
                        periodo.inicio(),
                        periodo.fim()
                )
        );
        adicionarGastos(
                gastos,
                parcelaRepository.resumirPorUsuariosCategoriasEVencimento(
                        List.of(usuario.getId()),
                        StatusParcelaCartao.CANCELADA,
                        periodo.inicio(),
                        periodo.fim()
                )
        );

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

    private void adicionarGastos(
            Map<CategoriaFinanceira, BigDecimal> gastos,
            List<ConsumoCategoriaUsuarioProjection> resumos
    ) {
        for (ConsumoCategoriaUsuarioProjection resumo : resumos) {
            gastos.merge(
                    resumo.getCategoria(),
                    valorOuZero(resumo.getValor()),
                    BigDecimal::add
            );
        }
    }

    private BigDecimal valorOuZero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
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
