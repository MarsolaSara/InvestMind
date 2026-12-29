package com.investmind.service;

import com.investmind.dto.MetaFinanceiraCadastroDTO;
import com.investmind.dto.MetaFinanceiraResponseDTO;
import com.investmind.entity.MetaFinanceira;
import com.investmind.entity.Usuario;
import com.investmind.exception.MetaFinanceiraNaoEncontradaException;
import com.investmind.repository.MetaFinanceiraRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class MetaFinanceiraService {

    private final MetaFinanceiraRepository metaRepository;
    private final UsuarioRepository usuarioRepository;
    private final MetaAutomacaoService metaAutomacaoService;

    public MetaFinanceiraService(
            MetaFinanceiraRepository metaRepository,
            UsuarioRepository usuarioRepository,
            MetaAutomacaoService metaAutomacaoService
    ) {
        this.metaRepository = metaRepository;
        this.usuarioRepository = usuarioRepository;
        this.metaAutomacaoService = metaAutomacaoService;
    }

    @Transactional
    public MetaFinanceiraResponseDTO cadastrar(
            String email,
            MetaFinanceiraCadastroDTO dto
    ) {

        Usuario usuario = buscarUsuario(email);

        MetaFinanceira meta =
                new MetaFinanceira();

        meta.setUsuario(usuario);
        meta.setNome(dto.getNome());
        meta.setValorAlvo(dto.getValorAlvo());
        meta.setValorAtual(dto.getValorAtual());
        meta.setDataLimite(dto.getDataLimite());

        meta.setConcluida(
                dto.getValorAtual()
                        .compareTo(dto.getValorAlvo()) >= 0
        );

        MetaFinanceira salva =
                metaRepository.save(meta);

        metaAutomacaoService.analisarMeta(salva);

        return converter(salva);
    }

    public List<MetaFinanceiraResponseDTO> listar(
            String email
    ) {

        Usuario usuario = buscarUsuario(email);

        return metaRepository
                .findByUsuarioIdOrderByDataLimiteAsc(
                        usuario.getId()
                )
                .stream()
                .map(this::converter)
                .toList();
    }

    public MetaFinanceiraResponseDTO buscarPorId(
            String email,
            Long id
    ) {

        Usuario usuario = buscarUsuario(email);

        MetaFinanceira meta =
                metaRepository
                        .findByIdAndUsuarioId(
                                id,
                                usuario.getId()
                        )
                        .orElseThrow(
                                () ->
                                        new MetaFinanceiraNaoEncontradaException(
                                                id
                                        )
                        );

        return converter(meta);
    }

    public void excluir(
            String email,
            Long id
    ) {

        Usuario usuario = buscarUsuario(email);

        MetaFinanceira meta =
                metaRepository
                        .findByIdAndUsuarioId(
                                id,
                                usuario.getId()
                        )
                        .orElseThrow(
                                () ->
                                        new MetaFinanceiraNaoEncontradaException(
                                                id
                                        )
                        );

        metaRepository.delete(meta);
    }

    @Transactional
    public MetaFinanceiraResponseDTO atualizarValor(
            String email,
            Long id,
            BigDecimal novoValor
    ) {

        Usuario usuario = buscarUsuario(email);

        MetaFinanceira meta =
                metaRepository
                        .findByIdAndUsuarioId(
                                id,
                                usuario.getId()
                        )
                        .orElseThrow(
                                () ->
                                        new MetaFinanceiraNaoEncontradaException(
                                                id
                                        )
                        );

        if (novoValor.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "O valor atual não pode ser negativo"
            );
        }

        meta.setValorAtual(novoValor);

        meta.setConcluida(
                novoValor.compareTo(
                        meta.getValorAlvo()
                ) >= 0
        );

        MetaFinanceira salva =
                metaRepository.save(meta);

        metaAutomacaoService.analisarMeta(salva);

        return converter(salva);
    }

    private Usuario buscarUsuario(String email) {

        return usuarioRepository
                .findByEmail(email)
                .orElseThrow(
                        () -> new RuntimeException(
                                "Usuário autenticado não encontrado"
                        )
                );
    }

    private MetaFinanceiraResponseDTO converter(
            MetaFinanceira meta
    ) {

        BigDecimal valorRestante =
                meta.getValorAlvo()
                        .subtract(meta.getValorAtual());

        if (valorRestante.compareTo(BigDecimal.ZERO) < 0) {
            valorRestante = BigDecimal.ZERO;
        }

        BigDecimal percentualConcluido =
                meta.getValorAtual()
                        .divide(
                                meta.getValorAlvo(),
                                6,
                                RoundingMode.HALF_UP
                        )
                        .multiply(
                                BigDecimal.valueOf(100)
                        );

        if (
                percentualConcluido.compareTo(
                        BigDecimal.valueOf(100)
                ) > 0
        ) {
            percentualConcluido =
                    BigDecimal.valueOf(100);
        }

        long mesesRestantes =
                ChronoUnit.MONTHS.between(
                        LocalDate.now()
                                .withDayOfMonth(1),

                        meta.getDataLimite()
                                .withDayOfMonth(1)
                );

        if (mesesRestantes < 1) {
            mesesRestantes = 1;
        }

        // O menor valor mensal constante em centavos deve cobrir o restante
        // ao longo dos meses calculados, sem sugerir zero para meta pendente.
        BigDecimal valorMensalNecessario =
                valorRestante.divide(
                        BigDecimal.valueOf(
                                mesesRestantes
                        ),
                        2,
                        RoundingMode.CEILING
                );

        return new MetaFinanceiraResponseDTO(
                meta.getId(),
                meta.getNome(),
                meta.getValorAlvo(),
                meta.getValorAtual(),
                valorRestante.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),
                percentualConcluido.setScale(
                        2,
                        RoundingMode.HALF_UP
                ),
                valorMensalNecessario,
                mesesRestantes,
                meta.getDataLimite(),
                meta.getConcluida()
        );
    }
}
