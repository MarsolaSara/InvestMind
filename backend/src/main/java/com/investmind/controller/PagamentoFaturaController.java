package com.investmind.controller;

import com.investmind.dto.PagamentoFaturaResponseDTO;
import com.investmind.service.PagamentoFaturaService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pagamentos-fatura")
public class PagamentoFaturaController {

    private final PagamentoFaturaService pagamentoService;

    public PagamentoFaturaController(
            PagamentoFaturaService pagamentoService
    ) {
        this.pagamentoService = pagamentoService;
    }

    @GetMapping
    public ResponseEntity<List<PagamentoFaturaResponseDTO>> listar(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                pagamentoService.listar(authentication.getName())
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<PagamentoFaturaResponseDTO> buscar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                pagamentoService.buscar(authentication.getName(), id)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        pagamentoService.cancelar(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
