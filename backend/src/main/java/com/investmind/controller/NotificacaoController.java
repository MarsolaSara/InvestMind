package com.investmind.controller;

import com.investmind.dto.NotificacaoResponseDTO;
import com.investmind.service.NotificacaoService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notificacoes")
public class NotificacaoController {

    private final NotificacaoService notificacaoService;

    public NotificacaoController(
            NotificacaoService notificacaoService
    ) {
        this.notificacaoService =
                notificacaoService;
    }

    @GetMapping
    public ResponseEntity<List<NotificacaoResponseDTO>>
    listar(
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                notificacaoService.listar(
                        authentication.getName()
                )
        );
    }

    @GetMapping("/nao-lidas")
    public ResponseEntity<List<NotificacaoResponseDTO>>
    listarNaoLidas(
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                notificacaoService.listarNaoLidas(
                        authentication.getName()
                )
        );
    }

    @GetMapping("/nao-lidas/count")
    public ResponseEntity<Long> contarNaoLidas(
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                notificacaoService.contarNaoLidas(
                        authentication.getName()
                )
        );
    }

    @PatchMapping("/{id}/lida")
    public ResponseEntity<NotificacaoResponseDTO>
    marcarComoLida(
            Authentication authentication,
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                notificacaoService.marcarComoLida(
                        authentication.getName(),
                        id
                )
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            Authentication authentication,
            @PathVariable Long id
    ) {

        notificacaoService.excluir(
                authentication.getName(),
                id
        );

        return ResponseEntity
                .noContent()
                .build();
    }

}