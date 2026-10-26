package com.investmind.controller;

import com.investmind.dto.*;
import com.investmind.service.AuthService;
import com.investmind.service.RecuperacaoSenhaService;
import com.investmind.service.VerificacaoEmailService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final VerificacaoEmailService verificacaoEmailService;
    private final RecuperacaoSenhaService recuperacaoSenhaService;

    public AuthController(
            AuthService authService,
            VerificacaoEmailService verificacaoEmailService,
            RecuperacaoSenhaService recuperacaoSenhaService
    ) {
        this.authService = authService;
        this.verificacaoEmailService =
                verificacaoEmailService;
        this.recuperacaoSenhaService = recuperacaoSenhaService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginInicioResponseDTO> login(
            @Valid @RequestBody LoginRequestDTO dto,
            HttpServletRequest request
    ) {

        return ResponseEntity.ok(
                authService.login(
                        dto,
                        request.getRemoteAddr(),
                        request.getHeader("User-Agent")
                )
        );
    }

    @PostMapping("/2fa/verificar")
    public ResponseEntity<LoginResponseDTO> verificar2FA(
            @Valid @RequestBody Verificar2FADTO dto,
            HttpServletRequest request
    ) {

        return ResponseEntity.ok(
                authService.verificar2FA(
                        dto,
                        request.getRemoteAddr(),
                        request.getHeader("User-Agent")
                )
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

    @PostMapping("/senha/recuperacao/solicitar")
    public ResponseEntity<Void> solicitarRecuperacaoSenha(
            @Valid @RequestBody SolicitarRecuperacaoSenhaDTO dto
    ) {
        recuperacaoSenhaService.solicitar(dto.getEmail());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/senha/recuperacao/redefinir")
    public ResponseEntity<Void> redefinirSenha(
            @Valid @RequestBody RedefinirSenhaDTO dto
    ) {
        recuperacaoSenhaService.redefinir(dto);
        return ResponseEntity.noContent().build();
    }
}
