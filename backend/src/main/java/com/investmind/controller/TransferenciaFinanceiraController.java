package com.investmind.controller;

import com.investmind.controller.support.PaginacaoHttp;
import com.investmind.dto.TransferenciaCadastroDTO;
import com.investmind.dto.TransferenciaResponseDTO;
import com.investmind.service.TransferenciaFinanceiraService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transferencias")
public class TransferenciaFinanceiraController {

    private final TransferenciaFinanceiraService transferenciaService;

    public TransferenciaFinanceiraController(
            TransferenciaFinanceiraService transferenciaService
    ) {
        this.transferenciaService = transferenciaService;
    }

    @PostMapping
    public ResponseEntity<TransferenciaResponseDTO> cadastrar(
            Authentication authentication,
            @Valid @RequestBody TransferenciaCadastroDTO dto
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(transferenciaService.cadastrar(
                        authentication.getName(),
                        dto
                ));
    }

    @GetMapping
    public ResponseEntity<List<TransferenciaResponseDTO>> listarMes(
            Authentication authentication,
            @RequestParam int ano,
            @RequestParam int mes,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho
    ) {
        if (PaginacaoHttp.solicitada(pagina, tamanho)) {
            return PaginacaoHttp.responder(
                    transferenciaService.listarMes(
                            authentication.getName(),
                            ano,
                            mes,
                            PaginacaoHttp.criar(pagina, tamanho)
                    )
            );
        }
        return ResponseEntity.ok(
                transferenciaService.listarMes(
                        authentication.getName(),
                        ano,
                        mes
                )
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransferenciaResponseDTO> buscar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                transferenciaService.buscarPorId(
                        authentication.getName(),
                        id
                )
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        transferenciaService.cancelar(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
