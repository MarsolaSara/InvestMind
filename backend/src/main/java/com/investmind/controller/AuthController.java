package com.investmind.controller;

import com.investmind.dto.*;
import com.investmind.service.AuthService;
import com.investmind.service.RecuperacaoSenhaService;
import com.investmind.service.SessaoAcessoService;
import com.investmind.service.VerificacaoEmailService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final VerificacaoEmailService verificacaoEmailService;
    private final RecuperacaoSenhaService recuperacaoSenhaService;
    private final SessaoAcessoService sessaoAcessoService;

    public AuthController(
            AuthService authService,
            VerificacaoEmailService verificacaoEmailService,
            RecuperacaoSenhaService recuperacaoSenhaService,
            SessaoAcessoService sessaoAcessoService
    ) {
        this.authService = authService;
        this.verificacaoEmailService =
                verificacaoEmailService;
        this.recuperacaoSenhaService = recuperacaoSenhaService;
        this.sessaoAcessoService = sessaoAcessoService;
    }

    @GetMapping("/sessoes")
    public ResponseEntity<SessoesAcessoPaginaDTO> listarSessoes(
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho,
            Authentication authentication,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(sessaoAcessoService.listar(
                authentication.getName(), bearerToken(request), pagina, tamanho
        ));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            Authentication authentication, HttpServletRequest request
    ) {
        return sessaoAcessoService.encerrarAtual(
                authentication.getName(), bearerToken(request)
        ) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/sessoes/{id}")
    public ResponseEntity<Void> encerrarSessao(
            @PathVariable String id, Authentication authentication
    ) {
        return sessaoAcessoService.encerrar(authentication.getName(), id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/sessoes")
    public ResponseEntity<Void> encerrarTodas(Authentication authentication) {
        sessaoAcessoService.encerrarTodas(authentication.getName());
        return ResponseEntity.noContent().build();
    }

    private String bearerToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        return authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7) : "";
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
