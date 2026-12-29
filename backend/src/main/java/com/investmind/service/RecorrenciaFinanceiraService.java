package com.investmind.service;

import com.investmind.dto.RecorrenciaFinanceiraCadastroDTO;
import com.investmind.dto.RecorrenciaFinanceiraResponseDTO;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.entity.RecorrenciaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoLancamento;
import com.investmind.exception.CategoriaIncompativelException;
import com.investmind.exception.PeriodoRecorrenciaInvalidoException;
import com.investmind.exception.RecorrenciaFinanceiraNaoEncontradaException;
import com.investmind.exception.TipoRecorrenciaInvalidoException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.RecorrenciaFinanceiraRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
public class RecorrenciaFinanceiraService {

    private final RecorrenciaFinanceiraRepository recorrenciaRepository;
    private final LancamentoFinanceiroRepository lancamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ContaFinanceiraService contaService;
    private final OrcamentoMensalService orcamentoService;

    public RecorrenciaFinanceiraService(
            RecorrenciaFinanceiraRepository recorrenciaRepository,
            LancamentoFinanceiroRepository lancamentoRepository,
            UsuarioRepository usuarioRepository,
            ContaFinanceiraService contaService,
            OrcamentoMensalService orcamentoService
    ) {
        this.recorrenciaRepository = recorrenciaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.contaService = contaService;
        this.orcamentoService = orcamentoService;
    }

    @Transactional
    public RecorrenciaFinanceiraResponseDTO cadastrar(
            String email,
            RecorrenciaFinanceiraCadastroDTO dto
    ) {
        validarRegra(dto);

        Usuario usuario = buscarUsuario(email);
        ContaFinanceira conta = contaService.buscarContaDoUsuario(
                usuario.getId(),
                dto.getContaId()
        );

        LocalDate primeiraData = calcularPrimeiraData(
                dto.getDataInicio(),
                dto.getDiaDoMes(),
                LocalDate.now()
        );

        if (dto.getDataFim() != null
                && primeiraData.isAfter(dto.getDataFim())) {
            throw new PeriodoRecorrenciaInvalidoException();
        }

        contaService.validarDataLancamento(conta, primeiraData);

        RecorrenciaFinanceira recorrencia = new RecorrenciaFinanceira();
        recorrencia.setUsuario(usuario);
        recorrencia.setConta(conta);
        recorrencia.setTipo(dto.getTipo());
        recorrencia.setCategoria(dto.getCategoria());
        recorrencia.setDescricao(dto.getDescricao().trim());
        recorrencia.setValor(dto.getValor());
        recorrencia.setDiaDoMes(dto.getDiaDoMes());
        recorrencia.setDataInicio(dto.getDataInicio());
        recorrencia.setDataFim(dto.getDataFim());
        recorrencia.setProximaDataGeracao(primeiraData);

        RecorrenciaFinanceira salva = recorrenciaRepository.save(recorrencia);

        if (!primeiraData.isAfter(LocalDate.now())) {
            gerarOcorrencias(salva, LocalDate.now());
        }

        return converter(salva);
    }

    @Transactional(readOnly = true)
    public List<RecorrenciaFinanceiraResponseDTO> listar(String email) {
        Usuario usuario = buscarUsuario(email);

        return recorrenciaRepository
                .findByUsuarioIdAndAtivaTrueOrderByDescricaoAsc(usuario.getId())
                .stream()
                .map(this::converter)
                .toList();
    }

    @Transactional(readOnly = true)
    public RecorrenciaFinanceiraResponseDTO buscarPorId(
            String email,
            Long id
    ) {
        Usuario usuario = buscarUsuario(email);
        return converter(buscarAtiva(usuario.getId(), id));
    }

    @Transactional
    public void desativar(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        RecorrenciaFinanceira recorrencia = buscarAtiva(usuario.getId(), id);

        recorrencia.desativar();
        recorrenciaRepository.save(recorrencia);
    }

    @Transactional
    public int gerarPendentesAte(LocalDate limite) {
        List<RecorrenciaFinanceira> pendentes = recorrenciaRepository
                .buscarPendentesParaAtualizacao(limite);

        int totalGerado = 0;

        for (RecorrenciaFinanceira recorrencia : pendentes) {
            totalGerado += gerarOcorrencias(recorrencia, limite);
        }

        return totalGerado;
    }

    @Transactional
    public ResultadoLoteProcessamento gerarLotePendenteAte(
            LocalDate limite,
            long aposId,
            int tamanhoLote
    ) {
        List<RecorrenciaFinanceira> pendentes = recorrenciaRepository
                .buscarPendentesParaAtualizacaoAposId(
                        limite,
                        aposId,
                        PageRequest.of(0, tamanhoLote)
                );
        if (pendentes.isEmpty()) {
            return ResultadoLoteProcessamento.vazio(aposId);
        }

        int totalGerado = 0;
        for (RecorrenciaFinanceira recorrencia : pendentes) {
            totalGerado += gerarOcorrencias(recorrencia, limite);
        }

        long ultimoId = pendentes.get(pendentes.size() - 1).getId();
        return new ResultadoLoteProcessamento(
                ultimoId,
                pendentes.size(),
                totalGerado
        );
    }

