package com.investmind.repository;

import com.investmind.entity.HistoricoLogin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HistoricoLoginRepository
        extends JpaRepository<HistoricoLogin, Long> {

    List<HistoricoLogin>
    findTop20ByUsuarioIdOrderByDataDesc(
            Long usuarioId
    );
}