package com.investmind.controller;

import com.investmind.dto.CartaoCreditoCadastroDTO;
import com.investmind.dto.CartaoCreditoResponseDTO;
import com.investmind.service.CartaoCreditoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cartoes")
public class CartaoCreditoController {

    private final CartaoCreditoService cartaoService;

    public CartaoCreditoController(CartaoCreditoService cartaoService) {
        this.cartaoService = cartaoService;
    }

    @PostMapping
    public ResponseEntity<CartaoCreditoResponseDTO> cadastrar(
            Authentication authentication,
            @Valid @RequestBody CartaoCreditoCadastroDTO dto
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cartaoService.cadastrar(authentication.getName(), dto));
    }

    @GetMapping
    public ResponseEntity<List<CartaoCreditoResponseDTO>> listar(
            Authentication authentication
    ) {
        return ResponseEntity.ok(cartaoService.listar(authentication.getName()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CartaoCreditoResponseDTO> buscar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                cartaoService.buscarPorId(authentication.getName(), id)
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<CartaoCreditoResponseDTO> atualizar(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody CartaoCreditoCadastroDTO dto
    ) {
        return ResponseEntity.ok(
                cartaoService.atualizar(authentication.getName(), id, dto)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desativar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        cartaoService.desativar(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
