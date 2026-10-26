package com.investmind.repository;

import com.investmind.entity.MetaFinanceira;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MetaFinanceiraRepository
        extends JpaRepository<MetaFinanceira, Long> {

    List<MetaFinanceira> findByUsuarioIdOrderByDataLimiteAsc(
            Long usuarioId
    );

    Optional<MetaFinanceira> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    @Query("""
            SELECT m
            FROM MetaFinanceira m
            JOIN FETCH m.usuario u
            WHERE m.concluida = false
              AND u.ativo = true
            """)
    List<MetaFinanceira> buscarPendentesDeUsuariosAtivos();

    long countByUsuarioIdAndConcluidaFalse(
            Long usuarioId
    );

    long countByUsuarioIdAndConcluidaTrue(
            Long usuarioId
    );
}
