package com.investmind.service;

import com.investmind.dto.TransferenciaCadastroDTO;
import com.investmind.dto.TransferenciaResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.TransferenciaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.StatusTransferencia;
import com.investmind.enums.TipoLancamento;
import com.investmind.exception.ContasTransferenciaIguaisException;
import com.investmind.exception.TransferenciaInconsistenteException;
import com.investmind.exception.TransferenciaNaoEncontradaException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.TransferenciaFinanceiraRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Service
public class TransferenciaFinanceiraService {

    private static final String DESCRICAO_PADRAO = "Transferência entre contas";

    private final TransferenciaFinanceiraRepository transferenciaRepository;
    private final LancamentoFinanceiroRepository lancamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ContaFinanceiraService contaService;

    public TransferenciaFinanceiraService(
            TransferenciaFinanceiraRepository transferenciaRepository,
            LancamentoFinanceiroRepository lancamentoRepository,
            UsuarioRepository usuarioRepository,
            ContaFinanceiraService contaService
    ) {
        this.transferenciaRepository = transferenciaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.contaService = contaService;
    }

    @Transactional
    public TransferenciaResponseDTO cadastrar(
            String email,
            TransferenciaCadastroDTO dto
    ) {
        if (dto.getContaOrigemId().equals(dto.getContaDestinoId())) {
            throw new ContasTransferenciaIguaisException();
        }

        Usuario usuario = buscarUsuario(email);
        ContaFinanceira origem = contaService.buscarContaDoUsuario(
                usuario.getId(),
                dto.getContaOrigemId()
        );
        ContaFinanceira destino = contaService.buscarContaDoUsuario(
                usuario.getId(),
                dto.getContaDestinoId()
        );

        contaService.validarDataLancamento(origem, dto.getDataTransferencia());
        contaService.validarDataLancamento(destino, dto.getDataTransferencia());

        TransferenciaFinanceira transferencia = new TransferenciaFinanceira();
        transferencia.setUsuario(usuario);
        transferencia.setContaOrigem(origem);
        transferencia.setContaDestino(destino);
        transferencia.setValor(dto.getValor());
        transferencia.setDescricao(normalizarDescricao(dto.getDescricao()));
        transferencia.setDataTransferencia(dto.getDataTransferencia());

        TransferenciaFinanceira salva = transferenciaRepository.save(transferencia);

        LancamentoFinanceiro saida = criarLancamento(
                salva,
                origem,
                TipoLancamento.TRANSFERENCIA_SAIDA,
                "SAIDA"
        );

        LancamentoFinanceiro entrada = criarLancamento(
                salva,
                destino,
                TipoLancamento.TRANSFERENCIA_ENTRADA,
                "ENTRADA"
        );

        lancamentoRepository.saveAll(List.of(saida, entrada));
        notificarSaldosNegativos(origem, destino);

        return converter(salva);
    }

    @Transactional(readOnly = true)
    public List<TransferenciaResponseDTO> listarMes(
            String email,
            int ano,
            int mes
    ) {
        Usuario usuario = buscarUsuario(email);
        LocalDate inicio = LocalDate.of(ano, mes, 1);
        LocalDate fim = inicio.withDayOfMonth(inicio.lengthOfMonth());

        return transferenciaRepository
                .findByUsuarioIdAndStatusNotAndDataTransferenciaBetweenOrderByDataTransferenciaDesc(
                        usuario.getId(),
                        StatusTransferencia.CANCELADA,
                        inicio,
                        fim
                )
                .stream()
                .map(this::converter)
                .toList();
    }

    @Transactional(readOnly = true)
    public Slice<TransferenciaResponseDTO> listarMes(
            String email,
            int ano,
            int mes,
            Pageable pageable
    ) {
        Usuario usuario = buscarUsuario(email);
        LocalDate inicio = LocalDate.of(ano, mes, 1);
        LocalDate fim = inicio.withDayOfMonth(inicio.lengthOfMonth());

        return transferenciaRepository
                .findByUsuarioIdAndStatusNotAndDataTransferenciaBetweenOrderByDataTransferenciaDescIdDesc(
                        usuario.getId(),
                        StatusTransferencia.CANCELADA,
                        inicio,
                        fim,
                        pageable
                )
                .map(this::converter);
    }

    @Transactional(readOnly = true)
    public TransferenciaResponseDTO buscarPorId(
            String email,
            Long id
    ) {
        Usuario usuario = buscarUsuario(email);
        return converter(buscarTransferenciaAtiva(usuario.getId(), id));
    }

