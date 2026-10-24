package com.investmind.repository;

import com.investmind.entity.MetaFinanceira;
import org.springframework.data.jpa.repository.JpaRepository;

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

    List<MetaFinanceira> findByConcluidaFalse();

    long countByUsuarioIdAndConcluidaFalse(
            Long usuarioId
    );

    long countByUsuarioIdAndConcluidaTrue(
            Long usuarioId
    );
}