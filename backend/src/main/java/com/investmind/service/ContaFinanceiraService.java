package com.investmind.service;

import com.investmind.dto.ContaFinanceiraAtualizacaoDTO;
import com.investmind.dto.ContaFinanceiraCadastroDTO;
import com.investmind.dto.ContaFinanceiraResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoLancamento;
import com.investmind.enums.TipoNotificacao;
import com.investmind.exception.ContaFinanceiraJaExisteException;
import com.investmind.exception.ContaFinanceiraComSaldoException;
import com.investmind.exception.ContaFinanceiraNaoEncontradaException;
import com.investmind.exception.DataLancamentoInvalidaException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.ContaFinanceiraRepository;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.repository.projection.SaldoContaProjection;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ContaFinanceiraService {

    private static final List<TipoLancamento> TIPOS_CREDITO = List.of(
            TipoLancamento.RECEITA,
            TipoLancamento.TRANSFERENCIA_ENTRADA,
            TipoLancamento.RESGATE
    );

    private static final List<TipoLancamento> TIPOS_DEBITO = List.of(
            TipoLancamento.DESPESA,
            TipoLancamento.TRANSFERENCIA_SAIDA,
            TipoLancamento.INVESTIMENTO,
            TipoLancamento.PAGAMENTO_FATURA
    );

    private static final List<TipoLancamento> TIPOS_SALDO = List.of(
            TipoLancamento.RECEITA,
            TipoLancamento.TRANSFERENCIA_ENTRADA,
            TipoLancamento.RESGATE,
            TipoLancamento.DESPESA,
            TipoLancamento.TRANSFERENCIA_SAIDA,
            TipoLancamento.INVESTIMENTO,
            TipoLancamento.PAGAMENTO_FATURA
    );

    private final ContaFinanceiraRepository contaRepository;
    private final LancamentoFinanceiroRepository lancamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoService notificacaoService;

    public ContaFinanceiraService(
            ContaFinanceiraRepository contaRepository,
            LancamentoFinanceiroRepository lancamentoRepository,
            UsuarioRepository usuarioRepository,
            NotificacaoService notificacaoService
    ) {
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacaoService = notificacaoService;
    }

    @Transactional
    public ContaFinanceiraResponseDTO cadastrar(
            String email,
            ContaFinanceiraCadastroDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);
        String nome = normalizarTexto(dto.getNome());

        if (contaRepository.existsByUsuarioIdAndNomeIgnoreCase(
                usuario.getId(),
                nome
        )) {
            throw new ContaFinanceiraJaExisteException(nome);
        }

        ContaFinanceira conta = new ContaFinanceira();
        conta.setUsuario(usuario);
        conta.setNome(nome);
        conta.setTipo(dto.getTipo());
        conta.setInstituicao(normalizarTextoOpcional(dto.getInstituicao()));
        conta.setSaldoInicial(dto.getSaldoInicial());
        conta.setDataSaldoInicial(dto.getDataSaldoInicial());
        conta.setIncluirPatrimonio(
                dto.getIncluirPatrimonio() == null
                        ? true
                        : dto.getIncluirPatrimonio()
        );

        ContaFinanceira salva = contaRepository.save(conta);
        notificarSaldoNegativoSeNecessario(salva, dto.getSaldoInicial());

        return converter(salva, dto.getSaldoInicial());
    }

    @Transactional(readOnly = true)
    public List<ContaFinanceiraResponseDTO> listar(String email) {
        Usuario usuario = buscarUsuario(email);
        LocalDate hoje = LocalDate.now();
        List<ContaFinanceira> contas = contaRepository
                .findByUsuarioIdAndAtivaTrueOrderByNomeAsc(usuario.getId());
        Map<Long, BigDecimal> saldos = calcularSaldos(contas, hoje);

        return contas.stream()
                .map(conta -> converter(conta, saldos.get(conta.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public ContaFinanceiraResponseDTO buscarPorId(
            String email,
            Long id
    ) {
        Usuario usuario = buscarUsuario(email);
        ContaFinanceira conta = buscarContaDoUsuario(usuario.getId(), id);

        return converter(conta, calcularSaldo(conta, LocalDate.now()));
    }

    @Transactional
    public ContaFinanceiraResponseDTO atualizar(
            String email,
            Long id,
            ContaFinanceiraAtualizacaoDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);
        ContaFinanceira conta = buscarContaDoUsuario(usuario.getId(), id);
        String nome = normalizarTexto(dto.getNome());

        if (contaRepository.existsByUsuarioIdAndNomeIgnoreCaseAndIdNot(
                usuario.getId(),
                nome,
                id
        )) {
            throw new ContaFinanceiraJaExisteException(nome);
        }

        conta.setNome(nome);
        conta.setTipo(dto.getTipo());
        conta.setInstituicao(normalizarTextoOpcional(dto.getInstituicao()));
        conta.setIncluirPatrimonio(
                dto.getIncluirPatrimonio() == null
                        ? true
                        : dto.getIncluirPatrimonio()
        );

        ContaFinanceira salva = contaRepository.save(conta);
        return converter(salva, calcularSaldo(salva, LocalDate.now()));
    }

    @Transactional
    public void desativar(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        ContaFinanceira conta = buscarContaDoUsuario(usuario.getId(), id);

        BigDecimal saldoAtual = calcularSaldoAtual(conta);
        if (saldoAtual.compareTo(BigDecimal.ZERO) != 0) {
            throw new ContaFinanceiraComSaldoException(saldoAtual);
        }

        conta.desativar();
        contaRepository.save(conta);
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularSaldoAtual(ContaFinanceira conta) {
        return calcularSaldo(conta, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularSaldo(
            ContaFinanceira conta,
            LocalDate ate
    ) {
        return calcularSaldos(List.of(conta), ate).get(conta.getId());
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularSaldoTotalAtual(List<ContaFinanceira> contas) {
        return calcularSaldos(contas, LocalDate.now())
                .values()
                .stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private Map<Long, BigDecimal> calcularSaldos(
            List<ContaFinanceira> contas,
            LocalDate ate
    ) {
        if (contas.isEmpty()) {
            return Collections.emptyMap();
        }

        contas.stream()
                .filter(conta -> ate.isBefore(conta.getDataSaldoInicial()))
                .findFirst()
                .ifPresent(conta -> {
                    throw new DataLancamentoInvalidaException();
                });

        List<Long> ids = contas.stream()
                .map(ContaFinanceira::getId)
                .toList();
        Map<Long, BigDecimal> movimentacoes = new HashMap<>();

        for (SaldoContaProjection resumo
                : lancamentoRepository.resumirSaldosPorContas(
                        ids,
                        StatusLancamento.EFETIVADO,
                        TIPOS_CREDITO,
                        TIPOS_SALDO,
                        ate
                )) {
            movimentacoes.put(
                    resumo.getContaId(),
                    valorOuZero(resumo.getSaldoMovimentacoes())
            );
        }

        Map<Long, BigDecimal> saldos = new HashMap<>();
        for (ContaFinanceira conta : contas) {
            BigDecimal saldo = conta.getSaldoInicial()
                    .add(movimentacoes.getOrDefault(
                            conta.getId(),
                            BigDecimal.ZERO
                    ))
                    .setScale(2, RoundingMode.HALF_UP);
            saldos.put(conta.getId(), saldo);
        }
        return saldos;
    }

    public void validarDataLancamento(
            ContaFinanceira conta,
            LocalDate data
    ) {
        if (data.isBefore(conta.getDataSaldoInicial())) {
            throw new DataLancamentoInvalidaException();
        }
    }

    public ContaFinanceira buscarContaDoUsuario(
            Long usuarioId,
            Long contaId
    ) {
        return contaRepository
                .findByIdAndUsuarioId(contaId, usuarioId)
                .filter(conta -> Boolean.TRUE.equals(conta.getAtiva()))
                .orElseThrow(
                        () -> new ContaFinanceiraNaoEncontradaException(contaId)
                );
    }

    public void notificarSaldoNegativoSeNecessario(
            ContaFinanceira conta,
            BigDecimal saldo
    ) {
        if (saldo.compareTo(BigDecimal.ZERO) < 0) {
            notificacaoService.criar(
                    conta.getUsuario(),
                    "Saldo negativo em " + conta.getNome(),
                    "A conta \"" + conta.getNome()
                            + "\" está com saldo de R$ "
                            + saldo.setScale(2, RoundingMode.HALF_UP) + ".",
                    TipoNotificacao.ALERTA
            );
        }
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository
                .findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    private ContaFinanceiraResponseDTO converter(
            ContaFinanceira conta,
            BigDecimal saldoAtual
    ) {
        return new ContaFinanceiraResponseDTO(
                conta.getId(),
                conta.getNome(),
                conta.getTipo(),
                conta.getInstituicao(),
                conta.getSaldoInicial(),
                conta.getDataSaldoInicial(),
                saldoAtual,
                conta.getIncluirPatrimonio(),
                conta.getAtiva(),
                conta.getDataCriacao()
        );
    }

    private BigDecimal valorOuZero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private String normalizarTexto(String valor) {
        return valor.trim();
    }

    private String normalizarTextoOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }
}
