package com.investmind.controller;

import com.investmind.dto.MetaFinanceiraCadastroDTO;
import com.investmind.dto.MetaFinanceiraResponseDTO;
import com.investmind.service.MetaFinanceiraService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/metas")
public class MetaFinanceiraController {

    private final MetaFinanceiraService metaService;

    public MetaFinanceiraController(
            MetaFinanceiraService metaService
    ) {
        this.metaService = metaService;
    }

    @PostMapping
    public ResponseEntity<MetaFinanceiraResponseDTO> cadastrar(
            Authentication authentication,
            @Valid @RequestBody MetaFinanceiraCadastroDTO dto
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        metaService.cadastrar(
                                authentication.getName(),
                                dto
                        )
                );
    }

    @GetMapping
    public ResponseEntity<List<MetaFinanceiraResponseDTO>> listar(
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                metaService.listar(
                        authentication.getName()
                )
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<MetaFinanceiraResponseDTO> buscar(
            Authentication authentication,
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                metaService.buscarPorId(
                        authentication.getName(),
                        id
                )
        );
    }

    @PatchMapping("/{id}/valor")
    public ResponseEntity<MetaFinanceiraResponseDTO>
    atualizarValor(
            Authentication authentication,
            @PathVariable Long id,
            @RequestParam BigDecimal valor
    ) {

        return ResponseEntity.ok(
                metaService.atualizarValor(
                        authentication.getName(),
                        id,
                        valor
                )
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            Authentication authentication,
            @PathVariable Long id
    ) {

        metaService.excluir(
                authentication.getName(),
                id
        );

        return ResponseEntity
                .noContent()
                .build();
    }
}