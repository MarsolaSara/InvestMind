package com.investmind.service;

import com.investmind.dto.MovimentacaoCadastroDTO;
import com.investmind.dto.MovimentacaoResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Investimento;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.Movimentacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.exception.DataMovimentacaoInvalidaException;
import com.investmind.exception.InvestimentoNaoEncontradoException;
import com.investmind.exception.MovimentacaoRetroativaNaoPermitidaException;
import com.investmind.exception.OperacaoIdempotenteInconsistenteException;
import com.investmind.exception.QuantidadePosicaoExcedidaException;
import com.investmind.exception.SaldoInsuficienteException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.exception.ValorMovimentacaoInvalidoException;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class MovimentacaoService {

    private static final BigDecimal VALOR_MAXIMO_EXCLUSIVO =
            new BigDecimal("100000000000000000");
    private static final BigDecimal QUANTIDADE_MAXIMA_EXCLUSIVA =
            new BigDecimal("100000000000");

    private final MovimentacaoRepository movimentacaoRepository;
    private final InvestimentoRepository investimentoRepository;
    private final LancamentoFinanceiroRepository lancamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ContaFinanceiraService contaService;

    public MovimentacaoService(
            MovimentacaoRepository movimentacaoRepository,
            InvestimentoRepository investimentoRepository,
            LancamentoFinanceiroRepository lancamentoRepository,
            UsuarioRepository usuarioRepository,
            ContaFinanceiraService contaService
    ) {
        this.movimentacaoRepository = movimentacaoRepository;
        this.investimentoRepository = investimentoRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.contaService = contaService;
    }

    @Transactional
    public MovimentacaoResponseDTO registrar(
            String email,
            Long investimentoId,
            MovimentacaoCadastroDTO dto
    ) {
        return registrar(email, investimentoId, dto, null);
    }

    @Transactional
    public MovimentacaoResponseDTO registrar(
            String email,
            Long investimentoId,
            MovimentacaoCadastroDTO dto,
            String chaveIdempotencia
    ) {
        Usuario usuario = buscarUsuario(email);
        Investimento investimento = investimentoRepository
                .buscarAtivoParaAtualizacao(investimentoId, usuario.getId())
                .orElseThrow(
                        () -> new InvestimentoNaoEncontradoException(investimentoId)
                );

        String chaveNormalizada = normalizarChaveIdempotencia(
                chaveIdempotencia
        );
        if (chaveNormalizada != null) {
            Movimentacao existente = movimentacaoRepository
                    .findByInvestimentoIdAndChaveIdempotencia(
                            investimentoId,
                            chaveNormalizada
                    )
                    .orElse(null);
            if (existente != null) {
                validarRepeticaoCompativel(existente, dto);
                return converter(existente);
            }
        }

        LocalDateTime dataMovimentacao = dto.getDataMovimentacao() == null
                ? LocalDateTime.now()
                : dto.getDataMovimentacao();
        validarDataMovimentacao(investimento, dataMovimentacao);

        ContaFinanceira conta = contaService.buscarContaDoUsuario(
                usuario.getId(),
                dto.getContaId()
        );
        contaService.validarDataLancamento(
                conta,
                dataMovimentacao.toLocalDate()
        );

        BigDecimal valorTotal = calcularValorTotal(
                dto.getQuantidade(),
                dto.getPrecoUnitario()
        );
        BigDecimal lucroRealizado = processarPosicao(investimento, dto);
        investimentoRepository.save(investimento);

        Movimentacao movimentacao = new Movimentacao();
        movimentacao.setInvestimento(investimento);
        movimentacao.setConta(conta);
        movimentacao.setTipo(dto.getTipo());
        movimentacao.setQuantidade(dto.getQuantidade());
        movimentacao.setPrecoUnitario(dto.getPrecoUnitario());
        movimentacao.setLucroRealizado(lucroRealizado);
        movimentacao.setDataMovimentacao(dataMovimentacao);
        movimentacao.setChaveIdempotencia(chaveNormalizada);
        Movimentacao salva = movimentacaoRepository.save(movimentacao);

        lancamentoRepository.save(criarLancamento(salva, valorTotal));
        notificarSaldoNegativo(conta);
        return converter(salva);
    }

    @Transactional(readOnly = true)
    public List<MovimentacaoResponseDTO> listar(
            String email,
            Long investimentoId
    ) {
        Usuario usuario = buscarUsuario(email);
        investimentoRepository
                .findByIdAndUsuarioId(investimentoId, usuario.getId())
                .orElseThrow(
                        () -> new InvestimentoNaoEncontradoException(investimentoId)
                );

        return movimentacaoRepository
                .findByInvestimentoIdOrderByDataMovimentacaoDesc(investimentoId)
                .stream()
                .map(this::converter)
                .toList();
    }

    @Transactional(readOnly = true)
    public Slice<MovimentacaoResponseDTO> listar(
            String email,
            Long investimentoId,
            Pageable pageable
    ) {
        Usuario usuario = buscarUsuario(email);
        investimentoRepository
                .findByIdAndUsuarioId(investimentoId, usuario.getId())
                .orElseThrow(
                        () -> new InvestimentoNaoEncontradoException(investimentoId)
                );

        return movimentacaoRepository
                .findByInvestimentoIdOrderByDataMovimentacaoDescIdDesc(
                        investimentoId,
                        pageable
                )
                .map(this::converter);
    }

    private BigDecimal processarPosicao(
            Investimento investimento,
            MovimentacaoCadastroDTO dto
    ) {
        if (dto.getTipo() == TipoMovimentacao.COMPRA) {
            processarCompra(
                    investimento,
                    dto.getQuantidade(),
                    dto.getPrecoUnitario()
            );
            return BigDecimal.ZERO;
        }

        validarVenda(investimento, dto.getQuantidade());
        BigDecimal lucro = calcularLucroVenda(
                investimento,
                dto.getQuantidade(),
                dto.getPrecoUnitario()
        );
        validarFaixaMonetaria(lucro.abs());
        processarVenda(investimento, dto.getQuantidade());
        return lucro;
    }

    private void processarCompra(
            Investimento investimento,
            BigDecimal quantidadeCompra,
            BigDecimal precoCompra
    ) {
        BigDecimal quantidadeAtual = valorOuZero(investimento.getQuantidade());
        BigDecimal precoMedioAtual = valorOuZero(investimento.getPrecoMedio());
        BigDecimal custoAtual = quantidadeAtual.multiply(precoMedioAtual);
        BigDecimal custoNovaCompra = quantidadeCompra.multiply(precoCompra);
        BigDecimal novaQuantidade = quantidadeAtual.add(quantidadeCompra);
        // A coluna da posição é NUMBER(19, 8); @Digits valida a operação
        // individual, não a soma com a quantidade que já está registrada.
        if (novaQuantidade.compareTo(QUANTIDADE_MAXIMA_EXCLUSIVA) >= 0) {
            throw new QuantidadePosicaoExcedidaException();
        }
        BigDecimal novoPrecoMedio = custoAtual
                .add(custoNovaCompra)
                .divide(novaQuantidade, 4, RoundingMode.HALF_UP);

        investimento.setQuantidade(novaQuantidade);
        investimento.setPrecoMedio(novoPrecoMedio);
    }

    private void validarVenda(
            Investimento investimento,
            BigDecimal quantidadeVenda
    ) {
        BigDecimal quantidadeAtual = valorOuZero(investimento.getQuantidade());
        if (quantidadeVenda.compareTo(quantidadeAtual) > 0) {
            throw new SaldoInsuficienteException();
        }
    }

    private BigDecimal calcularLucroVenda(
            Investimento investimento,
            BigDecimal quantidadeVenda,
            BigDecimal precoVenda
    ) {
        BigDecimal precoMedio = valorOuZero(investimento.getPrecoMedio());
        return precoVenda
                .subtract(precoMedio)
                .multiply(quantidadeVenda)
                .setScale(4, RoundingMode.HALF_UP);
    }

    private void processarVenda(
            Investimento investimento,
            BigDecimal quantidadeVenda
    ) {
        BigDecimal novaQuantidade = investimento.getQuantidade()
                .subtract(quantidadeVenda);
        investimento.setQuantidade(novaQuantidade);
        if (novaQuantidade.compareTo(BigDecimal.ZERO) == 0) {
            investimento.setPrecoMedio(BigDecimal.ZERO);
        }
    }

    private void validarDataMovimentacao(
            Investimento investimento,
            LocalDateTime dataMovimentacao
    ) {
        if (dataMovimentacao.isAfter(LocalDateTime.now())) {
            throw new DataMovimentacaoInvalidaException();
        }

        movimentacaoRepository
                .findTopByInvestimentoIdOrderByDataMovimentacaoDescIdDesc(
                        investimento.getId()
                )
                .map(Movimentacao::getDataMovimentacao)
                .filter(dataMovimentacao::isBefore)
                .ifPresent(ultimaData -> {
                    throw new MovimentacaoRetroativaNaoPermitidaException();
                });
    }

    private BigDecimal calcularValorTotal(
            BigDecimal quantidade,
            BigDecimal precoUnitario
    ) {
        BigDecimal total = quantidade
                .multiply(precoUnitario)
                .setScale(2, RoundingMode.HALF_UP);
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValorMovimentacaoInvalidoException();
        }
        validarFaixaMonetaria(total);
        return total;
    }

    private void validarFaixaMonetaria(BigDecimal valor) {
        if (valor.compareTo(VALOR_MAXIMO_EXCLUSIVO) >= 0) {
            throw new ValorMovimentacaoInvalidoException();
        }
    }

    private LancamentoFinanceiro criarLancamento(
            Movimentacao movimentacao,
            BigDecimal valorTotal
    ) {
        boolean compra = movimentacao.getTipo() == TipoMovimentacao.COMPRA;
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setUsuario(movimentacao.getInvestimento().getUsuario());
        lancamento.setConta(movimentacao.getConta());
        lancamento.setMovimentacao(movimentacao);
        lancamento.setTipo(
                compra ? TipoLancamento.INVESTIMENTO : TipoLancamento.RESGATE
        );
        lancamento.setCategoria(null);
        lancamento.setDescricao(
                (compra ? "Compra de " : "Venda de ")
                        + movimentacao.getInvestimento().getTicker()
        );
        lancamento.setValor(valorTotal);
        lancamento.setDataLancamento(
                movimentacao.getDataMovimentacao().toLocalDate()
        );
        lancamento.setStatus(StatusLancamento.EFETIVADO);
        lancamento.setOrigem(OrigemLancamento.INVESTIMENTO);
        lancamento.setReferenciaExterna(
                "INVESTIMENTO:" + movimentacao.getId()
                        + ":" + movimentacao.getTipo()
        );
        return lancamento;
    }

    private void notificarSaldoNegativo(ContaFinanceira conta) {
        BigDecimal saldo = contaService.calcularSaldoAtual(conta);
        contaService.notificarSaldoNegativoSeNecessario(conta, saldo);
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    private BigDecimal valorOuZero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private String normalizarChaveIdempotencia(String chave) {
        if (chave == null || chave.isBlank()) {
            return null;
        }
        String normalizada = chave.trim();
        if (!normalizada.matches("[A-Za-z0-9._:-]{8,64}")) {
            throw new IllegalArgumentException(
                    "Chave de idempotência inválida"
            );
        }
        return normalizada;
    }

    private void validarRepeticaoCompativel(
            Movimentacao existente,
            MovimentacaoCadastroDTO dto
    ) {
        boolean mesmaOperacao = existente.getTipo() == dto.getTipo()
                && comparar(existente.getQuantidade(), dto.getQuantidade())
                && comparar(existente.getPrecoUnitario(), dto.getPrecoUnitario())
                && Objects.equals(
                        existente.getConta().getId(),
                        dto.getContaId()
                )
                && (dto.getDataMovimentacao() == null
                || existente.getDataMovimentacao().equals(
                        dto.getDataMovimentacao()
                ));

        if (!mesmaOperacao) {
            throw new OperacaoIdempotenteInconsistenteException();
        }
    }

    private boolean comparar(BigDecimal primeiro, BigDecimal segundo) {
        return primeiro != null
                && segundo != null
                && primeiro.compareTo(segundo) == 0;
    }

    private MovimentacaoResponseDTO converter(Movimentacao movimentacao) {
        BigDecimal valorTotal = movimentacao.getQuantidade()
                .multiply(movimentacao.getPrecoUnitario())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal lucroRealizado = valorOuZero(
                movimentacao.getLucroRealizado()
        ).setScale(2, RoundingMode.HALF_UP);

        return new MovimentacaoResponseDTO(
                movimentacao.getId(),
                movimentacao.getTipo(),
                movimentacao.getQuantidade(),
                movimentacao.getPrecoUnitario(),
                valorTotal,
                lucroRealizado,
                movimentacao.getDataMovimentacao(),
                movimentacao.getConta().getId(),
                movimentacao.getConta().getNome()
        );
    }
}
