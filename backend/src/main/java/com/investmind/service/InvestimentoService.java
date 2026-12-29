package com.investmind.service;

import com.investmind.dto.InvestimentoAtualizacaoDTO;
import com.investmind.dto.InvestimentoCadastroDTO;
import com.investmind.dto.InvestimentoResponseDTO;
import com.investmind.dto.MovimentacaoCadastroDTO;
import com.investmind.entity.Investimento;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoAtivo;
import com.investmind.enums.TipoMovimentacao;
import com.investmind.exception.BrapiNaoAutorizadoException;
import com.investmind.exception.InvestimentoJaExisteException;
import com.investmind.exception.InvestimentoComSaldoException;
import com.investmind.exception.InvestimentoNaoEncontradoException;
import com.investmind.exception.OperacaoIdempotenteInconsistenteException;
import com.investmind.exception.ServicoMercadoIndisponivelException;
import com.investmind.exception.TickerNaoEncontradoException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.repository.InvestimentoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class InvestimentoService {

    private final InvestimentoRepository investimentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final BrapiClient brapiClient;
    private final MovimentacaoService movimentacaoService;

    public InvestimentoService(
            InvestimentoRepository investimentoRepository,
            UsuarioRepository usuarioRepository,
            BrapiClient brapiClient,
            MovimentacaoService movimentacaoService
    ) {
        this.investimentoRepository = investimentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.brapiClient = brapiClient;
        this.movimentacaoService = movimentacaoService;
    }

    @Transactional
    public InvestimentoResponseDTO cadastrar(
            String email,
            InvestimentoCadastroDTO dto
    ) {
        return cadastrar(email, dto, null);
    }

    @Transactional
    public InvestimentoResponseDTO cadastrar(
            String email,
            InvestimentoCadastroDTO dto,
            String chaveIdempotencia
    ) {
        Usuario usuario = buscarUsuario(email);

        String ticker = dto.getTicker().trim().toUpperCase();
        String chaveNormalizada = normalizarChaveIdempotencia(
                chaveIdempotencia
        );

        if (chaveNormalizada != null) {
            Investimento existente = investimentoRepository
                    .findByUsuarioIdAndChaveIdempotencia(
                            usuario.getId(),
                            chaveNormalizada
                    )
                    .orElse(null);
            if (existente != null) {
                if (!ticker.equals(existente.getTicker())
                        || dto.getTipoAtivo() != existente.getTipoAtivo()) {
                    throw new OperacaoIdempotenteInconsistenteException();
                }

                LocalDate dataExistente = dto.getDataCompra() == null
                        ? existente.getDataCompra()
                        : dto.getDataCompra();
                movimentacaoService.registrar(
                        email,
                        existente.getId(),
                        criarMovimentacaoInicial(dto, dataExistente),
                        chaveNormalizada
                );
                return converterComCotacaoAtual(existente);
            }
        }

        boolean jaExiste = investimentoRepository
                .findByUsuarioIdAndTickerAndAtivoTrue(usuario.getId(), ticker)
                .isPresent();

        if (jaExiste) {
            throw new InvestimentoJaExisteException(ticker);
        }

        // Este é um registro contábil manual. A cotação externa enriquece as
        // consultas, mas não pode impedir a gravação dos dados informados.
        BigDecimal precoAtual = dto.getPrecoMedio();
        String nome = ticker;

        LocalDate dataCompra = dto.getDataCompra() == null
                ? LocalDate.now()
                : dto.getDataCompra();

        Investimento investimento = new Investimento();
        investimento.setUsuario(usuario);
        investimento.setTicker(ticker);
        investimento.setNome(nome);
        investimento.setChaveIdempotencia(chaveNormalizada);
        investimento.setTipoAtivo(dto.getTipoAtivo());
        investimento.setQuantidade(BigDecimal.ZERO);
        investimento.setPrecoMedio(BigDecimal.ZERO);
        investimento.setDataCompra(dataCompra);

        Investimento salvo = investimentoRepository.save(investimento);

        MovimentacaoCadastroDTO movimentacaoInicial = criarMovimentacaoInicial(
                dto,
                dataCompra
        );
        movimentacaoService.registrar(
                email,
                salvo.getId(),
                movimentacaoInicial,
                chaveNormalizada
        );

        Investimento atualizado = investimentoRepository
                .findByIdAndUsuarioIdAndAtivoTrue(
                        salvo.getId(),
                        usuario.getId()
                )
                .orElseThrow(
                        () -> new InvestimentoNaoEncontradoException(salvo.getId())
                );
        return converterParaDTO(atualizado, precoAtual, false);
    }

    @Transactional(readOnly = true)
    public List<InvestimentoResponseDTO> listar(String email) {
        Usuario usuario = buscarUsuario(email);

        List<Investimento> investimentos =
                investimentoRepository.findByUsuarioIdAndAtivoTrue(usuario.getId());

        List<String> tickers = investimentos.stream()
                .filter(i -> usaCotacaoBrapiB3(i.getTipoAtivo()))
                .map(Investimento::getTicker)
                .filter(t -> t != null && !t.isBlank())
                .map(t -> t.trim().toUpperCase())
                .distinct()
                .toList();

        Map<String, BrapiCotacaoDataDTO> cotacoes = buscarCotacoesOpcionais(
                tickers
        );

        return investimentos.stream()
                .map(investimento -> {
                    BigDecimal precoAtual;
                    boolean cotacaoAtualDisponivel = false;

                    if (usaCotacaoBrapiB3(investimento.getTipoAtivo())) {
                        BrapiCotacaoDataDTO cotacao = cotacoes.get(
                                investimento.getTicker().trim().toUpperCase()
                        );

                        precoAtual = cotacao != null
                                ? cotacao.getRegularMarketPrice()
                                : investimento.getPrecoMedio();
                        cotacaoAtualDisponivel = cotacao != null
                                && cotacao.getRegularMarketPrice() != null;
                    } else {
                        precoAtual = investimento.getPrecoMedio();
                    }

                    if (precoAtual == null) {
                        precoAtual = valorOuZero(investimento.getPrecoMedio());
                    }

                    return converterParaDTO(
                            investimento,
                            precoAtual,
                            cotacaoAtualDisponivel
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public InvestimentoResponseDTO buscarPorId(
            String email,
            Long investimentoId
    ) {
        Usuario usuario = buscarUsuario(email);

        Investimento investimento = investimentoRepository
                .findByIdAndUsuarioIdAndAtivoTrue(
                        investimentoId,
                        usuario.getId()
                )
                .orElseThrow(() -> new InvestimentoNaoEncontradoException(investimentoId));

        return converterComCotacaoAtual(investimento);
    }

    @Transactional
    public void deletar(
            String email,
            Long investimentoId
    ) {
        Usuario usuario = buscarUsuario(email);

        Investimento investimento = investimentoRepository
                .buscarAtivoParaAtualizacao(investimentoId, usuario.getId())
                .orElseThrow(() -> new InvestimentoNaoEncontradoException(investimentoId));

        if (investimento.getQuantidade().compareTo(BigDecimal.ZERO) != 0) {
            throw new InvestimentoComSaldoException();
        }

        investimento.desativar();
        investimentoRepository.save(investimento);
    }

    @Transactional
    public InvestimentoResponseDTO atualizar(
            String email,
            Long investimentoId,
            InvestimentoAtualizacaoDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);

        Investimento investimento = investimentoRepository
                .buscarAtivoParaAtualizacao(investimentoId, usuario.getId())
                .orElseThrow(() -> new InvestimentoNaoEncontradoException(investimentoId));

        investimento.setTipoAtivo(dto.getTipoAtivo());

        Investimento atualizado = investimentoRepository.save(investimento);
        return converterComCotacaoAtual(atualizado);
    }

    private InvestimentoResponseDTO converterComCotacaoAtual(
            Investimento investimento
    ) {
        BigDecimal precoAtual;
        boolean cotacaoAtualDisponivel = false;

        if (usaCotacaoBrapiB3(investimento.getTipoAtivo())) {
            try {
                BrapiCotacaoDataDTO cotacao = brapiClient.buscarCotacao(
                        investimento.getTicker()
                );
                precoAtual = cotacao == null
                        ? null : cotacao.getRegularMarketPrice();
                cotacaoAtualDisponivel = precoAtual != null;
            } catch (
                    BrapiNaoAutorizadoException |
                    ServicoMercadoIndisponivelException |
                    TickerNaoEncontradoException exception
            ) {
                precoAtual = investimento.getPrecoMedio();
            }
        } else {
            precoAtual = investimento.getPrecoMedio();
        }

        if (precoAtual == null) {
            precoAtual = valorOuZero(investimento.getPrecoMedio());
        }

        return converterParaDTO(
                investimento,
                precoAtual,
                cotacaoAtualDisponivel
        );
    }

    private InvestimentoResponseDTO converterParaDTO(
            Investimento investimento,
            BigDecimal precoAtual,
            boolean cotacaoAtualDisponivel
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
                cotacaoAtualDisponivel,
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

    private MovimentacaoCadastroDTO criarMovimentacaoInicial(
            InvestimentoCadastroDTO dto,
            LocalDate dataCompra
    ) {
        MovimentacaoCadastroDTO movimentacao = new MovimentacaoCadastroDTO();
        movimentacao.setTipo(TipoMovimentacao.COMPRA);
        movimentacao.setQuantidade(dto.getQuantidade());
        movimentacao.setPrecoUnitario(dto.getPrecoMedio());
        movimentacao.setDataMovimentacao(dataCompra.atStartOfDay());
        movimentacao.setContaId(dto.getContaId());
        return movimentacao;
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

    private Map<String, BrapiCotacaoDataDTO> buscarCotacoesOpcionais(
            List<String> tickers
    ) {
        try {
            return brapiClient.buscarCotacoes(tickers);
        } catch (
                BrapiNaoAutorizadoException |
                ServicoMercadoIndisponivelException |
                TickerNaoEncontradoException exception
        ) {
            return Map.of();
        }
    }

    private BigDecimal valorOuZero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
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
