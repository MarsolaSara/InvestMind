package com.investmind.repository;

import com.investmind.entity.LancamentoFinanceiro;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface LancamentoFinanceiroRepository
        extends JpaRepository<LancamentoFinanceiro, Long> {

    List<LancamentoFinanceiro>
    findByUsuarioIdAndDataLancamentoBetweenOrderByDataLancamentoDesc(
            Long usuarioId,
            LocalDate inicio,
            LocalDate fim
    );

    Optional<LancamentoFinanceiro>
    findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );
}
