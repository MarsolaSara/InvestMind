package com.investmind.repository;

import com.investmind.entity.SessaoAcesso;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface SessaoAcessoRepository extends JpaRepository<SessaoAcesso, String> {

    boolean existsByIdAndUsuarioIdAndDataRevogacaoIsNullAndDataExpiracaoAfter(
            String id, Long usuarioId, LocalDateTime agora
    );

    Slice<SessaoAcesso> findByUsuarioIdAndDataRevogacaoIsNullAndDataExpiracaoAfter(
            Long usuarioId, LocalDateTime agora, Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SessaoAcesso s WHERE s.id = :id AND s.usuario.id = :usuarioId")
    Optional<SessaoAcesso> buscarDoUsuarioParaAtualizacao(
            @Param("id") String id, @Param("usuarioId") Long usuarioId
    );

    @Modifying
    @Query("""
            UPDATE SessaoAcesso s SET s.dataRevogacao = :agora
            WHERE s.usuario.id = :usuarioId AND s.dataRevogacao IS NULL
            """)
    int revogarTodas(@Param("usuarioId") Long usuarioId,
                     @Param("agora") LocalDateTime agora);
}
