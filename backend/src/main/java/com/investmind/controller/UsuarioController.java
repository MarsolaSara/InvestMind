package com.investmind.controller;

import com.investmind.dto.UsuarioAtualizacaoDTO;
import com.investmind.dto.UsuarioCadastroDTO;
import com.investmind.dto.UsuarioResponseDTO;
import com.investmind.dto.ExclusaoContaDTO;
import com.investmind.dto.TrocaSenhaDTO;
import com.investmind.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @PostMapping
    public ResponseEntity<UsuarioResponseDTO> cadastrar(
            @Valid @RequestBody UsuarioCadastroDTO dto
    ) {

        UsuarioResponseDTO usuario = usuarioService.cadastrar(dto);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(usuario);
    }

    @GetMapping
    public ResponseEntity<List<UsuarioResponseDTO>> listarTodos() {

        return ResponseEntity.ok(
                usuarioService.listarTodos()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<UsuarioResponseDTO> buscarPorId(
            @PathVariable Long id,
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                usuarioService.buscarPorId(
                        id,
                        authentication.getName()
                )
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<UsuarioResponseDTO> atualizar(
            @PathVariable Long id,
            @Valid @RequestBody UsuarioAtualizacaoDTO dto,
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                usuarioService.atualizar(
                        id,
                        dto,
                        authentication.getName()
                )
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletar(
            @PathVariable Long id,
            Authentication authentication
    ) {

        usuarioService.deletar(id, authentication.getName());

        return ResponseEntity.noContent().build();
    }

    @PutMapping("/me/senha")
    public ResponseEntity<Void> trocarSenha(
            @Valid @RequestBody TrocaSenhaDTO dto,
            Authentication authentication
    ) {
        usuarioService.trocarSenha(authentication.getName(), dto);

        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> excluirPropriaConta(
            @Valid @RequestBody ExclusaoContaDTO dto,
            Authentication authentication
    ) {
        usuarioService.excluirPropriaConta(authentication.getName(), dto);

        return ResponseEntity.noContent().build();
    }
}
