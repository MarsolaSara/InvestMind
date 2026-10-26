package com.investmind.service;

import com.investmind.dto.PagamentoFaturaCadastroDTO;
import com.investmind.dto.PagamentoFaturaResponseDTO;
import com.investmind.entity.*;
import com.investmind.enums.*;
import com.investmind.exception.*;
import com.investmind.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class PagamentoFaturaService {

    private final PagamentoFaturaRepository pagamentoRepository;
    private final FaturaCartaoRepository faturaRepository;
    private final ParcelaCartaoRepository parcelaRepository;
    private final LancamentoFinanceiroRepository lancamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ContaFinanceiraService contaService;
    private final CartaoCreditoService cartaoService;

    public PagamentoFaturaService(
            PagamentoFaturaRepository pagamentoRepository,
            FaturaCartaoRepository faturaRepository,
            ParcelaCartaoRepository parcelaRepository,
            LancamentoFinanceiroRepository lancamentoRepository,
            UsuarioRepository usuarioRepository,
            ContaFinanceiraService contaService,
            CartaoCreditoService cartaoService
    ) {
        this.pagamentoRepository = pagamentoRepository;
        this.faturaRepository = faturaRepository;
        this.parcelaRepository = parcelaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.contaService = contaService;
        this.cartaoService = cartaoService;
    }

    @Transactional
    public PagamentoFaturaResponseDTO pagar(
            String email,
            Long faturaId,
            PagamentoFaturaCadastroDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);
        FaturaCartao faturaInicial = buscarFatura(usuario.getId(), faturaId);

        CartaoCredito cartao = cartaoService.buscarDoUsuarioParaAtualizacao(
                usuario.getId(),
                faturaInicial.getCartao().getId()
        );
        FaturaCartao fatura = buscarFaturaParaAtualizacao(
                usuario.getId(),
                faturaId
        );

        validarPagamento(fatura, dto.getDataPagamento());

        List<ParcelaCartao> parcelas = parcelaRepository
                .buscarAtivasDaFaturaParaAtualizacao(
                        fatura.getId(),
                        StatusParcelaCartao.CANCELADA
                );
        validarParcelasPendentes(fatura, parcelas);

        BigDecimal valor = parcelas.stream()
                .map(ParcelaCartao::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        ContaFinanceira conta = buscarContaPagamento(
                usuario,
                cartao,
                dto.getContaId()
        );
        contaService.validarDataLancamento(conta, dto.getDataPagamento());

        PagamentoFatura pagamento = new PagamentoFatura();
        pagamento.setUsuario(usuario);
        pagamento.setFatura(fatura);
        pagamento.setConta(conta);
        pagamento.setValor(valor);
        pagamento.setDataPagamento(dto.getDataPagamento());
        PagamentoFatura salvo = pagamentoRepository.save(pagamento);

        LancamentoFinanceiro lancamento = criarLancamento(salvo);
        lancamentoRepository.save(lancamento);

        parcelas.forEach(ParcelaCartao::marcarPaga);
        parcelaRepository.saveAll(parcelas);
        fatura.marcarPaga();
        faturaRepository.save(fatura);

        notificarSaldoNegativo(conta);
        return converter(salvo);
    }

    @Transactional(readOnly = true)
    public List<PagamentoFaturaResponseDTO> listar(String email) {
        Usuario usuario = buscarUsuario(email);
        return pagamentoRepository
                .findByUsuarioIdOrderByDataPagamentoDescIdDesc(usuario.getId())
                .stream()
                .map(this::converter)
                .toList();
    }

    @Transactional(readOnly = true)
    public PagamentoFaturaResponseDTO buscar(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        PagamentoFatura pagamento = pagamentoRepository
                .findByIdAndUsuarioId(id, usuario.getId())
                .orElseThrow(() -> new PagamentoFaturaNaoEncontradoException(id));
        return converter(pagamento);
    }

    @Transactional
    public void cancelar(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        PagamentoFatura pagamentoInicial = pagamentoRepository
                .findByIdAndUsuarioId(id, usuario.getId())
                .filter(item -> item.getStatus() == StatusPagamentoFatura.EFETIVADO)
                .orElseThrow(() -> new PagamentoFaturaNaoEncontradoException(id));

        Long faturaId = pagamentoInicial.getFatura().getId();
        cartaoService.buscarDoUsuarioParaAtualizacao(
                usuario.getId(),
                pagamentoInicial.getFatura().getCartao().getId()
        );
        FaturaCartao fatura = buscarFaturaParaAtualizacao(
                usuario.getId(),
                faturaId
        );
        PagamentoFatura pagamento = pagamentoRepository
                .buscarPorIdEUsuarioParaAtualizacao(id, usuario.getId())
                .filter(item -> item.getStatus() == StatusPagamentoFatura.EFETIVADO)
                .orElseThrow(() -> new PagamentoFaturaNaoEncontradoException(id));

        List<ParcelaCartao> parcelas = parcelaRepository
                .buscarAtivasDaFaturaParaAtualizacao(
                        faturaId,
                        StatusParcelaCartao.CANCELADA
                );
        LancamentoFinanceiro lancamento = lancamentoRepository
                .findByPagamentoFaturaIdAndStatusNot(
                        id,
                        StatusLancamento.CANCELADO
                )
                .orElseThrow(
                        () -> new PagamentoFaturaInconsistenteException(id)
                );

        if (fatura.getStatus() != StatusFaturaCartao.PAGA
                || parcelas.isEmpty()
                || parcelas.stream().anyMatch(
                        parcela -> parcela.getStatus()
                                != StatusParcelaCartao.PAGA
                )) {
            throw new PagamentoFaturaInconsistenteException(id);
        }

        lancamento.cancelar();
        lancamentoRepository.save(lancamento);
        parcelas.forEach(ParcelaCartao::reabrirAposCancelamento);
        parcelaRepository.saveAll(parcelas);
        fatura.reabrirAposCancelamento();
        faturaRepository.save(fatura);
        pagamento.cancelar();
        pagamentoRepository.save(pagamento);

        notificarSaldoNegativo(pagamento.getConta());
    }

    private void validarPagamento(
            FaturaCartao fatura,
            LocalDate dataPagamento
    ) {
        if (fatura.getStatus() == StatusFaturaCartao.PAGA) {
            throw new FaturaJaPagaException(fatura.getId());
        }

        if (dataPagamento == null
                || dataPagamento.isAfter(LocalDate.now())
                || !dataPagamento.isAfter(fatura.getDataFechamento())) {
            throw new DataPagamentoFaturaInvalidaException();
        }

        if (fatura.getStatus() == StatusFaturaCartao.ABERTA) {
            fatura.fechar();
        }
    }

    private void validarParcelasPendentes(
            FaturaCartao fatura,
            List<ParcelaCartao> parcelas
    ) {
        if (parcelas.isEmpty()) {
            throw new FaturaSemSaldoException(fatura.getId());
        }
        if (parcelas.stream().anyMatch(
                parcela -> parcela.getStatus() != StatusParcelaCartao.PENDENTE
        )) {
            throw new PagamentoFaturaInconsistenteException(fatura.getId());
        }
    }

    private ContaFinanceira buscarContaPagamento(
            Usuario usuario,
            CartaoCredito cartao,
            Long contaInformadaId
    ) {
        Long contaId = contaInformadaId;
        if (contaId == null && cartao.getContaPagamentoPadrao() != null) {
            contaId = cartao.getContaPagamentoPadrao().getId();
        }
        if (contaId == null) {
            throw new ContaPagamentoFaturaObrigatoriaException();
        }
        return contaService.buscarContaDoUsuario(usuario.getId(), contaId);
    }

    private LancamentoFinanceiro criarLancamento(
            PagamentoFatura pagamento
    ) {
        LancamentoFinanceiro lancamento = new LancamentoFinanceiro();
        lancamento.setUsuario(pagamento.getUsuario());
        lancamento.setConta(pagamento.getConta());
        lancamento.setPagamentoFatura(pagamento);
        lancamento.setTipo(TipoLancamento.PAGAMENTO_FATURA);
        lancamento.setCategoria(CategoriaFinanceira.CARTAO);
        lancamento.setDescricao(
                "Pagamento da fatura - "
                        + pagamento.getFatura().getCartao().getNome()
        );
        lancamento.setValor(pagamento.getValor());
        lancamento.setDataLancamento(pagamento.getDataPagamento());
        lancamento.setStatus(StatusLancamento.EFETIVADO);
        lancamento.setOrigem(OrigemLancamento.FATURA);
        lancamento.setReferenciaExterna(
                "FATURA:" + pagamento.getFatura().getId()
                        + ":PAGAMENTO:" + pagamento.getId()
        );
        return lancamento;
    }

    private FaturaCartao buscarFatura(Long usuarioId, Long faturaId) {
        return faturaRepository
                .findByIdAndCartaoUsuarioId(faturaId, usuarioId)
                .orElseThrow(
                        () -> new FaturaCartaoNaoEncontradaException(faturaId)
                );
    }

    private FaturaCartao buscarFaturaParaAtualizacao(
            Long usuarioId,
            Long faturaId
    ) {
        return faturaRepository
                .buscarPorIdEUsuarioParaAtualizacao(faturaId, usuarioId)
                .orElseThrow(
                        () -> new FaturaCartaoNaoEncontradaException(faturaId)
                );
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    private void notificarSaldoNegativo(ContaFinanceira conta) {
        BigDecimal saldo = contaService.calcularSaldoAtual(conta);
        contaService.notificarSaldoNegativoSeNecessario(conta, saldo);
    }

    private PagamentoFaturaResponseDTO converter(PagamentoFatura pagamento) {
        return new PagamentoFaturaResponseDTO(
                pagamento.getId(),
                pagamento.getFatura().getId(),
                pagamento.getFatura().getCartao().getId(),
                pagamento.getFatura().getCartao().getNome(),
                pagamento.getConta().getId(),
                pagamento.getConta().getNome(),
                pagamento.getValor(),
                pagamento.getDataPagamento(),
                pagamento.getStatus(),
                pagamento.getDataCriacao(),
                pagamento.getDataCancelamento()
        );
    }
}