    @Transactional
    public void cancelar(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        TransferenciaFinanceira transferencia =
                buscarTransferenciaAtiva(usuario.getId(), id);

        List<LancamentoFinanceiro> lancamentos = lancamentoRepository
                .findByTransferenciaIdAndStatusNot(
                        id,
                        StatusLancamento.CANCELADO
                );

        validarLancamentosParaCancelamento(transferencia, lancamentos);

        lancamentos.forEach(LancamentoFinanceiro::cancelar);
        lancamentoRepository.saveAll(lancamentos);

        transferencia.cancelar();
        transferenciaRepository.save(transferencia);

        notificarSaldosNegativos(
                transferencia.getContaOrigem(),
                transferencia.getContaDestino()
        );
    }

    private LancamentoFinanceiro criarLancamento(
            TransferenciaFinanceira transferencia,
            ContaFinanceira conta,
            TipoLancamento tipo,
            String sufixoReferencia
    ) {
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setUsuario(transferencia.getUsuario());
        lancamento.setConta(conta);
        lancamento.setTransferencia(transferencia);
        lancamento.setTipo(tipo);
        lancamento.setCategoria(null);
        lancamento.setDescricao(transferencia.getDescricao());
        lancamento.setValor(transferencia.getValor());
        lancamento.setDataLancamento(transferencia.getDataTransferencia());
        lancamento.setStatus(StatusLancamento.EFETIVADO);
        lancamento.setOrigem(OrigemLancamento.TRANSFERENCIA);
        lancamento.setReferenciaExterna(
                "TRANSFERENCIA:" + transferencia.getId()
                        + ":" + sufixoReferencia
        );
        return lancamento;
    }

    private void validarLancamentosParaCancelamento(
            TransferenciaFinanceira transferencia,
            List<LancamentoFinanceiro> lancamentos
    ) {
        Long id = transferencia.getId();
        if (lancamentos.size() != 2) {
            throw new TransferenciaInconsistenteException(id);
        }

        boolean encontrouSaida = false;
        boolean encontrouEntrada = false;
        for (LancamentoFinanceiro lancamento : lancamentos) {
            if (lancamento.getStatus() != StatusLancamento.EFETIVADO
                    || lancamento.getOrigem() != OrigemLancamento.TRANSFERENCIA
                    || lancamento.getUsuario() == null
                    || !Objects.equals(lancamento.getUsuario().getId(),
                            transferencia.getUsuario().getId())
                    || lancamento.getConta() == null
                    || lancamento.getValor() == null
                    || lancamento.getValor().compareTo(transferencia.getValor()) != 0
                    || !Objects.equals(lancamento.getDataLancamento(),
                            transferencia.getDataTransferencia())) {
                throw new TransferenciaInconsistenteException(id);
            }

            if (lancamento.getTipo() == TipoLancamento.TRANSFERENCIA_SAIDA) {
                if (encontrouSaida || !Objects.equals(lancamento.getConta().getId(),
                        transferencia.getContaOrigem().getId())) {
                    throw new TransferenciaInconsistenteException(id);
                }
                encontrouSaida = true;
            } else if (lancamento.getTipo()
                    == TipoLancamento.TRANSFERENCIA_ENTRADA) {
                if (encontrouEntrada || !Objects.equals(lancamento.getConta().getId(),
                        transferencia.getContaDestino().getId())) {
                    throw new TransferenciaInconsistenteException(id);
                }
                encontrouEntrada = true;
            } else {
                throw new TransferenciaInconsistenteException(id);
            }
        }

        if (!encontrouSaida || !encontrouEntrada) {
            throw new TransferenciaInconsistenteException(id);
        }
    }

    private void notificarSaldosNegativos(
            ContaFinanceira origem,
            ContaFinanceira destino
    ) {
        BigDecimal saldoOrigem = contaService.calcularSaldoAtual(origem);
        BigDecimal saldoDestino = contaService.calcularSaldoAtual(destino);

        contaService.notificarSaldoNegativoSeNecessario(origem, saldoOrigem);
        contaService.notificarSaldoNegativoSeNecessario(destino, saldoDestino);
    }

    private TransferenciaFinanceira buscarTransferenciaAtiva(
            Long usuarioId,
            Long id
    ) {
        return transferenciaRepository
                .findByIdAndUsuarioId(id, usuarioId)
                .filter(item -> item.getStatus() != StatusTransferencia.CANCELADA)
                .orElseThrow(() -> new TransferenciaNaoEncontradaException(id));
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository
                .findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    private String normalizarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            return DESCRICAO_PADRAO;
        }
        return descricao.trim();
    }

    private TransferenciaResponseDTO converter(
            TransferenciaFinanceira transferencia
    ) {
        return new TransferenciaResponseDTO(
                transferencia.getId(),
                transferencia.getContaOrigem().getId(),
                transferencia.getContaOrigem().getNome(),
                transferencia.getContaDestino().getId(),
                transferencia.getContaDestino().getNome(),
                transferencia.getValor(),
                transferencia.getDescricao(),
                transferencia.getDataTransferencia(),
                transferencia.getStatus(),
                transferencia.getDataCriacao()
        );
    }
}
