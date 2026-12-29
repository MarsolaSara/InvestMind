package com.investmind.controller;

import com.investmind.controller.support.PaginacaoHttp;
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
            Authentication authentication,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho
    ) {
        if (PaginacaoHttp.solicitada(pagina, tamanho)) {
            return PaginacaoHttp.responder(
                    notificacaoService.listar(
                            authentication.getName(),
                            PaginacaoHttp.criar(pagina, tamanho)
                    )
            );
        }
        return ResponseEntity.ok(
                notificacaoService.listar(
                        authentication.getName()
                )
        );
    }

    @GetMapping("/nao-lidas")
    public ResponseEntity<List<NotificacaoResponseDTO>>
    listarNaoLidas(
            Authentication authentication,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho
    ) {
        if (PaginacaoHttp.solicitada(pagina, tamanho)) {
            return PaginacaoHttp.responder(
                    notificacaoService.listarNaoLidas(
                            authentication.getName(),
                            PaginacaoHttp.criar(pagina, tamanho)
                    )
            );
        }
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

    @PatchMapping("/nao-lidas/lida")
    public ResponseEntity<Void> marcarTodasComoLidas(
            Authentication authentication
    ) {
        notificacaoService.marcarTodasComoLidas(authentication.getName());
        return ResponseEntity.noContent().build();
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
