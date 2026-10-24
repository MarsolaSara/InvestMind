package com.investmind.service;

import com.investmind.dto.InvestimentoAtualizacaoDTO;
import com.investmind.dto.InvestimentoCadastroDTO;
import com.investmind.dto.InvestimentoResponseDTO;
import com.investmind.entity.Investimento;
import com.investmind.entity.Movimentacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoAtivo;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.exception.InvestimentoJaExisteException;
import com.investmind.exception.InvestimentoNaoEncontradoException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.MovimentacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class InvestimentoService {

    private final InvestimentoRepository investimentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final BrapiClient brapiClient;
    private final MovimentacaoRepository movimentacaoRepository;

    public InvestimentoService(
            InvestimentoRepository investimentoRepository,
            UsuarioRepository usuarioRepository,
            BrapiClient brapiClient,
            MovimentacaoRepository movimentacaoRepository
    ) {
        this.investimentoRepository = investimentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.brapiClient = brapiClient;
        this.movimentacaoRepository = movimentacaoRepository;
    }

    public InvestimentoResponseDTO cadastrar(
            String email,
            InvestimentoCadastroDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);

        String ticker = dto.getTicker().trim().toUpperCase();

        boolean jaExiste = investimentoRepository
                .findByUsuarioIdAndTicker(usuario.getId(), ticker)
                .isPresent();

        if (jaExiste) {
            throw new InvestimentoJaExisteException(ticker);
        }

        BigDecimal precoAtual;
        String nome;

        if (usaCotacaoBrapiB3(dto.getTipoAtivo())) {
            BrapiCotacaoDataDTO cotacao = brapiClient.buscarCotacao(ticker);
            precoAtual = cotacao.getRegularMarketPrice();
            nome = cotacao.getShortName() != null && !cotacao.getShortName().isBlank()
                    ? cotacao.getShortName()
                    : ticker;
        } else {
            // Para tipos sem cotação automática neste momento, usamos os dados do lançamento.
            precoAtual = dto.getPrecoMedio();
            nome = ticker;
        }

        Investimento investimento = new Investimento();
        investimento.setUsuario(usuario);
        investimento.setTicker(ticker);
        investimento.setNome(nome);
        investimento.setTipoAtivo(dto.getTipoAtivo());
        investimento.setQuantidade(dto.getQuantidade());
        investimento.setPrecoMedio(dto.getPrecoMedio());
        investimento.setDataCompra(dto.getDataCompra());

        Investimento salvo = investimentoRepository.save(investimento);

        Movimentacao movimentacaoInicial = new Movimentacao();
        movimentacaoInicial.setInvestimento(salvo);
        movimentacaoInicial.setTipo(TipoMovimentacao.COMPRA);
        movimentacaoInicial.setQuantidade(dto.getQuantidade());
        movimentacaoInicial.setPrecoUnitario(dto.getPrecoMedio());
        movimentacaoInicial.setLucroRealizado(BigDecimal.ZERO);
        movimentacaoInicial.setDataMovimentacao(
                dto.getDataCompra() != null
                        ? dto.getDataCompra().atStartOfDay()
                        : LocalDateTime.now()
        );

        movimentacaoRepository.save(movimentacaoInicial);

        return converterParaDTO(salvo, precoAtual);
    }

    public List<InvestimentoResponseDTO> listar(String email) {
        Usuario usuario = buscarUsuario(email);

        List<Investimento> investimentos =
                investimentoRepository.findByUsuarioId(usuario.getId());

        List<String> tickers = investimentos.stream()
                .filter(i -> usaCotacaoBrapiB3(i.getTipoAtivo()))
                .map(Investimento::getTicker)
                .filter(t -> t != null && !t.isBlank())
                .map(t -> t.trim().toUpperCase())
                .distinct()
                .toList();

        Map<String, BrapiCotacaoDataDTO> cotacoes =
                brapiClient.buscarCotacoes(tickers);

        return investimentos.stream()
                .map(investimento -> {
                    BigDecimal precoAtual;

                    if (usaCotacaoBrapiB3(investimento.getTipoAtivo())) {
                        BrapiCotacaoDataDTO cotacao = cotacoes.get(
                                investimento.getTicker().trim().toUpperCase()
                        );

                        precoAtual = cotacao != null
                                ? cotacao.getRegularMarketPrice()
                                : null;
                    } else {
                        precoAtual = investimento.getPrecoMedio();
                    }

                    if (precoAtual == null) {
                        precoAtual = BigDecimal.ZERO;
                    }

                    return converterParaDTO(investimento, precoAtual);
                })
                .toList();
    }

    public InvestimentoResponseDTO buscarPorId(
            String email,
            Long investimentoId
    ) {
        Usuario usuario = buscarUsuario(email);

        Investimento investimento = investimentoRepository
                .findByIdAndUsuarioId(investimentoId, usuario.getId())
                .orElseThrow(() -> new InvestimentoNaoEncontradoException(investimentoId));

        return converterComCotacaoAtual(investimento);
    }

    public void deletar(
            String email,
            Long investimentoId
    ) {
        Usuario usuario = buscarUsuario(email);

        Investimento investimento = investimentoRepository
                .findByIdAndUsuarioId(investimentoId, usuario.getId())
                .orElseThrow(() -> new InvestimentoNaoEncontradoException(investimentoId));

        investimentoRepository.delete(investimento);
    }

    public InvestimentoResponseDTO atualizar(
            String email,
            Long investimentoId,
            InvestimentoAtualizacaoDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);

        Investimento investimento = investimentoRepository
                .findByIdAndUsuarioId(investimentoId, usuario.getId())
                .orElseThrow(() -> new InvestimentoNaoEncontradoException(investimentoId));

        investimento.setTipoAtivo(dto.getTipoAtivo());
        investimento.setDataCompra(dto.getDataCompra());

        Investimento atualizado = investimentoRepository.save(investimento);
        return converterComCotacaoAtual(atualizado);
    }

    private InvestimentoResponseDTO converterComCotacaoAtual(
            Investimento investimento
    ) {
        BigDecimal precoAtual;

        if (usaCotacaoBrapiB3(investimento.getTipoAtivo())) {
            BrapiCotacaoDataDTO cotacao = brapiClient.buscarCotacao(
                    investimento.getTicker()
            );
            precoAtual = cotacao.getRegularMarketPrice();
        } else {
            precoAtual = investimento.getPrecoMedio();
        }

        if (precoAtual == null) {
            precoAtual = BigDecimal.ZERO;
        }

        return converterParaDTO(investimento, precoAtual);
    }

    private InvestimentoResponseDTO converterParaDTO(
            Investimento investimento,
            BigDecimal precoAtual
    ) {
        BigDecimal quantidade = investimento.getQuantidade() == null
                ? BigDecimal.ZERO
                : investimento.getQuantidade();

        BigDecimal precoMedio = investimento.getPrecoMedio() == null
                ? BigDecimal.ZERO
                : investimento.getPrecoMedio();

        BigDecimal valorInvestido = quantidade.multiply(precoMedio);
        BigDecimal valorAtual = quantidade.multiply(precoAtual);
        BigDecimal lucroPrejuizo = valorAtual.subtract(valorInvestido);

        BigDecimal rentabilidade = BigDecimal.ZERO;
        if (valorInvestido.compareTo(BigDecimal.ZERO) > 0) {
            rentabilidade = lucroPrejuizo
                    .divide(valorInvestido, 6, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
        }

        return new InvestimentoResponseDTO(
                investimento.getId(),
                investimento.getTicker(),
                investimento.getNome(),
                investimento.getTipoAtivo(),
                quantidade,
                precoMedio,
                precoAtual,
                valorInvestido.setScale(2, RoundingMode.HALF_UP),
                valorAtual.setScale(2, RoundingMode.HALF_UP),
                lucroPrejuizo.setScale(2, RoundingMode.HALF_UP),
                rentabilidade.setScale(2, RoundingMode.HALF_UP),
                investimento.getDataCompra()
        );
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository
                .findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    private boolean usaCotacaoBrapiB3(TipoAtivo tipoAtivo) {
        if (tipoAtivo == null) {
            return false;
        }

        return switch (tipoAtivo) {
            case ACAO, FII, ETF, BDR -> true;
            default -> false;
        };
    }
}
