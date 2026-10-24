package com.investmind.repository;

import com.investmind.entity.RespostaUsuario;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RespostaUsuarioRepository
        extends JpaRepository<RespostaUsuario, Long> {

    void deleteByUsuarioId(Long usuarioId);
}