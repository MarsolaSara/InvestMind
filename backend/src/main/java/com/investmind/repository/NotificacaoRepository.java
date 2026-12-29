package com.investmind.repository;

import com.investmind.entity.Notificacao;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

import java.util.List;

public interface NotificacaoRepository
        extends JpaRepository<Notificacao, Long> {

    List<Notificacao> findByUsuarioIdOrderByDataCriacaoDesc(
            Long usuarioId
    );

    Slice<Notificacao> findByUsuarioIdOrderByDataCriacaoDescIdDesc(
            Long usuarioId,
            Pageable pageable
    );

    boolean existsByUsuarioIdAndTituloAndLidaFalse(
            Long usuarioId,
            String titulo
    );

    List<Notificacao> findByUsuarioIdAndLidaFalseOrderByDataCriacaoDesc(
            Long usuarioId
    );

    Slice<Notificacao> findByUsuarioIdAndLidaFalseOrderByDataCriacaoDescIdDesc(
            Long usuarioId,
            Pageable pageable
    );

    long countByUsuarioIdAndLidaFalse(
            Long usuarioId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Notificacao n
            SET n.lida = true
            WHERE n.usuario.id = :usuarioId
              AND n.lida = false
            """)
    int marcarTodasComoLidas(@Param("usuarioId") Long usuarioId);

    Optional<Notificacao> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    boolean existsByUsuarioIdAndCodigoReferencia(
            Long usuarioId,
            String codigoReferencia
    );
}
