package com.investmind.service;

import com.investmind.dto.FaturaCartaoResponseDTO;
import com.investmind.dto.FaturasEmAbertoResumoDTO;
import com.investmind.dto.ParcelaCartaoResponseDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.FaturaCartao;
import com.investmind.entity.ParcelaCartao;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.exception.FaturaCartaoNaoEncontradaException;
import com.investmind.exception.FaturaJaPagaException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.FaturaCartaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class FaturaCartaoService {

    private final FaturaCartaoRepository faturaRepository;
    private final ParcelaCartaoRepository parcelaRepository;
    private final UsuarioRepository usuarioRepository;

    public FaturaCartaoService(
            FaturaCartaoRepository faturaRepository,
            ParcelaCartaoRepository parcelaRepository,
            UsuarioRepository usuarioRepository
    ) {
        this.faturaRepository = faturaRepository;
        this.parcelaRepository = parcelaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public FaturaCartao obterOuCriar(
            CartaoCredito cartao,
            LocalDate dataFechamento,
            LocalDate dataVencimento
    ) {
        FaturaCartao fatura = faturaRepository
                .buscarPorCartaoECompetenciaParaAtualizacao(
                        cartao.getId(),
                        dataVencimento.getYear(),
                        dataVencimento.getMonthValue()
                )
                .orElseGet(() -> criarFatura(
                        cartao,
                        dataFechamento,
                        dataVencimento
                ));

        if (fatura.getStatus() == StatusFaturaCartao.PAGA) {
            throw new FaturaJaPagaException(fatura.getId());
        }

        return fatura;
    }

    @Transactional(readOnly = true)
    public List<FaturaCartaoResponseDTO> listar(String email) {
        Usuario usuario = buscarUsuario(email);
        List<FaturaCartao> faturas = faturaRepository
                .findByCartaoUsuarioIdOrderByAnoDescMesDesc(usuario.getId())
                .stream().toList();
        Map<Long, List<ParcelaCartao>> parcelasPorFatura =
                carregarParcelasPorFatura(faturas);

        return faturas.stream()
                .map(fatura -> converter(
                        fatura,
                        parcelasPorFatura.getOrDefault(
                                fatura.getId(),
                                Collections.emptyList()
                        )
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public Slice<FaturaCartaoResponseDTO> listar(
            String email,
            Pageable pageable
    ) {
        Usuario usuario = buscarUsuario(email);
        Slice<FaturaCartao> faturas = faturaRepository
                .findByCartaoUsuarioIdOrderByAnoDescMesDescIdDesc(
                        usuario.getId(),
                        pageable
                );
        Map<Long, List<ParcelaCartao>> parcelasPorFatura =
                carregarParcelasPorFatura(faturas.getContent());

        return faturas.map(fatura -> converter(
                fatura,
                parcelasPorFatura.getOrDefault(
                        fatura.getId(),
                        Collections.emptyList()
                )
        ));
    }

    @Transactional(readOnly = true)
    public FaturasEmAbertoResumoDTO resumirEmAberto(String email) {
        Long usuarioId = buscarUsuario(email).getId();
        long quantidade = faturaRepository.countByCartaoUsuarioIdAndStatusNot(
                usuarioId,
                StatusFaturaCartao.PAGA
        );
        BigDecimal valorTotal = parcelaRepository.somarParcelasDeFaturasEmAberto(
                usuarioId,
                StatusFaturaCartao.PAGA,
                StatusParcelaCartao.CANCELADA
        );
        return new FaturasEmAbertoResumoDTO(quantidade, valorTotal);
    }

    @Transactional(readOnly = true)
    public FaturaCartaoResponseDTO buscar(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        FaturaCartao fatura = faturaRepository
                .findByIdAndCartaoUsuarioId(id, usuario.getId())
                .orElseThrow(() -> new FaturaCartaoNaoEncontradaException(id));
        List<ParcelaCartao> parcelas = parcelaRepository
                .findByFaturaIdAndStatusNotOrderByNumeroParcela(
                        fatura.getId(),
                        StatusParcelaCartao.CANCELADA
                );
        return converter(fatura, parcelas);
    }

    @Transactional
    public int fecharPendentes(LocalDate hoje) {
        List<FaturaCartao> faturas = faturaRepository
                .buscarAbertasParaFechamento(
                        StatusFaturaCartao.ABERTA,
                        hoje
                );
        faturas.forEach(FaturaCartao::fechar);
        faturaRepository.saveAll(faturas);
        return faturas.size();
    }

    @Transactional
    public ResultadoLoteProcessamento fecharLotePendente(
            LocalDate hoje,
            long aposId,
            int tamanhoLote
    ) {
        List<FaturaCartao> faturas = faturaRepository
                .buscarAbertasParaFechamentoAposId(
                        StatusFaturaCartao.ABERTA,
                        hoje,
                        aposId,
                        PageRequest.of(0, tamanhoLote)
                );
        if (faturas.isEmpty()) {
            return ResultadoLoteProcessamento.vazio(aposId);
        }

        faturas.forEach(FaturaCartao::fechar);
        faturaRepository.saveAll(faturas);
        long ultimoId = faturas.get(faturas.size() - 1).getId();
        return new ResultadoLoteProcessamento(
                ultimoId,
                faturas.size(),
                faturas.size()
        );
    }

    private FaturaCartao criarFatura(
            CartaoCredito cartao,
            LocalDate dataFechamento,
            LocalDate dataVencimento
    ) {
        FaturaCartao fatura = new FaturaCartao();
        fatura.setCartao(cartao);
        fatura.setAno(dataVencimento.getYear());
        fatura.setMes(dataVencimento.getMonthValue());
        fatura.setDataFechamento(dataFechamento);
        fatura.setDataVencimento(dataVencimento);
        if (dataFechamento.isBefore(LocalDate.now())) {
            fatura.fechar();
        }
        return faturaRepository.save(fatura);
    }

    private Map<Long, List<ParcelaCartao>> carregarParcelasPorFatura(
            List<FaturaCartao> faturas
    ) {
        if (faturas.isEmpty()) {
            return Collections.emptyMap();
        }

        List<Long> ids = faturas.stream()
                .map(FaturaCartao::getId)
                .toList();

        return parcelaRepository.buscarAtivasPorFaturas(
                        ids,
                        StatusParcelaCartao.CANCELADA
                )
                .stream()
                .collect(Collectors.groupingBy(
                        parcela -> parcela.getFatura().getId()
                ));
    }

    private FaturaCartaoResponseDTO converter(
            FaturaCartao fatura,
            List<ParcelaCartao> parcelas
    ) {
        BigDecimal total = parcelas.stream()
                .map(ParcelaCartao::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new FaturaCartaoResponseDTO(
                fatura.getId(),
                fatura.getCartao().getId(),
                fatura.getCartao().getNome(),
                fatura.getAno(),
                fatura.getMes(),
                fatura.getDataFechamento(),
                fatura.getDataVencimento(),
                total,
                fatura.getStatus(),
                parcelas.stream().map(this::converterParcela).toList()
        );
    }

    ParcelaCartaoResponseDTO converterParcela(ParcelaCartao parcela) {
        return new ParcelaCartaoResponseDTO(
                parcela.getId(),
                parcela.getNumeroParcela(),
                parcela.getTotalParcelas(),
                parcela.getValor(),
                parcela.getDataVencimento(),
                parcela.getFatura().getId(),
                parcela.getStatus()
        );
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }
}
