package com.investmind.controller;

import com.investmind.controller.support.PaginacaoHttp;
import com.investmind.dto.MovimentacaoCadastroDTO;
import com.investmind.dto.MovimentacaoResponseDTO;
import com.investmind.service.MovimentacaoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(
        "/api/investimentos/{investimentoId}/movimentacoes"
)
public class MovimentacaoController {

    private final MovimentacaoService movimentacaoService;

    public MovimentacaoController(
            MovimentacaoService movimentacaoService
    ) {
        this.movimentacaoService =
                movimentacaoService;
    }

    @PostMapping
    public ResponseEntity<MovimentacaoResponseDTO> registrar(
            Authentication authentication,
            @PathVariable Long investimentoId,
            @RequestHeader(
                    value = "Idempotency-Key",
                    required = false
            ) String chaveIdempotencia,
            @Valid @RequestBody MovimentacaoCadastroDTO dto
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        movimentacaoService.registrar(
                                authentication.getName(),
                                investimentoId,
                                dto,
                                chaveIdempotencia
                        )
                );
    }

    @GetMapping
    public ResponseEntity<List<MovimentacaoResponseDTO>> listar(
            Authentication authentication,
            @PathVariable Long investimentoId,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho
    ) {
        if (PaginacaoHttp.solicitada(pagina, tamanho)) {
            return PaginacaoHttp.responder(
                    movimentacaoService.listar(
                            authentication.getName(),
                            investimentoId,
                            PaginacaoHttp.criar(pagina, tamanho)
                    )
            );
        }
        return ResponseEntity.ok(
                movimentacaoService.listar(
                        authentication.getName(),
                        investimentoId
                )
        );
    }
}
