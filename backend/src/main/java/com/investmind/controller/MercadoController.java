package com.investmind.controller;

import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/mercado")
public class MercadoController {

    private final BrapiClient brapiClient;

    public MercadoController(BrapiClient brapiClient) {
        this.brapiClient = brapiClient;
    }

    @GetMapping("/{ticker}")
    public ResponseEntity<BrapiCotacaoDataDTO> buscarCotacao(
            @PathVariable String ticker
    ) {
        return ResponseEntity.ok(
                brapiClient.buscarCotacao(ticker)
        );
    }
}
