package com.investmind.controller;

import com.investmind.controller.support.PaginacaoHttp;
import com.investmind.dto.*;
import com.investmind.service.LancamentoFinanceiroService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/financeiro")
public class FinanceiroController {

    private final LancamentoFinanceiroService financeiroService;

    public FinanceiroController(
            LancamentoFinanceiroService financeiroService
    ) {
        this.financeiroService =
                financeiroService;
    }

    @PostMapping("/lancamentos")
    public ResponseEntity<LancamentoFinanceiroResponseDTO>
    cadastrar(
            Authentication authentication,
            @Valid
            @RequestBody LancamentoFinanceiroCadastroDTO dto
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        financeiroService.cadastrar(
                                authentication.getName(),
                                dto
                        )
                );
    }

    @GetMapping("/lancamentos")
    public ResponseEntity<List<LancamentoFinanceiroResponseDTO>>
    listarMes(
            Authentication authentication,
            @RequestParam int ano,
            @RequestParam int mes,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho
    ) {
        if (PaginacaoHttp.solicitada(pagina, tamanho)) {
            return PaginacaoHttp.responder(
                    financeiroService.listarMes(
                            authentication.getName(),
                            ano,
                            mes,
                            PaginacaoHttp.criar(pagina, tamanho)
                    )
            );
        }
        return ResponseEntity.ok(
                financeiroService.listarMes(
                        authentication.getName(),
                        ano,
                        mes
                )
        );
    }

    @GetMapping("/resumo")
    public ResponseEntity<ResumoFinanceiroMensalDTO>
    resumo(
            Authentication authentication,
            @RequestParam int ano,
            @RequestParam int mes
    ) {

        return ResponseEntity.ok(
                financeiroService.resumoMensal(
                        authentication.getName(),
                        ano,
                        mes
                )
        );
    }

    @GetMapping("/gastos-categoria")
    public ResponseEntity<List<GastoCategoriaDTO>>
    gastosPorCategoria(
            Authentication authentication,
            @RequestParam int ano,
            @RequestParam int mes
    ) {

        return ResponseEntity.ok(
                financeiroService.gastosPorCategoria(
                        authentication.getName(),
                        ano,
                        mes
                )
        );
    }

    @DeleteMapping("/lancamentos/{id}")
    public ResponseEntity<Void> excluir(
            Authentication authentication,
            @PathVariable Long id
    ) {

        financeiroService.excluir(
                authentication.getName(),
                id
        );

        return ResponseEntity
                .noContent()
                .build();
    }
}
