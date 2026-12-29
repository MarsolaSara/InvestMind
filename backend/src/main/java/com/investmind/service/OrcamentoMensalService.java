package com.investmind.service;

import com.investmind.dto.OrcamentoMensalAtualizacaoDTO;
import com.investmind.dto.OrcamentoMensalCadastroDTO;
import com.investmind.dto.OrcamentoMensalResponseDTO;
import com.investmind.entity.OrcamentoMensal;
import com.investmind.entity.Usuario;
import com.investmind.enums.*;
import com.investmind.exception.CategoriaIncompativelException;
import com.investmind.exception.OrcamentoMensalJaExisteException;
import com.investmind.exception.OrcamentoMensalNaoEncontradoException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.LancamentoFinanceiroRepository;
import com.investmind.repository.OrcamentoMensalRepository;
import com.investmind.repository.ParcelaCartaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.repository.projection.ConsumoCategoriaUsuarioProjection;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrcamentoMensalService {

    private static final BigDecimal PERCENTUAL_ALERTA = new BigDecimal("80.00");
    private static final BigDecimal PERCENTUAL_EXCEDIDO = new BigDecimal("100.00");

    private final OrcamentoMensalRepository orcamentoRepository;
    private final LancamentoFinanceiroRepository lancamentoRepository;
    private final ParcelaCartaoRepository parcelaRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoService notificacaoService;

    public OrcamentoMensalService(
            OrcamentoMensalRepository orcamentoRepository,
            LancamentoFinanceiroRepository lancamentoRepository,
            ParcelaCartaoRepository parcelaRepository,
            UsuarioRepository usuarioRepository,
            NotificacaoService notificacaoService
    ) {
        this.orcamentoRepository = orcamentoRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.parcelaRepository = parcelaRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacaoService = notificacaoService;
    }

    @Transactional
    public OrcamentoMensalResponseDTO cadastrar(
            String email,
            OrcamentoMensalCadastroDTO dto
    ) {
        validarCategoria(dto.getCategoria());
        YearMonth competencia = YearMonth.of(dto.getAno(), dto.getMes());
        Usuario usuario = buscarUsuario(email);

        if (orcamentoRepository
                .existsByUsuarioIdAndCategoriaAndAnoAndMesAndAtivoTrue(
                        usuario.getId(),
                        dto.getCategoria(),
                        competencia.getYear(),
                        competencia.getMonthValue()
                )) {
            throw new OrcamentoMensalJaExisteException(
                    dto.getCategoria(),
                    competencia.getYear(),
                    competencia.getMonthValue()
            );
        }

        OrcamentoMensal orcamento = new OrcamentoMensal();
        orcamento.setUsuario(usuario);
        orcamento.setCategoria(dto.getCategoria());
        orcamento.setAno(competencia.getYear());
        orcamento.setMes(competencia.getMonthValue());
        orcamento.setValorLimite(dto.getValorLimite());

        OrcamentoMensal salvo = orcamentoRepository.save(orcamento);
        BigDecimal consumido = calcularConsumo(salvo);
        alertarSeNecessario(salvo, consumido);
        return converter(salvo, consumido);
    }

    @Transactional(readOnly = true)
    public List<OrcamentoMensalResponseDTO> listar(
            String email,
            int ano,
            int mes
    ) {
        Usuario usuario = buscarUsuario(email);
        YearMonth competencia = YearMonth.of(ano, mes);

        List<OrcamentoMensal> orcamentos = orcamentoRepository
                .findByUsuarioIdAndAnoAndMesAndAtivoTrueOrderByCategoriaAsc(
                        usuario.getId(),
                        competencia.getYear(),
                        competencia.getMonthValue()
                );
        Map<ChaveConsumo, BigDecimal> consumos = calcularConsumos(
                orcamentos,
                competencia
        );

        return orcamentos.stream()
                .map(orcamento -> converter(
                        orcamento,
                        consumoOuZero(consumos, orcamento)
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public OrcamentoMensalResponseDTO buscar(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        OrcamentoMensal orcamento = orcamentoRepository
                .findByIdAndUsuarioId(id, usuario.getId())
                .filter(item -> Boolean.TRUE.equals(item.getAtivo()))
                .orElseThrow(() -> new OrcamentoMensalNaoEncontradoException(id));

        return converter(orcamento, calcularConsumo(orcamento));
    }

    @Transactional
    public OrcamentoMensalResponseDTO atualizar(
            String email,
            Long id,
            OrcamentoMensalAtualizacaoDTO dto
    ) {
        Usuario usuario = buscarUsuario(email);
        OrcamentoMensal orcamento = orcamentoRepository
                .buscarAtivoPorIdEUsuarioParaAtualizacao(id, usuario.getId())
                .orElseThrow(() -> new OrcamentoMensalNaoEncontradoException(id));

        orcamento.setValorLimite(dto.getValorLimite());
        OrcamentoMensal salvo = orcamentoRepository.save(orcamento);
        BigDecimal consumido = calcularConsumo(salvo);
        alertarSeNecessario(salvo, consumido);
        return converter(salvo, consumido);
    }

    @Transactional
    public void desativar(String email, Long id) {
        Usuario usuario = buscarUsuario(email);
        OrcamentoMensal orcamento = orcamentoRepository
                .buscarAtivoPorIdEUsuarioParaAtualizacao(id, usuario.getId())
                .orElseThrow(() -> new OrcamentoMensalNaoEncontradoException(id));

        orcamento.desativar();
        orcamentoRepository.save(orcamento);
    }

    @Transactional
    public void avaliar(
            Long usuarioId,
            CategoriaFinanceira categoria,
            YearMonth competencia
    ) {
        orcamentoRepository.buscarAtivoParaAtualizacao(
                usuarioId,
                categoria,
                competencia.getYear(),
                competencia.getMonthValue()
        ).ifPresent(orcamento -> alertarSeNecessario(
                orcamento,
                calcularConsumo(orcamento)
        ));
    }

    @Transactional
    public int avaliarCompetencia(YearMonth competencia) {
        List<OrcamentoMensal> orcamentos = orcamentoRepository
                .buscarAtivosParaAtualizacao(
                        competencia.getYear(),
                        competencia.getMonthValue()
                );
        Map<ChaveConsumo, BigDecimal> consumos = calcularConsumos(
                orcamentos,
                competencia
        );

        orcamentos.forEach(orcamento -> alertarSeNecessario(
                orcamento,
                consumoOuZero(consumos, orcamento)
        ));
        return orcamentos.size();
    }

    @Transactional
    public ResultadoLoteProcessamento avaliarLoteCompetencia(
            YearMonth competencia,
            long aposId,
            int tamanhoLote
    ) {
        List<OrcamentoMensal> orcamentos = orcamentoRepository
                .buscarAtivosParaAtualizacaoAposId(
                        competencia.getYear(),
                        competencia.getMonthValue(),
                        aposId,
                        PageRequest.of(0, tamanhoLote)
                );
        if (orcamentos.isEmpty()) {
            return ResultadoLoteProcessamento.vazio(aposId);
        }

        Map<ChaveConsumo, BigDecimal> consumos = calcularConsumos(
                orcamentos,
                competencia
        );
        orcamentos.forEach(orcamento -> alertarSeNecessario(
                orcamento,
                consumoOuZero(consumos, orcamento)
        ));

        long ultimoId = orcamentos.get(orcamentos.size() - 1).getId();
        return new ResultadoLoteProcessamento(
                ultimoId,
                orcamentos.size(),
                orcamentos.size()
        );
    }

    private Map<ChaveConsumo, BigDecimal> calcularConsumos(
            List<OrcamentoMensal> orcamentos,
            YearMonth competencia
    ) {
        if (orcamentos.isEmpty()) {
            return Map.of();
        }

        List<Long> usuarioIds = orcamentos.stream()
                .map(orcamento -> orcamento.getUsuario().getId())
                .distinct()
                .toList();
        LocalDate inicio = competencia.atDay(1);
        LocalDate fim = competencia.atEndOfMonth();
        Map<ChaveConsumo, BigDecimal> consumos = new HashMap<>();

        adicionarConsumos(
                consumos,
                lancamentoRepository.resumirDespesasPorUsuariosECategorias(
                        usuarioIds,
                        TipoLancamento.DESPESA,
                        StatusLancamento.EFETIVADO,
                        inicio,
                        fim
                )
        );
        adicionarConsumos(
                consumos,
                parcelaRepository.resumirPorUsuariosCategoriasEVencimento(
                        usuarioIds,
                        StatusParcelaCartao.CANCELADA,
                        inicio,
                        fim
                )
        );

        consumos.replaceAll((chave, valor) -> valor.setScale(
                2,
                RoundingMode.HALF_UP
        ));
        return consumos;
    }

    private void adicionarConsumos(
            Map<ChaveConsumo, BigDecimal> consumos,
            List<ConsumoCategoriaUsuarioProjection> resumos
    ) {
        for (ConsumoCategoriaUsuarioProjection resumo : resumos) {
            consumos.merge(
                    new ChaveConsumo(
                            resumo.getUsuarioId(),
                            resumo.getCategoria()
                    ),
                    valorOuZero(resumo.getValor()),
                    BigDecimal::add
            );
        }
    }

    private BigDecimal calcularConsumo(OrcamentoMensal orcamento) {
        YearMonth competencia = YearMonth.of(
                orcamento.getAno(),
                orcamento.getMes()
        );
        LocalDate inicio = competencia.atDay(1);
        LocalDate fim = competencia.atEndOfMonth();

        BigDecimal lancamentos = lancamentoRepository
                .somarPorUsuarioCategoriaTipoEPeriodo(
                        orcamento.getUsuario().getId(),
                        orcamento.getCategoria(),
                        TipoLancamento.DESPESA,
                        StatusLancamento.EFETIVADO,
                        inicio,
                        fim
                );
        BigDecimal parcelas = parcelaRepository
                .somarPorUsuarioCategoriaEVencimento(
                        orcamento.getUsuario().getId(),
                        orcamento.getCategoria(),
                        StatusParcelaCartao.CANCELADA,
                        inicio,
                        fim
                );

        return valorOuZero(lancamentos)
                .add(valorOuZero(parcelas))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private void alertarSeNecessario(
            OrcamentoMensal orcamento,
            BigDecimal consumido
    ) {
        BigDecimal percentual = calcularPercentual(
                consumido,
                orcamento.getValorLimite()
        );
        String categoria = formatarCategoria(orcamento.getCategoria());
        String competencia = "%02d/%d".formatted(
                orcamento.getMes(),
                orcamento.getAno()
        );

        if (consumido.compareTo(orcamento.getValorLimite()) >= 0) {
            notificacaoService.criarSeNaoExistir(
                    orcamento.getUsuario(),
                    "Orçamento excedido: " + categoria,
                    "O orçamento de " + categoria + " para " + competencia
                            + " atingiu R$ " + consumido
                            + " de R$ " + orcamento.getValorLimite() + ".",
                    TipoNotificacao.RISCO,
                    criarCodigoReferencia(orcamento, "100")
            );
        } else if (atingiuFaixaDeAlerta(
                consumido, orcamento.getValorLimite())) {
            notificacaoService.criarSeNaoExistir(
                    orcamento.getUsuario(),
                    "Orçamento próximo do limite: " + categoria,
                    "O orçamento de " + categoria + " para " + competencia
                            + " já consumiu " + percentual
                            + "% (arredondado) do limite (R$ " + consumido
                            + " de R$ " + orcamento.getValorLimite() + ").",
                    TipoNotificacao.ALERTA,
                    criarCodigoReferencia(orcamento, "80")
            );
        }
    }

    private OrcamentoMensalResponseDTO converter(
            OrcamentoMensal orcamento,
            BigDecimal consumido
    ) {
        BigDecimal percentual = calcularPercentual(
                consumido,
                orcamento.getValorLimite()
        );
        return new OrcamentoMensalResponseDTO(
                orcamento.getId(),
                orcamento.getCategoria(),
                orcamento.getAno(),
                orcamento.getMes(),
                orcamento.getValorLimite(),
                consumido,
                orcamento.getValorLimite().subtract(consumido),
                percentual,
                definirStatus(consumido, orcamento.getValorLimite()),
                orcamento.getDataCriacao(),
                orcamento.getDataAtualizacao()
        );
    }

    private BigDecimal calcularPercentual(
            BigDecimal consumido,
            BigDecimal limite
    ) {
        return consumido
                .multiply(new BigDecimal("100"))
                .divide(limite, 2, RoundingMode.HALF_UP);
    }

    private StatusOrcamentoMensal definirStatus(
            BigDecimal consumido,
            BigDecimal limite
    ) {
        if (consumido.compareTo(limite) >= 0) {
            return StatusOrcamentoMensal.EXCEDIDO;
        }
        if (atingiuFaixaDeAlerta(consumido, limite)) {
            return StatusOrcamentoMensal.ALERTA;
        }
        return StatusOrcamentoMensal.DENTRO_DO_LIMITE;
    }

    private boolean atingiuFaixaDeAlerta(
            BigDecimal consumido,
            BigDecimal limite
    ) {
        // Arredondar o percentual antes de comparar anteciparia o alerta.
        return consumido.multiply(PERCENTUAL_EXCEDIDO)
                .compareTo(limite.multiply(PERCENTUAL_ALERTA)) >= 0;
    }

    private void validarCategoria(CategoriaFinanceira categoria) {
        if (!categoria.compativelCom(TipoLancamento.DESPESA)) {
            throw new CategoriaIncompativelException();
        }
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    private BigDecimal valorOuZero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private String criarCodigoReferencia(
            OrcamentoMensal orcamento,
            String nivel
    ) {
        return "ORCAMENTO:" + orcamento.getId() + ":" + nivel;
    }

    private String formatarCategoria(CategoriaFinanceira categoria) {
        String texto = categoria.name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }

    private ChaveConsumo chave(OrcamentoMensal orcamento) {
        return new ChaveConsumo(
                orcamento.getUsuario().getId(),
                orcamento.getCategoria()
        );
    }

    private BigDecimal consumoOuZero(
            Map<ChaveConsumo, BigDecimal> consumos,
            OrcamentoMensal orcamento
    ) {
        return consumos.getOrDefault(chave(orcamento), BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private record ChaveConsumo(
            Long usuarioId,
            CategoriaFinanceira categoria
    ) {
    }
}
