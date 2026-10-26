package com.investmind.repository;

import com.investmind.entity.DesafioAutenticacao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DesafioAutenticacaoRepository
        extends JpaRepository<DesafioAutenticacao, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT d
            FROM DesafioAutenticacao d
            JOIN FETCH d.usuario
            WHERE d.id = :id
            """)
    Optional<DesafioAutenticacao> buscarParaAtualizacao(
            @Param("id") String id
    );

    @Modifying
    @Query("""
            UPDATE DesafioAutenticacao d
            SET d.usado = true
            WHERE d.usuario.id = :usuarioId
              AND d.usado = false
            """)
    int invalidarPendentesDoUsuario(@Param("usuarioId") Long usuarioId);
}
