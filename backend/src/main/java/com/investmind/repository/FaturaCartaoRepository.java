package com.investmind.repository;

import com.investmind.entity.FaturaCartao;
import com.investmind.enums.StatusFaturaCartao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FaturaCartaoRepository
        extends JpaRepository<FaturaCartao, Long> {

    Optional<FaturaCartao> findByCartaoIdAndAnoAndMes(
            Long cartaoId,
            Integer ano,
            Integer mes
    );

    Optional<FaturaCartao> findByIdAndCartaoUsuarioId(
            Long id,
            Long usuarioId
    );

    List<FaturaCartao> findByCartaoUsuarioIdOrderByAnoDescMesDesc(
            Long usuarioId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT f
            FROM FaturaCartao f
            WHERE f.status = :status
              AND f.dataFechamento < :data
            """)
    List<FaturaCartao> buscarAbertasParaFechamento(
            @Param("status") StatusFaturaCartao status,
            @Param("data") LocalDate data
    );
}
