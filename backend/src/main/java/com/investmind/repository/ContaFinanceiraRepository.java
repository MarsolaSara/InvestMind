package com.investmind.repository;

import com.investmind.entity.ContaFinanceira;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ContaFinanceiraRepository
        extends JpaRepository<ContaFinanceira, Long> {

    List<ContaFinanceira> findByUsuarioIdAndAtivaTrueOrderByNomeAsc(
            Long usuarioId
    );

    List<ContaFinanceira>
    findByUsuarioIdAndAtivaTrueAndIncluirPatrimonioTrueOrderByNomeAsc(
            Long usuarioId
    );

    Optional<ContaFinanceira> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    boolean existsByUsuarioIdAndNomeIgnoreCase(
            Long usuarioId,
            String nome
    );

    boolean existsByUsuarioIdAndNomeIgnoreCaseAndIdNot(
            Long usuarioId,
            String nome,
            Long id
    );
}
