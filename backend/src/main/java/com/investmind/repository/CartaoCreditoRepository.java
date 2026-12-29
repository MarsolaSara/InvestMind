package com.investmind.repository;

import com.investmind.entity.CartaoCredito;
import com.investmind.enums.StatusCartao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CartaoCreditoRepository
        extends JpaRepository<CartaoCredito, Long> {

    @EntityGraph(attributePaths = "contaPagamentoPadrao")
    List<CartaoCredito> findByUsuarioIdAndStatusOrderByNomeAsc(
            Long usuarioId,
            StatusCartao status
    );

    @EntityGraph(attributePaths = "contaPagamentoPadrao")
    Optional<CartaoCredito> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c FROM CartaoCredito c
            WHERE c.id = :id AND c.usuario.id = :usuarioId
            """)
    Optional<CartaoCredito> buscarPorIdEUsuarioParaAtualizacao(
            @Param("id") Long id,
            @Param("usuarioId") Long usuarioId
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
