package com.investmind.repository;

import com.investmind.entity.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);

    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("""
            SELECT u
            FROM Usuario u
            WHERE u.ativo = true
              AND u.id > :aposId
            ORDER BY u.id
            """)
    List<Usuario> buscarAtivosAposId(
            @Param("aposId") Long aposId,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT u
            FROM Usuario u
            WHERE LOWER(u.email) = LOWER(:email)
            """)
    Optional<Usuario> buscarPorEmailParaAtualizacao(
            @Param("email") String email
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT u
            FROM Usuario u
            WHERE u.id = :id
            """)
    Optional<Usuario> buscarPorIdParaAtualizacao(@Param("id") Long id);
}
