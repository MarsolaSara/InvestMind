package com.investmind.repository;

import com.investmind.entity.Movimentacao;
import com.investmind.enums.TipoMovimentacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface MovimentacaoRepository
        extends JpaRepository<Movimentacao, Long> {

    List<Movimentacao>
    findByInvestimentoIdOrderByDataMovimentacaoDesc(
            Long investimentoId
    );

    List<Movimentacao> findByInvestimentoUsuarioId(
            Long usuarioId
    );

    List<Movimentacao>
    findByInvestimentoUsuarioIdAndTipoAndDataMovimentacaoBetween(
            Long usuarioId,
            TipoMovimentacao tipo,
            LocalDateTime inicio,
            LocalDateTime fim
    );
}