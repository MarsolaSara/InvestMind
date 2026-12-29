package com.investmind.service;

import com.investmind.dto.CartaoCreditoCadastroDTO;
import com.investmind.dto.CartaoCreditoResponseDTO;
import com.investmind.entity.CartaoCredito;
import com.investmind.entity.ContaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.enums.StatusCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.exception.CartaoJaExisteException;
import com.investmind.exception.CartaoNaoEncontradoException;
import com.investmind.exception.LimiteCartaoInvalidoException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.CartaoCreditoRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.repository.projection.ValorCartaoProjection;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class CartaoCreditoService {

    private final CartaoCreditoRepository cartaoRepository;
    private final ParcelaCartaoRepository parcelaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ContaFinanceiraService contaService;

    public CartaoCreditoService(
            CartaoCreditoRepository cartaoRepository,
            ParcelaCartaoRepository parcelaRepository,
            UsuarioRepository usuarioRepository,
            ContaFinanceiraService contaService
    ) {
        this.cartaoRepository = cartaoRepository;
        this.parcelaRepository = parcelaRepository;
        this.usuarioRepository = usuarioRepository;
        this.contaService = contaService;
    }

    @Transactional
    public CartaoCreditoResponseDTO cadastrar(
            String email,
            CartaoCreditoCadastroDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);
        String nome = dto.getNome().trim();

        if (cartaoRepository.existsByUsuarioIdAndNomeIgnoreCase(
                usuario.getId(), nome
        )) {
            throw new CartaoJaExisteException(nome);
        }

        CartaoCredito cartao = new CartaoCredito();
        cartao.setUsuario(usuario);
        aplicarDados(cartao, usuario, dto);

        return converter(cartaoRepository.save(cartao), BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public List<CartaoCreditoResponseDTO> listar(String email) {
        Usuario usuario = buscarUsuario(email);
        List<CartaoCredito> cartoes = cartaoRepository
                .findByUsuarioIdAndStatusOrderByNomeAsc(
                        usuario.getId(), StatusCartao.ATIVO
                );
        Map<Long, BigDecimal> utilizados = calcularLimitesUtilizados(cartoes);

        return cartoes.stream()
                .map(cartao -> converter(
                        cartao,
                        utilizados.getOrDefault(cartao.getId(), BigDecimal.ZERO)
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public CartaoCreditoResponseDTO buscarPorId(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        CartaoCredito cartao = buscarAtivo(usuario.getId(), id);
        return converter(cartao, calcularLimiteUtilizado(cartao.getId()));
    }

    @Transactional
    public CartaoCreditoResponseDTO atualizar(
            String email,
            Long id,
            CartaoCreditoCadastroDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);
        CartaoCredito cartao = buscarAtivoParaAtualizacao(usuario.getId(), id);
        String nome = dto.getNome().trim();

        if (cartaoRepository.existsByUsuarioIdAndNomeIgnoreCaseAndIdNot(
                usuario.getId(), nome, id
        )) {
            throw new CartaoJaExisteException(nome);
        }

        BigDecimal utilizado = calcularLimiteUtilizado(cartao.getId());
        if (dto.getLimiteTotal().compareTo(utilizado) < 0) {
            throw new LimiteCartaoInvalidoException();
        }

        aplicarDados(cartao, usuario, dto);
        return converter(cartaoRepository.save(cartao), utilizado);
    }

    @Transactional
    public void desativar(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        CartaoCredito cartao = buscarAtivoParaAtualizacao(usuario.getId(), id);
        cartao.desativar();
        cartaoRepository.save(cartao);
    }

    public CartaoCredito buscarAtivo(Long usuarioId, Long cartaoId) {
        return cartaoRepository
                .findByIdAndUsuarioId(cartaoId, usuarioId)
                .filter(item -> item.getStatus() == StatusCartao.ATIVO)
                .orElseThrow(() -> new CartaoNaoEncontradoException(cartaoId));
    }

    public CartaoCredito buscarAtivoParaAtualizacao(
            Long usuarioId,
            Long cartaoId
    ) {
        CartaoCredito cartao = buscarDoUsuarioParaAtualizacao(
                usuarioId,
                cartaoId
        );
        if (cartao.getStatus() != StatusCartao.ATIVO) {
            throw new CartaoNaoEncontradoException(cartaoId);
        }
        return cartao;
    }

    public CartaoCredito buscarDoUsuarioParaAtualizacao(
            Long usuarioId,
            Long cartaoId
    ) {
        return cartaoRepository
                .buscarPorIdEUsuarioParaAtualizacao(cartaoId, usuarioId)
                .orElseThrow(() -> new CartaoNaoEncontradoException(cartaoId));
    }

    public BigDecimal calcularLimiteUtilizado(Long cartaoId) {
        BigDecimal utilizado = parcelaRepository.somarLimiteUtilizado(
                cartaoId,
                List.of(StatusParcelaCartao.PENDENTE)
        );
        return (utilizado == null ? BigDecimal.ZERO : utilizado)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private void aplicarDados(
            CartaoCredito cartao,
            Usuario usuario,
            CartaoCreditoCadastroDTO dto
    ) {
        ContaFinanceira contaPadrao = null;
        if (dto.getContaPagamentoPadraoId() != null) {
            contaPadrao = contaService.buscarContaDoUsuario(
                    usuario.getId(), dto.getContaPagamentoPadraoId()
            );
        }

        cartao.setNome(dto.getNome().trim());
        cartao.setInstituicao(normalizarOpcional(dto.getInstituicao()));
        cartao.setFinalCartao(normalizarOpcional(dto.getFinalCartao()));
        cartao.setLimiteTotal(dto.getLimiteTotal());
        cartao.setDiaFechamento(dto.getDiaFechamento());
        cartao.setDiaVencimento(dto.getDiaVencimento());
        cartao.setContaPagamentoPadrao(contaPadrao);
        cartao.setIncluirPatrimonio(
                dto.getIncluirPatrimonio() == null
                        ? true : dto.getIncluirPatrimonio()
        );
    }

    private Map<Long, BigDecimal> calcularLimitesUtilizados(
            List<CartaoCredito> cartoes
    ) {
        if (cartoes.isEmpty()) {
            return Collections.emptyMap();
        }

        List<Long> ids = cartoes.stream()
                .map(CartaoCredito::getId)
                .toList();
        Map<Long, BigDecimal> utilizados = new HashMap<>();

        for (ValorCartaoProjection resumo
                : parcelaRepository.somarLimiteUtilizadoPorCartoes(
                        ids,
                        List.of(StatusParcelaCartao.PENDENTE)
                )) {
            utilizados.put(
                    resumo.getCartaoId(),
                    normalizarValor(resumo.getValor())
            );
        }
        return utilizados;
    }

    private CartaoCreditoResponseDTO converter(
            CartaoCredito cartao,
            BigDecimal valorUtilizado
    ) {
        BigDecimal utilizado = normalizarValor(valorUtilizado);
        return new CartaoCreditoResponseDTO(
                cartao.getId(),
                cartao.getNome(),
                cartao.getInstituicao(),
                cartao.getFinalCartao(),
                cartao.getLimiteTotal(),
                utilizado,
                cartao.getLimiteTotal().subtract(utilizado),
                cartao.getDiaFechamento(),
                cartao.getDiaVencimento(),
                cartao.getContaPagamentoPadrao() == null
                        ? null : cartao.getContaPagamentoPadrao().getId(),
                cartao.getIncluirPatrimonio(),
                cartao.getStatus()
        );
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    private String normalizarOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private BigDecimal normalizarValor(BigDecimal valor) {
        return (valor == null ? BigDecimal.ZERO : valor)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
