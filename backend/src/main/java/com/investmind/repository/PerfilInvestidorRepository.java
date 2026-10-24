package com.investmind.repository;

import com.investmind.entity.PerfilInvestidor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PerfilInvestidorRepository
        extends JpaRepository<PerfilInvestidor, Long> {

    Optional<PerfilInvestidor> findByUsuarioId(Long usuarioId);
}