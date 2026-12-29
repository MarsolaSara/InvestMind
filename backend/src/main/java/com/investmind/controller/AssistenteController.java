package com.investmind.controller;

import com.investmind.dto.AssistenteConsentimentoRequestDTO;
import com.investmind.dto.AssistentePerguntaDTO;
import com.investmind.dto.AssistenteRespostaDTO;
import com.investmind.dto.AssistenteResumoDTO;
import com.investmind.dto.AssistenteStatusDTO;
import com.investmind.service.AssistenteService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistente")
public class AssistenteController {

    private final AssistenteService assistenteService;

    public AssistenteController(AssistenteService assistenteService) {
        this.assistenteService = assistenteService;
    }

    @GetMapping("/status")
    public ResponseEntity<AssistenteStatusDTO> status(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                assistenteService.status(authentication.getName())
        );
    }

    @PutMapping("/consentimento")
    public ResponseEntity<AssistenteStatusDTO> aceitarConsentimento(
            Authentication authentication,
            @Valid @RequestBody AssistenteConsentimentoRequestDTO request
    ) {
        return ResponseEntity.ok(
                assistenteService.aceitarConsentimento(
                        authentication.getName(),
                        request
                )
        );
    }

    @DeleteMapping("/consentimento")
    public ResponseEntity<AssistenteStatusDTO> revogarConsentimento(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                assistenteService.revogarConsentimento(
                        authentication.getName()
                )
        );
    }

    @GetMapping("/insights")
    public ResponseEntity<AssistenteResumoDTO> insights(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                assistenteService.gerarInsights(authentication.getName())
        );
    }

    @PostMapping("/perguntas")
    public ResponseEntity<AssistenteRespostaDTO> perguntar(
            Authentication authentication,
            @Valid @RequestBody AssistentePerguntaDTO request
    ) {
        return ResponseEntity.ok(
                assistenteService.responder(authentication.getName(), request)
        );
    }
}
