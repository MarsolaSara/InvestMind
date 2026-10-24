package com.investmind.service;

import com.investmind.dto.MovimentacaoCadastroDTO;
import com.investmind.dto.MovimentacaoResponseDTO;
import com.investmind.entity.Investimento;
import com.investmind.entity.Movimentacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.exception.InvestimentoNaoEncontradoException;
import com.investmind.exception.SaldoInsuficienteException;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class MovimentacaoService {

    private final MovimentacaoRepository movimentacaoRepository;
    private final InvestimentoRepository investimentoRepository;
    private final UsuarioRepository usuarioRepository;

    public MovimentacaoService(
            MovimentacaoRepository movimentacaoRepository,
            InvestimentoRepository investimentoRepository,
            UsuarioRepository usuarioRepository
    ) {
        this.movimentacaoRepository = movimentacaoRepository;
        this.investimentoRepository = investimentoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public MovimentacaoResponseDTO registrar(
            String email,
            Long investimentoId,
            MovimentacaoCadastroDTO dto
    ) {

        Usuario usuario = buscarUsuario(email);

        Investimento investimento =
                investimentoRepository
                        .findByIdAndUsuarioId(
                                investimentoId,
                                usuario.getId()
                        )
                        .orElseThrow(
                                () -> new InvestimentoNaoEncontradoException(
                                        investimentoId
                                )
                        );

        BigDecimal lucroRealizado = BigDecimal.ZERO;

        if (dto.getTipo() == TipoMovimentacao.COMPRA) {

            processarCompra(
                    investimento,
                    dto.getQuantidade(),
                    dto.getPrecoUnitario()
            );

        } else if (dto.getTipo() == TipoMovimentacao.VENDA) {

            validarVenda(
                    investimento,
                    dto.getQuantidade()
            );

            lucroRealizado =
                    calcularLucroVenda(
                            investimento,
                            dto.getQuantidade(),
                            dto.getPrecoUnitario()
                    );

            processarVenda(
                    investimento,
                    dto.getQuantidade()
            );
        }

        investimentoRepository.save(investimento);

        Movimentacao movimentacao =
                new Movimentacao();

        movimentacao.setInvestimento(investimento);
        movimentacao.setTipo(dto.getTipo());
        movimentacao.setQuantidade(dto.getQuantidade());
        movimentacao.setPrecoUnitario(dto.getPrecoUnitario());
        movimentacao.setLucroRealizado(lucroRealizado);

        movimentacao.setDataMovimentacao(
                dto.getDataMovimentacao() != null
                        ? dto.getDataMovimentacao()
                        : LocalDateTime.now()
        );

        Movimentacao salva =
                movimentacaoRepository.save(movimentacao);

        return converter(salva);
    }

    public List<MovimentacaoResponseDTO> listar(
            String email,
            Long investimentoId
    ) {

        Usuario usuario =
                buscarUsuario(email);

        investimentoRepository
                .findByIdAndUsuarioId(
                        investimentoId,
                        usuario.getId()
                )
                .orElseThrow(
                        () -> new InvestimentoNaoEncontradoException(
                                investimentoId
                        )
                );

        return movimentacaoRepository
                .findByInvestimentoIdOrderByDataMovimentacaoDesc(
                        investimentoId
                )
                .stream()
                .map(this::converter)
                .toList();
    }

    private void processarCompra(
            Investimento investimento,
            BigDecimal quantidadeCompra,
            BigDecimal precoCompra
    ) {

        BigDecimal quantidadeAtual =
                investimento.getQuantidade();

        BigDecimal precoMedioAtual =
                investimento.getPrecoMedio();

        if (quantidadeAtual == null) {
            quantidadeAtual = BigDecimal.ZERO;
        }

        if (precoMedioAtual == null) {
            precoMedioAtual = BigDecimal.ZERO;
        }

        BigDecimal custoAtual =
                quantidadeAtual.multiply(
                        precoMedioAtual
                );

        BigDecimal custoNovaCompra =
                quantidadeCompra.multiply(
                        precoCompra
                );

        BigDecimal novaQuantidade =
                quantidadeAtual.add(
                        quantidadeCompra
                );

        BigDecimal novoPrecoMedio =
                custoAtual
                        .add(custoNovaCompra)
                        .divide(
                                novaQuantidade,
                                4,
                                RoundingMode.HALF_UP
                        );

        investimento.setQuantidade(
                novaQuantidade
        );

        investimento.setPrecoMedio(
                novoPrecoMedio
        );
    }

    private void validarVenda(
            Investimento investimento,
            BigDecimal quantidadeVenda
    ) {

        BigDecimal quantidadeAtual =
                investimento.getQuantidade();

        if (quantidadeAtual == null) {
            quantidadeAtual = BigDecimal.ZERO;
        }

        if (
                quantidadeVenda.compareTo(
                        quantidadeAtual
                ) > 0
        ) {
            throw new SaldoInsuficienteException();
        }
    }

    private BigDecimal calcularLucroVenda(
            Investimento investimento,
            BigDecimal quantidadeVenda,
            BigDecimal precoVenda
    ) {

        BigDecimal precoMedio =
                investimento.getPrecoMedio();

        if (precoMedio == null) {
            precoMedio = BigDecimal.ZERO;
        }

        BigDecimal diferenca =
                precoVenda.subtract(
                        precoMedio
                );

        return diferenca.multiply(
                quantidadeVenda
        );
    }

    private void processarVenda(
            Investimento investimento,
            BigDecimal quantidadeVenda
    ) {

        BigDecimal quantidadeAtual =
                investimento.getQuantidade();

        BigDecimal novaQuantidade =
                quantidadeAtual.subtract(
                        quantidadeVenda
                );

        investimento.setQuantidade(
                novaQuantidade
        );

        if (
                novaQuantidade.compareTo(
                        BigDecimal.ZERO
                ) == 0
        ) {

            investimento.setPrecoMedio(
                    BigDecimal.ZERO
            );
        }
    }

    private Usuario buscarUsuario(
            String email
    ) {

        return usuarioRepository
                .findByEmail(email)
                .orElseThrow(
                        () -> new RuntimeException(
                                "Usuário autenticado não encontrado"
                        )
                );
    }

    private MovimentacaoResponseDTO converter(
            Movimentacao movimentacao
    ) {

        BigDecimal valorTotal =
                movimentacao
                        .getQuantidade()
                        .multiply(
                                movimentacao.getPrecoUnitario()
                        );

        BigDecimal lucroRealizado =
                movimentacao.getLucroRealizado();

        if (lucroRealizado == null) {
            lucroRealizado = BigDecimal.ZERO;
        }

        return new MovimentacaoResponseDTO(
                movimentacao.getId(),
                movimentacao.getTipo(),
                movimentacao.getQuantidade(),
                movimentacao.getPrecoUnitario(),

                valorTotal.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),

                lucroRealizado.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),

                movimentacao.getDataMovimentacao()
        );
    }
}