    private int gerarOcorrencias(
            RecorrenciaFinanceira recorrencia,
            LocalDate limite
    ) {
        if (!Boolean.TRUE.equals(recorrencia.getConta().getAtiva())) {
            recorrencia.desativar();
            recorrenciaRepository.save(recorrencia);
            return 0;
        }

        int geradas = 0;

        while (Boolean.TRUE.equals(recorrencia.getAtiva())
                && !recorrencia.getProximaDataGeracao().isAfter(limite)) {
            LocalDate dataGeracao = recorrencia.getProximaDataGeracao();

            if (recorrencia.getDataFim() != null
                    && dataGeracao.isAfter(recorrencia.getDataFim())) {
                recorrencia.desativar();
                break;
            }

            String referencia = criarReferencia(recorrencia, dataGeracao);

            // A V12 também torna único o par recorrência/data, mesmo se
            // origem ou referência de uma linha histórica divergirem.
            if (!lancamentoRepository.existsByRecorrenciaIdAndDataLancamento(
                    recorrencia.getId(), dataGeracao
            ) && !lancamentoRepository.existsByOrigemAndReferenciaExterna(
                    OrigemLancamento.RECORRENCIA, referencia
            )) {
                lancamentoRepository.save(
                        criarLancamento(recorrencia, dataGeracao, referencia)
                );
                if (recorrencia.getTipo() == TipoLancamento.DESPESA) {
                    orcamentoService.avaliar(
                            recorrencia.getUsuario().getId(),
                            recorrencia.getCategoria(),
                            YearMonth.from(dataGeracao)
                    );
                }
                geradas++;
            }

            LocalDate proxima = proximaOcorrencia(
                    dataGeracao,
                    recorrencia.getDiaDoMes()
            );
            recorrencia.setProximaDataGeracao(proxima);

            if (recorrencia.getDataFim() != null
                    && proxima.isAfter(recorrencia.getDataFim())) {
                recorrencia.desativar();
            }
        }

        recorrenciaRepository.save(recorrencia);

        if (geradas > 0) {
            BigDecimal saldo = contaService.calcularSaldoAtual(
                    recorrencia.getConta()
            );
            contaService.notificarSaldoNegativoSeNecessario(
                    recorrencia.getConta(),
                    saldo
            );
        }

        return geradas;
    }

    private LancamentoFinanceiro criarLancamento(
            RecorrenciaFinanceira recorrencia,
            LocalDate data,
            String referencia
    ) {
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setUsuario(recorrencia.getUsuario());
        lancamento.setConta(recorrencia.getConta());
        lancamento.setRecorrencia(recorrencia);
        lancamento.setTipo(recorrencia.getTipo());
        lancamento.setCategoria(recorrencia.getCategoria());
        lancamento.setDescricao(recorrencia.getDescricao());
        lancamento.setValor(recorrencia.getValor());
        lancamento.setDataLancamento(data);
        lancamento.setStatus(StatusLancamento.EFETIVADO);
        lancamento.setOrigem(OrigemLancamento.RECORRENCIA);
        lancamento.setReferenciaExterna(referencia);
        return lancamento;
    }

    private void validarRegra(RecorrenciaFinanceiraCadastroDTO dto) {
        if (dto.getTipo() != TipoLancamento.RECEITA
                && dto.getTipo() != TipoLancamento.DESPESA) {
            throw new TipoRecorrenciaInvalidoException();
        }

        if (!dto.getCategoria().compativelCom(dto.getTipo())) {
            throw new CategoriaIncompativelException();
        }

        if (dto.getDataFim() != null
                && dto.getDataFim().isBefore(dto.getDataInicio())) {
            throw new PeriodoRecorrenciaInvalidoException();
        }
    }

    LocalDate calcularPrimeiraData(
            LocalDate dataInicio,
            int diaDoMes,
            LocalDate hoje
    ) {
        LocalDate referencia = dataInicio.isAfter(hoje)
                ? dataInicio
                : hoje;

        LocalDate candidata = dataNoMes(
                YearMonth.from(referencia),
                diaDoMes
        );

        if (candidata.isBefore(referencia)) {
            candidata = dataNoMes(
                    YearMonth.from(referencia).plusMonths(1),
                    diaDoMes
            );
        }

        return candidata;
    }

    private LocalDate proximaOcorrencia(
            LocalDate atual,
            int diaDoMes
    ) {
        return dataNoMes(
                YearMonth.from(atual).plusMonths(1),
                diaDoMes
        );
    }

    private LocalDate dataNoMes(YearMonth mes, int diaDoMes) {
        return mes.atDay(Math.min(diaDoMes, mes.lengthOfMonth()));
    }

    private String criarReferencia(
            RecorrenciaFinanceira recorrencia,
            LocalDate data
    ) {
        return "RECORRENCIA:" + recorrencia.getId() + ":" + data;
    }

    private RecorrenciaFinanceira buscarAtiva(
            Long usuarioId,
            Long id
    ) {
        return recorrenciaRepository
                .findByIdAndUsuarioId(id, usuarioId)
                .filter(item -> Boolean.TRUE.equals(item.getAtiva()))
                .orElseThrow(
                        () -> new RecorrenciaFinanceiraNaoEncontradaException(id)
                );
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository
                .findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    private RecorrenciaFinanceiraResponseDTO converter(
            RecorrenciaFinanceira recorrencia
    ) {
        return new RecorrenciaFinanceiraResponseDTO(
                recorrencia.getId(),
                recorrencia.getConta().getId(),
                recorrencia.getConta().getNome(),
                recorrencia.getTipo(),
                recorrencia.getCategoria(),
                recorrencia.getDescricao(),
                recorrencia.getValor(),
                recorrencia.getDiaDoMes(),
                recorrencia.getDataInicio(),
                recorrencia.getDataFim(),
                recorrencia.getProximaDataGeracao(),
                recorrencia.getAtiva(),
                recorrencia.getDataCriacao()
        );
    }
}
