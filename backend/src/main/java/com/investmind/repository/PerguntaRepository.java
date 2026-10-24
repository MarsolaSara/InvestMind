package com.investmind.repository;

import com.investmind.entity.Pergunta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PerguntaRepository
        extends JpaRepository<Pergunta, Long> {

    List<Pergunta> findByAtivaTrue();
}