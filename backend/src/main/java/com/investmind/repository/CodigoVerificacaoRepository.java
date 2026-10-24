package com.investmind.repository;

import com.investmind.entity.CodigoVerificacao;
import com.investmind.enums.TipoCodigoVerificacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CodigoVerificacaoRepository
        extends JpaRepository<CodigoVerificacao, Long> {

    Optional<CodigoVerificacao>
    findTopByUsuarioIdAndUsadoFalseOrderByDataCriacaoDesc(
            Long usuarioId
    );

    Optional<CodigoVerificacao>
    findTopByUsuarioIdAndTipoCodigoAndUsadoFalseOrderByDataCriacaoDesc(
            Long usuarioId,
            TipoCodigoVerificacao tipoCodigo
    );
}