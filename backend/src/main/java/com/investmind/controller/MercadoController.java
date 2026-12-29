package com.investmind.controller;

import com.investmind.dto.MercadoAtivoDetalheDTO;
import com.investmind.dto.MercadoBuscaResponseDTO;
import com.investmind.dto.MercadoHistoricoResponseDTO;
import com.investmind.enums.TipoAtivo;
import com.investmind.integration.BrapiClient;
import com.investmind.integration.dto.BrapiCotacaoDataDTO;
import com.investmind.service.MercadoService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/mercado")
public class MercadoController {

    private final BrapiClient brapiClient;
    private final MercadoService mercadoService;

    public MercadoController(
            BrapiClient brapiClient,
            MercadoService mercadoService
    ) {
        this.brapiClient = brapiClient;
        this.mercadoService = mercadoService;
    }

    @GetMapping("/ativos")
    public ResponseEntity<MercadoBuscaResponseDTO> buscarAtivos(
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(required = false) TipoAtivo tipo,
            @RequestParam(defaultValue = "8") int limite
    ) {
        return ResponseEntity.ok(
                mercadoService.buscarAtivos(busca, tipo, limite)
        );
    }

    @GetMapping("/ativos/{ticker}")
    public ResponseEntity<MercadoAtivoDetalheDTO> buscarDetalhe(
            Authentication authentication,
            @PathVariable String ticker
    ) {
        return ResponseEntity.ok(
                mercadoService.buscarDetalhe(
                        authentication.getName(),
                        ticker
                )
        );
    }

    @GetMapping("/ativos/{ticker}/historico")
    public ResponseEntity<MercadoHistoricoResponseDTO> buscarHistorico(
            @PathVariable String ticker,
            @RequestParam(defaultValue = "3M") String periodo
    ) {
        return ResponseEntity.ok(
                mercadoService.buscarHistorico(ticker, periodo)
        );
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
