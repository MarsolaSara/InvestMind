package com.investmind.controller;

import com.investmind.dto.ContaFinanceiraAtualizacaoDTO;
import com.investmind.dto.ContaFinanceiraCadastroDTO;
import com.investmind.dto.ContaFinanceiraResponseDTO;
import com.investmind.service.ContaFinanceiraService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/contas")
public class ContaFinanceiraController {

    private final ContaFinanceiraService contaService;

    public ContaFinanceiraController(
            ContaFinanceiraService contaService
    ) {
        this.contaService = contaService;
    }

    @PostMapping
    public ResponseEntity<ContaFinanceiraResponseDTO> cadastrar(
            Authentication authentication,
            @Valid @RequestBody ContaFinanceiraCadastroDTO dto
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(contaService.cadastrar(authentication.getName(), dto));
    }

    @GetMapping
    public ResponseEntity<List<ContaFinanceiraResponseDTO>> listar(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                contaService.listar(authentication.getName())
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ContaFinanceiraResponseDTO> buscar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                contaService.buscarPorId(authentication.getName(), id)
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<ContaFinanceiraResponseDTO> atualizar(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody ContaFinanceiraAtualizacaoDTO dto
    ) {
        return ResponseEntity.ok(
                contaService.atualizar(authentication.getName(), id, dto)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desativar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        contaService.desativar(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
