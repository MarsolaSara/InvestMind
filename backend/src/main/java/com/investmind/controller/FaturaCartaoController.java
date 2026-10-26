package com.investmind.controller;

import com.investmind.dto.FaturaCartaoResponseDTO;
import com.investmind.service.FaturaCartaoService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/faturas-cartao")
public class FaturaCartaoController {

    private final FaturaCartaoService faturaService;

    public FaturaCartaoController(FaturaCartaoService faturaService) {
        this.faturaService = faturaService;
    }

    @GetMapping
    public ResponseEntity<List<FaturaCartaoResponseDTO>> listar(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                faturaService.listar(authentication.getName())
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<FaturaCartaoResponseDTO> buscar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                faturaService.buscar(authentication.getName(), id)
        );
    }
}
