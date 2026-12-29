package com.investmind.controller;

import com.investmind.controller.support.PaginacaoHttp;
import com.investmind.dto.CompraCartaoCadastroDTO;
import com.investmind.dto.CompraCartaoResponseDTO;
import com.investmind.service.CompraCartaoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/compras-cartao")
public class CompraCartaoController {

    private final CompraCartaoService compraService;

    public CompraCartaoController(CompraCartaoService compraService) {
        this.compraService = compraService;
    }

    @PostMapping
    public ResponseEntity<CompraCartaoResponseDTO> cadastrar(
            Authentication authentication,
            @Valid @RequestBody CompraCartaoCadastroDTO dto
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(compraService.cadastrar(authentication.getName(), dto));
    }

    @GetMapping
    public ResponseEntity<List<CompraCartaoResponseDTO>> listar(
            Authentication authentication,
            @RequestParam(required = false) Long cartaoId,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho
    ) {
        if (cartaoId == null) {
            if (!PaginacaoHttp.solicitada(pagina, tamanho)) {
                throw new IllegalArgumentException(
                        "Informe cartaoId ou solicite paginação para listar compras"
                );
            }
            return PaginacaoHttp.responder(
                    compraService.listarDoUsuario(
                            authentication.getName(),
                            PaginacaoHttp.criar(pagina, tamanho)
                    )
            );
        }
        if (PaginacaoHttp.solicitada(pagina, tamanho)) {
            return PaginacaoHttp.responder(
                    compraService.listar(
                            authentication.getName(),
                            cartaoId,
                            PaginacaoHttp.criar(pagina, tamanho)
                    )
            );
        }
        return ResponseEntity.ok(
                compraService.listar(authentication.getName(), cartaoId)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        compraService.cancelar(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
