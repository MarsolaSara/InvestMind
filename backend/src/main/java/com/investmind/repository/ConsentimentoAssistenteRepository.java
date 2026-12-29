package com.investmind.repository;

import com.investmind.entity.ConsentimentoAssistente;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ConsentimentoAssistenteRepository
        extends JpaRepository<ConsentimentoAssistente, Long> {

    Optional<ConsentimentoAssistente> findByUsuarioId(Long usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c
            FROM ConsentimentoAssistente c
            WHERE c.usuario.id = :usuarioId
            """)
    Optional<ConsentimentoAssistente> buscarPorUsuarioParaAtualizacao(
            @Param("usuarioId") Long usuarioId
    );
}
