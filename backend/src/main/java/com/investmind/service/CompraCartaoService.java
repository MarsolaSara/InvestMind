package com.investmind.service;

import com.investmind.dto.CompraCartaoCadastroDTO;
import com.investmind.dto.CompraCartaoResponseDTO;
import com.investmind.entity.*;
import com.investmind.enums.StatusCompraCartao;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.enums.TipoLancamento;
import com.investmind.exception.*;
import com.investmind.repository.CompraCartaoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class CompraCartaoService {

    private final CompraCartaoRepository compraRepository;
    private final ParcelaCartaoRepository parcelaRepository;
    private final UsuarioRepository usuarioRepository;
    private final CartaoCreditoService cartaoService;
    private final FaturaCartaoService faturaService;
    private final OrcamentoMensalService orcamentoService;

    public CompraCartaoService(
            CompraCartaoRepository compraRepository,
            ParcelaCartaoRepository parcelaRepository,
            UsuarioRepository usuarioRepository,
            CartaoCreditoService cartaoService,
            FaturaCartaoService faturaService,
            OrcamentoMensalService orcamentoService
    ) {
        this.compraRepository = compraRepository;
        this.parcelaRepository = parcelaRepository;
        this.usuarioRepository = usuarioRepository;
        this.cartaoService = cartaoService;
        this.faturaService = faturaService;
        this.orcamentoService = orcamentoService;
    }

    @Transactional
    public CompraCartaoResponseDTO cadastrar(
            String email,
            CompraCartaoCadastroDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);
        validarCategoria(dto);
        validarValorParcelas(dto);

        CartaoCredito cartao = cartaoService.buscarAtivoParaAtualizacao(
                usuario.getId(), dto.getCartaoId()
        );

        BigDecimal utilizado = cartaoService.calcularLimiteUtilizado(cartao.getId());
        if (utilizado.add(dto.getValorTotal())
                .compareTo(cartao.getLimiteTotal()) > 0) {
            throw new LimiteCartaoExcedidoException();
        }

        CompraCartao compra = new CompraCartao();
        compra.setCartao(cartao);
        compra.setDescricao(dto.getDescricao().trim());
        compra.setCategoria(dto.getCategoria());
        compra.setValorTotal(dto.getValorTotal());
        compra.setDataCompra(dto.getDataCompra());
        compra.setQuantidadeParcelas(dto.getQuantidadeParcelas());
        CompraCartao salva = compraRepository.save(compra);

        List<ParcelaCartao> parcelas = criarParcelas(salva);
        parcelas = parcelaRepository.saveAll(parcelas);
        parcelas.stream()
                .map(ParcelaCartao::getDataVencimento)
                .map(YearMonth::from)
                .distinct()
                .forEach(competencia -> orcamentoService.avaliar(
                        usuario.getId(),
                        salva.getCategoria(),
                        competencia
                ));
        return converter(salva, parcelas);
    }

    @Transactional(readOnly = true)
    public List<CompraCartaoResponseDTO> listar(
            String email,
            Long cartaoId
    ) {
        Usuario usuario = buscarUsuario(email);
        CartaoCredito cartao = cartaoService.buscarAtivo(
                usuario.getId(), cartaoId
        );
        List<CompraCartao> compras = compraRepository
                .findByCartaoIdAndStatusNotOrderByDataCompraDesc(
                        cartao.getId(), StatusCompraCartao.CANCELADA
                );
        Map<Long, List<ParcelaCartao>> parcelasPorCompra =
                carregarParcelasPorCompra(compras);

        return compras.stream()
                .map(compra -> converter(
                        compra,
                        parcelasPorCompra.getOrDefault(
                                compra.getId(),
                                Collections.emptyList()
                        )
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public Slice<CompraCartaoResponseDTO> listar(
            String email,
            Long cartaoId,
            Pageable pageable
    ) {
        Usuario usuario = buscarUsuario(email);
        CartaoCredito cartao = cartaoService.buscarAtivo(
                usuario.getId(),
                cartaoId
        );
        Slice<CompraCartao> compras = compraRepository
                .findByCartaoIdAndStatusNotOrderByDataCompraDescIdDesc(
                        cartao.getId(),
                        StatusCompraCartao.CANCELADA,
                        pageable
                );
        Map<Long, List<ParcelaCartao>> parcelasPorCompra =
                carregarParcelasPorCompra(compras.getContent());

        return compras.map(compra -> converter(
                compra,
                parcelasPorCompra.getOrDefault(
                        compra.getId(),
                        Collections.emptyList()
                )
        ));
    }

    @Transactional(readOnly = true)
    public Slice<CompraCartaoResponseDTO> listarDoUsuario(
            String email,
            Pageable pageable
    ) {
        Long usuarioId = buscarUsuario(email).getId();
        Slice<CompraCartao> compras = compraRepository
                .findByCartaoUsuarioIdAndStatusNotOrderByDataCompraDescIdDesc(
                        usuarioId,
                        StatusCompraCartao.CANCELADA,
                        pageable
                );
        Map<Long, List<ParcelaCartao>> parcelasPorCompra =
                carregarParcelasPorCompra(compras.getContent());

        return compras.map(compra -> converter(
                compra,
                parcelasPorCompra.getOrDefault(
                        compra.getId(),
                        Collections.emptyList()
                )
        ));
    }

    @Transactional
    public void cancelar(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        CompraCartao compra = compraRepository
                .findByIdAndCartaoUsuarioId(id, usuario.getId())
                .filter(item -> item.getStatus() == StatusCompraCartao.ATIVA)
                .orElseThrow(() -> new CompraCartaoNaoEncontradaException(id));

        if (parcelaRepository.existsByCompraIdAndStatus(
                id, StatusParcelaCartao.PAGA
        )) {
            throw new CompraComParcelaPagaException(id);
        }

        List<ParcelaCartao> parcelas = parcelaRepository
                .findByCompraIdOrderByNumeroParcela(id);
        validarParcelasParaCancelamento(compra, parcelas);
        parcelas.forEach(ParcelaCartao::cancelar);
        parcelaRepository.saveAll(parcelas);
        compra.cancelar();
        compraRepository.save(compra);
    }

    private void validarParcelasParaCancelamento(
            CompraCartao compra,
            List<ParcelaCartao> parcelas
    ) {
        Long id = compra.getId();
        if (parcelas.stream().anyMatch(
                parcela -> parcela.getStatus() == StatusParcelaCartao.PAGA)) {
            throw new CompraComParcelaPagaException(id);
        }

        Integer quantidade = compra.getQuantidadeParcelas();
        if (quantidade == null
                || compra.getValorTotal() == null
                || compra.getCartao() == null
                || parcelas.size() != quantidade) {
            throw new CompraCartaoInconsistenteException(id);
        }

        Long cartaoId = compra.getCartao().getId();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < parcelas.size(); i++) {
            ParcelaCartao parcela = parcelas.get(i);
            if (parcela.getStatus() != StatusParcelaCartao.PENDENTE
                    || !Objects.equals(parcela.getNumeroParcela(), i + 1)
                    || !Objects.equals(parcela.getTotalParcelas(), quantidade)
                    || parcela.getCartao() == null
                    || !Objects.equals(parcela.getCartao().getId(), cartaoId)
                    || parcela.getFatura() == null
                    || parcela.getFatura().getCartao() == null
                    || !Objects.equals(parcela.getFatura().getCartao().getId(),
                            cartaoId)
                    || parcela.getFatura().getStatus() == StatusFaturaCartao.PAGA
                    || parcela.getValor() == null
                    || parcela.getValor().signum() <= 0) {
                throw new CompraCartaoInconsistenteException(id);
            }
            total = total.add(parcela.getValor());
        }

        if (total.compareTo(compra.getValorTotal()) != 0) {
            throw new CompraCartaoInconsistenteException(id);
        }
    }

    private List<ParcelaCartao> criarParcelas(CompraCartao compra) {
        int quantidade = compra.getQuantidadeParcelas();
        BigDecimal base = compra.getValorTotal().divide(
                BigDecimal.valueOf(quantidade), 2, RoundingMode.DOWN
        );
        int centavosRestantes = compra.getValorTotal()
                .subtract(base.multiply(BigDecimal.valueOf(quantidade)))
                .movePointRight(2)
                .intValueExact();

        CicloFatura primeiro = calcularPrimeiroCiclo(
                compra.getCartao(), compra.getDataCompra()
        );
        List<ParcelaCartao> parcelas = new ArrayList<>();

        for (int numero = 1; numero <= quantidade; numero++) {
            LocalDate fechamento = primeiro.dataFechamento().plusMonths(numero - 1L);
            LocalDate vencimento = primeiro.dataVencimento().plusMonths(numero - 1L);
            FaturaCartao fatura = faturaService.obterOuCriar(
                    compra.getCartao(), fechamento, vencimento
            );

            ParcelaCartao parcela = new ParcelaCartao();
            parcela.setCompra(compra);
            parcela.setCartao(compra.getCartao());
            parcela.setFatura(fatura);
            parcela.setNumeroParcela(numero);
            parcela.setTotalParcelas(quantidade);
            parcela.setValor(
                    numero <= centavosRestantes
                            ? base.add(new BigDecimal("0.01"))
                            : base
            );
            parcela.setDataVencimento(vencimento);
            parcelas.add(parcela);
        }
        return parcelas;
    }

    private Map<Long, List<ParcelaCartao>> carregarParcelasPorCompra(
            List<CompraCartao> compras
    ) {
        if (compras.isEmpty()) {
            return Collections.emptyMap();
        }

        List<Long> ids = compras.stream()
                .map(CompraCartao::getId)
                .toList();

        return parcelaRepository.buscarPorCompras(ids)
                .stream()
                .collect(Collectors.groupingBy(
                        parcela -> parcela.getCompra().getId()
                ));
    }

    CicloFatura calcularPrimeiroCiclo(
            CartaoCredito cartao,
            LocalDate dataCompra
    ) {
        YearMonth mesFechamento = YearMonth.from(dataCompra);
        LocalDate fechamento = mesFechamento.atDay(cartao.getDiaFechamento());
        if (dataCompra.isAfter(fechamento)) {
            mesFechamento = mesFechamento.plusMonths(1);
            fechamento = mesFechamento.atDay(cartao.getDiaFechamento());
        }

        YearMonth mesVencimento = cartao.getDiaVencimento()
                > cartao.getDiaFechamento()
                ? mesFechamento
                : mesFechamento.plusMonths(1);

        return new CicloFatura(
                fechamento,
                mesVencimento.atDay(cartao.getDiaVencimento())
        );
    }

    private void validarCategoria(CompraCartaoCadastroDTO dto) {
        if (!dto.getCategoria().compativelCom(TipoLancamento.DESPESA)) {
            throw new CategoriaIncompativelException();
        }
    }

    private void validarValorParcelas(CompraCartaoCadastroDTO dto) {
        BigDecimal minimo = BigDecimal.valueOf(dto.getQuantidadeParcelas())
                .movePointLeft(2);
        if (dto.getValorTotal().compareTo(minimo) < 0) {
            throw new ValorParcelasInvalidoException();
        }
    }

    private CompraCartaoResponseDTO converter(
            CompraCartao compra,
            List<ParcelaCartao> parcelas
    ) {
        return new CompraCartaoResponseDTO(
                compra.getId(),
                compra.getCartao().getId(),
                compra.getCartao().getNome(),
                compra.getDescricao(),
                compra.getCategoria(),
                compra.getValorTotal(),
                compra.getDataCompra(),
                compra.getQuantidadeParcelas(),
                compra.getStatus(),
                parcelas.stream()
                        .map(faturaService::converterParcela)
                        .toList()
        );
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    record CicloFatura(
            LocalDate dataFechamento,
            LocalDate dataVencimento
    ) {
    }
}
