package com.investmind.repository;

import com.investmind.entity.CodigoVerificacao;
import com.investmind.enums.TipoCodigoVerificacao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CodigoVerificacaoRepository
        extends JpaRepository<CodigoVerificacao, Long> {

    Optional<CodigoVerificacao>
    findTopByUsuarioIdAndUsadoFalseOrderByDataCriacaoDesc(
            Long usuarioId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CodigoVerificacao>
    findTopByUsuarioIdAndTipoCodigoAndUsadoFalseOrderByDataCriacaoDesc(
            Long usuarioId,
            TipoCodigoVerificacao tipoCodigo
    );

    @Modifying
    @Query("""
            UPDATE CodigoVerificacao c
            SET c.usado = true
            WHERE c.usuario.id = :usuarioId
              AND c.tipoCodigo = :tipo
              AND c.usado = false
            """)
    int invalidarPendentes(
            @Param("usuarioId") Long usuarioId,
            @Param("tipo") TipoCodigoVerificacao tipo
    );

    @Modifying
    @Query("""
            UPDATE CodigoVerificacao c
            SET c.usado = true
            WHERE c.usuario.id = :usuarioId
              AND c.usado = false
            """)
    int invalidarTodosPendentes(@Param("usuarioId") Long usuarioId);
}
