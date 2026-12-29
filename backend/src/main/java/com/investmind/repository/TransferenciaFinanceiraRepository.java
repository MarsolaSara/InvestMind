package com.investmind.repository;

import com.investmind.entity.TransferenciaFinanceira;
import com.investmind.enums.StatusTransferencia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransferenciaFinanceiraRepository
        extends JpaRepository<TransferenciaFinanceira, Long> {

    @EntityGraph(attributePaths = {"contaOrigem", "contaDestino"})
    Optional<TransferenciaFinanceira> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    @EntityGraph(attributePaths = {"contaOrigem", "contaDestino"})
    List<TransferenciaFinanceira>
    findByUsuarioIdAndStatusNotAndDataTransferenciaBetweenOrderByDataTransferenciaDesc(
            Long usuarioId,
            StatusTransferencia status,
            LocalDate inicio,
            LocalDate fim
    );

    @EntityGraph(attributePaths = {"contaOrigem", "contaDestino"})
    Slice<TransferenciaFinanceira>
    findByUsuarioIdAndStatusNotAndDataTransferenciaBetweenOrderByDataTransferenciaDescIdDesc(
            Long usuarioId,
            StatusTransferencia status,
            LocalDate inicio,
            LocalDate fim,
            Pageable pageable
    );
}
