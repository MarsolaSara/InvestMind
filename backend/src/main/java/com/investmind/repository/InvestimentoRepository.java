package com.investmind.repository;

import com.investmind.entity.Investimento;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InvestimentoRepository
        extends JpaRepository<Investimento, Long> {

    List<Investimento> findByUsuarioIdAndAtivoTrue(Long usuarioId);

    Optional<Investimento> findByIdAndUsuarioIdAndAtivoTrue(
            Long id,
            Long usuarioId
    );

    Optional<Investimento> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    Optional<Investimento>
    findByUsuarioIdAndTickerAndAtivoTrue(
            Long usuarioId,
            String ticker
    );

    Optional<Investimento> findByUsuarioIdAndChaveIdempotencia(
            Long usuarioId,
            String chaveIdempotencia
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i
            FROM Investimento i
            WHERE i.id = :id
              AND i.usuario.id = :usuarioId
              AND i.ativo = true
            """)
    Optional<Investimento> buscarAtivoParaAtualizacao(
            @Param("id") Long id,
            @Param("usuarioId") Long usuarioId
    );
}
