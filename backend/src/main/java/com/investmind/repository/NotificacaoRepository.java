package com.investmind.repository;

import com.investmind.entity.Notificacao;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

import java.util.List;

public interface NotificacaoRepository
        extends JpaRepository<Notificacao, Long> {

    List<Notificacao> findByUsuarioIdOrderByDataCriacaoDesc(
            Long usuarioId
    );

    boolean existsByUsuarioIdAndTituloAndLidaFalse(
            Long usuarioId,
            String titulo
    );

    List<Notificacao> findByUsuarioIdAndLidaFalseOrderByDataCriacaoDesc(
            Long usuarioId
    );

    long countByUsuarioIdAndLidaFalse(
            Long usuarioId
    );

    Optional<Notificacao> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    boolean existsByUsuarioIdAndCodigoReferencia(
            Long usuarioId,
            String codigoReferencia
    );
}
