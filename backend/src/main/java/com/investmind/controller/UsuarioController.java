package com.investmind.controller;

import com.investmind.dto.UsuarioAtualizacaoDTO;
import com.investmind.dto.UsuarioCadastroDTO;
import com.investmind.dto.UsuarioResponseDTO;
import com.investmind.dto.ExclusaoContaDTO;
import com.investmind.dto.TrocaSenhaDTO;
import com.investmind.dto.HistoricoLoginResponseDTO;
import com.investmind.service.HistoricoLoginService;
import com.investmind.service.ExportacaoPessoalService;
import com.investmind.service.UsuarioService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneOffset;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final HistoricoLoginService historicoLoginService;
    private final ExportacaoPessoalService exportacaoPessoalService;

    public UsuarioController(
            UsuarioService usuarioService,
            HistoricoLoginService historicoLoginService,
            ExportacaoPessoalService exportacaoPessoalService
    ) {
        this.usuarioService = usuarioService;
        this.historicoLoginService = historicoLoginService;
        this.exportacaoPessoalService = exportacaoPessoalService;
    }

    @GetMapping("/me/exportacao")
    public void exportarDadosPessoais(Authentication authentication,
                                     HttpServletResponse response) throws IOException {
        Long usuarioId = exportacaoPessoalService.identificarTitular(authentication.getName());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"investmind-dados-pessoais-"
                        + LocalDate.now(ZoneOffset.UTC) + ".json\"");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        exportacaoPessoalService.escrever(usuarioId, response.getOutputStream());
    }

    @GetMapping("/me/historico-login")
    public ResponseEntity<List<HistoricoLoginResponseDTO>> historicoLogin(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                historicoLoginService.listarDoTitular(authentication.getName())
        );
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
