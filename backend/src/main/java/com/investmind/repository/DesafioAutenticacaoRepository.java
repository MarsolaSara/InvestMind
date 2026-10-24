package com.investmind.repository;

import com.investmind.entity.DesafioAutenticacao;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DesafioAutenticacaoRepository
        extends JpaRepository<DesafioAutenticacao, String> {
}