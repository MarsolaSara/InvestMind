package com.investmind.service;

import com.investmind.dto.CarteiraResumoDTO;
import com.investmind.dto.DashboardResponseDTO;
import com.investmind.dto.ResumoFinanceiroMensalDTO;
import com.investmind.entity.PerfilInvestidor;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoPerfilInvestidor;
import com.investmind.repository.MetaFinanceiraRepository;
import com.investmind.repository.NotificacaoRepository;
import com.investmind.repository.PerfilInvestidorRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class DashboardService {

    private final UsuarioRepository usuarioRepository;
    private final PerfilInvestidorRepository perfilRepository;
    private final MetaFinanceiraRepository metaRepository;
    private final NotificacaoRepository notificacaoRepository;

    private final CarteiraService carteiraService;
    private final LancamentoFinanceiroService financeiroService;

    public DashboardService(
            UsuarioRepository usuarioRepository,
            PerfilInvestidorRepository perfilRepository,
            MetaFinanceiraRepository metaRepository,
            NotificacaoRepository notificacaoRepository,
            CarteiraService carteiraService,
            LancamentoFinanceiroService financeiroService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.perfilRepository = perfilRepository;
        this.metaRepository = metaRepository;
        this.notificacaoRepository = notificacaoRepository;
        this.carteiraService = carteiraService;
        this.financeiroService = financeiroService;
    }

    public DashboardResponseDTO carregar(
            String email
    ) {

        Usuario usuario =
                usuarioRepository
                        .findByEmail(email)
                        .orElseThrow(
                                () -> new RuntimeException(
                                        "Usuário autenticado não encontrado"
                                )
                        );

        LocalDate hoje =
                LocalDate.now();

        CarteiraResumoDTO carteira =
                carteiraService
                        .calcularResumo(email);

        ResumoFinanceiroMensalDTO financeiro =
                financeiroService
                        .resumoMensal(
                                email,
                                hoje.getYear(),
                                hoje.getMonthValue()
                        );

        TipoPerfilInvestidor perfil =
                perfilRepository
                        .findByUsuarioId(
                                usuario.getId()
                        )
                        .map(
                                PerfilInvestidor::getTipoPerfil
                        )
                        .orElse(null);

        long metasAtivas =
                metaRepository
                        .countByUsuarioIdAndConcluidaFalse(
                                usuario.getId()
                        );

        long metasConcluidas =
                metaRepository
                        .countByUsuarioIdAndConcluidaTrue(
                                usuario.getId()
                        );

        long notificacoesNaoLidas =
                notificacaoRepository
                        .countByUsuarioIdAndLidaFalse(
                                usuario.getId()
                        );

        return new DashboardResponseDTO(
                perfil,

                carteira.getPatrimonioTotal(),
                carteira.getValorInvestido(),

                carteira.getLucroPrejuizo(),
                carteira.getLucroRealizado(),
                carteira.getLucroNaoRealizado(),

                carteira.getRentabilidadePercentual(),
                carteira.isRentabilidadeCalculavel(),

                carteira.getQuantidadeAtivos(),

                financeiro.getReceitas(),
                financeiro.getDespesas(),

                financeiro.getAportes(),
                financeiro.getResgates(),

                financeiro.getSaldoLivre(),

                metasAtivas,
                metasConcluidas,

                notificacoesNaoLidas
        );
    }
}
