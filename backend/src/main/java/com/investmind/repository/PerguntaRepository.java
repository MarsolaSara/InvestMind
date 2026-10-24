package com.investmind.repository;

import com.investmind.entity.Pergunta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;

public interface PerguntaRepository
        extends JpaRepository<Pergunta, Long> {

    @EntityGraph(attributePaths = "alternativas")
    List<Pergunta> findByAtivaTrue();
}
