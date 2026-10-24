package com.investmind.controller;

import com.investmind.dto.*;
import com.investmind.service.AuthService;
import com.investmind.service.VerificacaoEmailService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final VerificacaoEmailService verificacaoEmailService;

    public AuthController(
            AuthService authService,
            VerificacaoEmailService verificacaoEmailService
    ) {
        this.authService = authService;
        this.verificacaoEmailService =
                verificacaoEmailService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginInicioResponseDTO> login(
            @Valid @RequestBody LoginRequestDTO dto
    ) {

        return ResponseEntity.ok(
                authService.login(dto)
        );
    }

    @PostMapping("/2fa/verificar")
    public ResponseEntity<LoginResponseDTO> verificar2FA(
            @Valid @RequestBody Verificar2FADTO dto
    ) {

        return ResponseEntity.ok(
                authService.verificar2FA(dto)
        );
    }

    @PostMapping("/confirmar-email")
    public ResponseEntity<Void> confirmarEmail(
            @Valid @RequestBody ConfirmarEmailDTO dto
    ) {

        verificacaoEmailService.confirmar(
                dto.getEmail(),
                dto.getCodigo()
        );

        return ResponseEntity
                .noContent()
                .build();
    }

    @PostMapping("/reenviar-codigo")
    public ResponseEntity<Void> reenviarCodigo(
            @Valid @RequestBody ReenviarCodigoDTO dto
    ) {

        verificacaoEmailService.reenviarCodigo(
                dto.getEmail()
        );

        return ResponseEntity
                .noContent()
                .build();
    }

    @PostMapping("/2fa/reenviar")
    public ResponseEntity<Void> reenviar2FA(
            @Valid @RequestBody Reenviar2FADTO dto
    ) {

        authService.reenviar2FA(
                dto.getDesafioId()
        );

        return ResponseEntity
                .noContent()
                .build();
    }
}