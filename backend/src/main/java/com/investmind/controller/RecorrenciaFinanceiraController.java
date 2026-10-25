package com.investmind.controller;

import com.investmind.dto.RecorrenciaFinanceiraCadastroDTO;
import com.investmind.dto.RecorrenciaFinanceiraResponseDTO;
import com.investmind.service.RecorrenciaFinanceiraService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recorrencias")
public class RecorrenciaFinanceiraController {

    private final RecorrenciaFinanceiraService recorrenciaService;

    public RecorrenciaFinanceiraController(
            RecorrenciaFinanceiraService recorrenciaService
    ) {
        this.recorrenciaService = recorrenciaService;
    }

    @PostMapping
    public ResponseEntity<RecorrenciaFinanceiraResponseDTO> cadastrar(
            Authentication authentication,
            @Valid @RequestBody RecorrenciaFinanceiraCadastroDTO dto
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(recorrenciaService.cadastrar(
                        authentication.getName(),
                        dto
                ));
    }

    @GetMapping
    public ResponseEntity<List<RecorrenciaFinanceiraResponseDTO>> listar(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                recorrenciaService.listar(authentication.getName())
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<RecorrenciaFinanceiraResponseDTO> buscar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                recorrenciaService.buscarPorId(authentication.getName(), id)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desativar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        recorrenciaService.desativar(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
