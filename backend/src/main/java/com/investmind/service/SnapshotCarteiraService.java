package com.investmind.service;

import com.investmind.dto.CarteiraResumoDTO;
import com.investmind.dto.EvolucaoCarteiraDTO;
import com.investmind.entity.SnapshotCarteira;
import com.investmind.entity.Usuario;
import com.investmind.repository.SnapshotCarteiraRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class SnapshotCarteiraService {

    private final SnapshotCarteiraRepository snapshotRepository;
    private final UsuarioRepository usuarioRepository;
    private final CarteiraService carteiraService;

    public SnapshotCarteiraService(
            SnapshotCarteiraRepository snapshotRepository,
            UsuarioRepository usuarioRepository,
            CarteiraService carteiraService
    ) {
        this.snapshotRepository = snapshotRepository;
        this.usuarioRepository = usuarioRepository;
        this.carteiraService = carteiraService;
    }

    @Transactional
    public void gerarSnapshot(
            Usuario usuario
    ) {

        CarteiraResumoDTO resumo =
                carteiraService.calcularResumo(
                        usuario.getEmail()
                );

        LocalDate hoje =
                LocalDate.now();

        SnapshotCarteira snapshot =
                snapshotRepository
                        .findByUsuarioIdAndDataSnapshot(
                                usuario.getId(),
                                hoje
                        )
                        .orElse(
                                new SnapshotCarteira()
                        );

        snapshot.setUsuario(usuario);
        snapshot.setDataSnapshot(hoje);
        snapshot.setPatrimonioTotal(
                resumo.getPatrimonioTotal()
        );
        snapshot.setValorInvestido(
                resumo.getValorInvestido()
        );
        snapshot.setLucroTotal(
                resumo.getLucroPrejuizo()
        );
        snapshot.setRentabilidadePercentual(
                resumo.getRentabilidadePercentual()
        );

        snapshotRepository.save(snapshot);
    }

    public List<EvolucaoCarteiraDTO> buscarEvolucao(
            String email
    ) {

        Usuario usuario =
                buscarUsuario(email);

        return snapshotRepository
                .findByUsuarioIdOrderByDataSnapshotAsc(
                        usuario.getId()
                )
                .stream()
                .map(this::converter)
                .toList();
    }

    @Transactional(readOnly = true)
    public Slice<EvolucaoCarteiraDTO> buscarEvolucao(
            String email,
            Pageable pageable
    ) {
        Usuario usuario = buscarUsuario(email);
        return snapshotRepository
                .findByUsuarioIdOrderByDataSnapshotAscIdAsc(
                        usuario.getId(),
                        pageable
                )
                .map(this::converter);
    }

    public List<EvolucaoCarteiraDTO> buscarEvolucaoPeriodo(
            String email,
            LocalDate inicio,
            LocalDate fim
    ) {

        if (inicio.isAfter(fim)) {

            throw new IllegalArgumentException(
                    "A data inicial não pode ser posterior à data final"
            );
        }

        Usuario usuario =
                buscarUsuario(email);

        return snapshotRepository
                .findByUsuarioIdAndDataSnapshotBetweenOrderByDataSnapshotAsc(
                        usuario.getId(),
                        inicio,
                        fim
                )
                .stream()
                .map(this::converter)
                .toList();
    }

    @Transactional(readOnly = true)
    public Slice<EvolucaoCarteiraDTO> buscarEvolucaoPeriodo(
            String email,
            LocalDate inicio,
            LocalDate fim,
            Pageable pageable
    ) {
        validarPeriodo(inicio, fim);
        Usuario usuario = buscarUsuario(email);
        return snapshotRepository
                .findByUsuarioIdAndDataSnapshotBetweenOrderByDataSnapshotAscIdAsc(
                        usuario.getId(),
                        inicio,
                        fim,
                        pageable
                )
                .map(this::converter);
    }

    private void validarPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio.isAfter(fim)) {
            throw new IllegalArgumentException(
                    "A data inicial não pode ser posterior à data final"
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

    private EvolucaoCarteiraDTO converter(
            SnapshotCarteira snapshot
    ) {

        return new EvolucaoCarteiraDTO(
                snapshot.getDataSnapshot(),
                snapshot.getPatrimonioTotal(),
                snapshot.getValorInvestido(),
                snapshot.getLucroTotal(),
                snapshot.getRentabilidadePercentual()
        );
    }
}
