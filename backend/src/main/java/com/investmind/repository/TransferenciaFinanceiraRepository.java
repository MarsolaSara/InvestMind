package com.investmind.repository;

import com.investmind.entity.TransferenciaFinanceira;
import com.investmind.enums.StatusTransferencia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransferenciaFinanceiraRepository
        extends JpaRepository<TransferenciaFinanceira, Long> {

    Optional<TransferenciaFinanceira> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    List<TransferenciaFinanceira>
    findByUsuarioIdAndStatusNotAndDataTransferenciaBetweenOrderByDataTransferenciaDesc(
            Long usuarioId,
            StatusTransferencia status,
            LocalDate inicio,
            LocalDate fim
    );
}
