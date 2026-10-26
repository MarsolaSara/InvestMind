package com.investmind.controller;

import com.investmind.dto.FaturaCartaoResponseDTO;
import com.investmind.dto.PagamentoFaturaCadastroDTO;
import com.investmind.dto.PagamentoFaturaResponseDTO;
import com.investmind.service.FaturaCartaoService;
import com.investmind.service.PagamentoFaturaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/faturas-cartao")
public class FaturaCartaoController {

    private final FaturaCartaoService faturaService;
    private final PagamentoFaturaService pagamentoService;

    public FaturaCartaoController(
            FaturaCartaoService faturaService,
            PagamentoFaturaService pagamentoService
    ) {
        this.faturaService = faturaService;
        this.pagamentoService = pagamentoService;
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

    @PostMapping("/{id}/pagamentos")
    public ResponseEntity<PagamentoFaturaResponseDTO> pagar(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody PagamentoFaturaCadastroDTO dto
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                pagamentoService.pagar(authentication.getName(), id, dto)
        );
    }
}
