package com.investmind.controller;

import com.investmind.dto.PerfilInvestidorResponseDTO;
import com.investmind.dto.PerguntaResponseDTO;
import com.investmind.dto.QuestionarioPerfilDTO;
import com.investmind.service.PerfilInvestidorService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import java.util.List;

@RestController
@RequestMapping("/api/perfil")
public class PerfilInvestidorController {

    private final PerfilInvestidorService perfilInvestidorService;

    public PerfilInvestidorController(
            PerfilInvestidorService perfilInvestidorService
    ) {
        this.perfilInvestidorService =
                perfilInvestidorService;
    }

    @PostMapping("/respostas")
    public ResponseEntity<PerfilInvestidorResponseDTO>
    calcularPerfil(
            Authentication authentication,
            @Valid @RequestBody QuestionarioPerfilDTO dto
    ) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                perfilInvestidorService
                        .calcularPerfil(
                                email,
                                dto
                        )
        );
    }

    @GetMapping("/questionario")
    public ResponseEntity<List<PerguntaResponseDTO>>
    listarQuestionario() {

        return ResponseEntity.ok(
                perfilInvestidorService.listarQuestionario()
        );
    }

    @GetMapping("/meu-perfil")
    public ResponseEntity<PerfilInvestidorResponseDTO>
    buscarMeuPerfil(
            Authentication authentication
    ) {

        String email =
                authentication.getName();

        return ResponseEntity.ok(
                perfilInvestidorService
                        .buscarMeuPerfil(email)
        );
    }
}