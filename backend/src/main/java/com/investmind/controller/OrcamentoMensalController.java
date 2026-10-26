package com.investmind.controller;

import com.investmind.dto.OrcamentoMensalAtualizacaoDTO;
import com.investmind.dto.OrcamentoMensalCadastroDTO;
import com.investmind.dto.OrcamentoMensalResponseDTO;
import com.investmind.service.OrcamentoMensalService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orcamentos")
public class OrcamentoMensalController {

    private final OrcamentoMensalService orcamentoService;

    public OrcamentoMensalController(
            OrcamentoMensalService orcamentoService
    ) {
        this.orcamentoService = orcamentoService;
    }

    @PostMapping
    public ResponseEntity<OrcamentoMensalResponseDTO> cadastrar(
            Authentication authentication,
            @Valid @RequestBody OrcamentoMensalCadastroDTO dto
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                orcamentoService.cadastrar(authentication.getName(), dto)
        );
    }

    @GetMapping
    public ResponseEntity<List<OrcamentoMensalResponseDTO>> listar(
            Authentication authentication,
            @RequestParam int ano,
            @RequestParam int mes
    ) {
        return ResponseEntity.ok(
                orcamentoService.listar(authentication.getName(), ano, mes)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrcamentoMensalResponseDTO> buscar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                orcamentoService.buscar(authentication.getName(), id)
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<OrcamentoMensalResponseDTO> atualizar(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody OrcamentoMensalAtualizacaoDTO dto
    ) {
        return ResponseEntity.ok(
                orcamentoService.atualizar(authentication.getName(), id, dto)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desativar(
            Authentication authentication,
            @PathVariable Long id
    ) {
        orcamentoService.desativar(authentication.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
