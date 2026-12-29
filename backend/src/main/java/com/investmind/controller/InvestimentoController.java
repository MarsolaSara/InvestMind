package com.investmind.controller;

import com.investmind.dto.InvestimentoCadastroDTO;
import com.investmind.dto.InvestimentoResponseDTO;
import com.investmind.service.InvestimentoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.investmind.dto.InvestimentoAtualizacaoDTO;

import java.util.List;

@RestController
@RequestMapping("/api/investimentos")
public class InvestimentoController {

    private final InvestimentoService investimentoService;

    public InvestimentoController(
            InvestimentoService investimentoService
    ) {
        this.investimentoService =
                investimentoService;
    }

    @PostMapping
    public ResponseEntity<InvestimentoResponseDTO> cadastrar(
            Authentication authentication,
            @RequestHeader(
                    value = "Idempotency-Key",
                    required = false
            ) String chaveIdempotencia,
            @Valid @RequestBody InvestimentoCadastroDTO dto
    ) {

        String email =
                authentication.getName();

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        investimentoService.cadastrar(
                                email,
                                dto,
                                chaveIdempotencia
                        )
                );
    }

    @GetMapping
    public ResponseEntity<List<InvestimentoResponseDTO>>
    listar(
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                investimentoService.listar(
                        authentication.getName()
                )
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<InvestimentoResponseDTO>
    buscarPorId(
            Authentication authentication,
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                investimentoService.buscarPorId(
                        authentication.getName(),
                        id
                )
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(
            Authentication authentication,
            @PathVariable Long id
    ) {

        investimentoService.deletar(
                authentication.getName(),
                id
        );

        return ResponseEntity
                .noContent()
                .build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<InvestimentoResponseDTO> atualizar(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody InvestimentoAtualizacaoDTO dto
    ) {

        return ResponseEntity.ok(
                investimentoService.atualizar(
                        authentication.getName(),
                        id,
                        dto
                )
        );
    }
}
