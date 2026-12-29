package com.investmind.controller;

import com.investmind.controller.support.PaginacaoHttp;
import com.investmind.dto.CarteiraResumoDTO;
import com.investmind.dto.DistribuicaoAtivoDTO;
import com.investmind.dto.EvolucaoCarteiraDTO;
import com.investmind.entity.Usuario;
import com.investmind.repository.UsuarioRepository;
import com.investmind.service.CarteiraService;
import com.investmind.service.RegraCarteiraService;
import com.investmind.service.SnapshotCarteiraService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/carteira")
public class CarteiraController {

    private final CarteiraService carteiraService;
    private final RegraCarteiraService regraCarteiraService;
    private final UsuarioRepository usuarioRepository;
    private final SnapshotCarteiraService snapshotCarteiraService;

    public CarteiraController(
            CarteiraService carteiraService,
            RegraCarteiraService regraCarteiraService,
            UsuarioRepository usuarioRepository,
            SnapshotCarteiraService snapshotCarteiraService
    ) {
        this.carteiraService = carteiraService;
        this.regraCarteiraService = regraCarteiraService;
        this.usuarioRepository = usuarioRepository;
        this.snapshotCarteiraService = snapshotCarteiraService;
    }

    @GetMapping("/resumo")
    public ResponseEntity<CarteiraResumoDTO> resumo(
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                carteiraService.calcularResumo(
                        authentication.getName()
                )
        );
    }

    @GetMapping("/distribuicao")
    public ResponseEntity<List<DistribuicaoAtivoDTO>>
    distribuicao(
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                carteiraService.calcularDistribuicao(
                        authentication.getName()
                )
        );
    }

    @PostMapping("/analisar")
    public ResponseEntity<Void> analisarCarteira(
            Authentication authentication
    ) {

        Usuario usuario =
                usuarioRepository
                        .findByEmail(
                                authentication.getName()
                        )
                        .orElseThrow();

        regraCarteiraService
                .analisarCarteira(usuario);

        return ResponseEntity
                .noContent()
                .build();
    }

    @GetMapping("/evolucao")
    public ResponseEntity<List<EvolucaoCarteiraDTO>>
    evolucao(
            Authentication authentication,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho
    ) {
        if (PaginacaoHttp.solicitada(pagina, tamanho)) {
            return PaginacaoHttp.responder(
                    snapshotCarteiraService.buscarEvolucao(
                            authentication.getName(),
                            PaginacaoHttp.criar(pagina, tamanho)
                    )
            );
        }
        return ResponseEntity.ok(
                snapshotCarteiraService
                        .buscarEvolucao(
                                authentication.getName()
                        )
        );
    }

    @GetMapping("/evolucao/periodo")
    public ResponseEntity<List<EvolucaoCarteiraDTO>>
    evolucaoPeriodo(
            Authentication authentication,

            @RequestParam LocalDate inicio,
            @RequestParam LocalDate fim,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho
    ) {
        if (PaginacaoHttp.solicitada(pagina, tamanho)) {
            return PaginacaoHttp.responder(
                    snapshotCarteiraService.buscarEvolucaoPeriodo(
                            authentication.getName(),
                            inicio,
                            fim,
                            PaginacaoHttp.criar(pagina, tamanho)
                    )
            );
        }
        return ResponseEntity.ok(
                snapshotCarteiraService
                        .buscarEvolucaoPeriodo(
                                authentication.getName(),
                                inicio,
                                fim
                        )
        );
    }
}
