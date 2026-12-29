package com.investmind.service;

import com.investmind.dto.CarteiraResumoDTO;
import com.investmind.dto.MetaFinanceiraResponseDTO;
import com.investmind.dto.OrcamentoMensalResponseDTO;
import com.investmind.dto.ResumoFinanceiroMensalDTO;
import com.investmind.entity.PerfilInvestidor;
import com.investmind.enums.StatusOrcamentoMensal;
import com.investmind.enums.TipoPerfilInvestidor;
import com.investmind.integration.ai.AssistenteContextoMinimizado;
import com.investmind.repository.PerfilInvestidorRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

@Service
public class AssistenteContextoService {

    private final CarteiraService carteiraService;
    private final LancamentoFinanceiroService financeiroService;
    private final MetaFinanceiraService metaService;
    private final OrcamentoMensalService orcamentoService;
    private final PerfilInvestidorRepository perfilRepository;

    public AssistenteContextoService(
            CarteiraService carteiraService,
            LancamentoFinanceiroService financeiroService,
            MetaFinanceiraService metaService,
            OrcamentoMensalService orcamentoService,
            PerfilInvestidorRepository perfilRepository
    ) {
        this.carteiraService = carteiraService;
        this.financeiroService = financeiroService;
        this.metaService = metaService;
        this.orcamentoService = orcamentoService;
        this.perfilRepository = perfilRepository;
    }

    public AssistenteContextoMinimizado montar(
            String email,
            Long usuarioId
    ) {
        YearMonth competencia = YearMonth.now();
        YearMonth anterior = competencia.minusMonths(1);

        ResumoFinanceiroMensalDTO financeiro = financeiroService.resumoMensal(
                email,
                competencia.getYear(),
                competencia.getMonthValue()
        );
        ResumoFinanceiroMensalDTO financeiroAnterior =
                financeiroService.resumoMensal(
                        email,
                        anterior.getYear(),
                        anterior.getMonthValue()
                );
        CarteiraResumoDTO carteira = carteiraService.calcularResumo(email);
        List<MetaFinanceiraResponseDTO> metas = metaService.listar(email);
        List<OrcamentoMensalResponseDTO> orcamentos = orcamentoService.listar(
                email,
                competencia.getYear(),
                competencia.getMonthValue()
        );

        long metasAtivas = metas.stream()
                .filter(meta -> !Boolean.TRUE.equals(meta.getConcluida()))
                .count();
        long metasConcluidas = metas.size() - metasAtivas;
        BigDecimal valorMensalMetas = metas.stream()
                .filter(meta -> !Boolean.TRUE.equals(meta.getConcluida()))
                .map(MetaFinanceiraResponseDTO::getValorMensalNecessario)
                .map(this::valorOuZero)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int orcamentosEmAlerta = (int) orcamentos.stream()
                .filter(orcamento -> orcamento.status()
                        == StatusOrcamentoMensal.ALERTA)
                .count();
        int orcamentosExcedidos = (int) orcamentos.stream()
                .filter(orcamento -> orcamento.status()
                        == StatusOrcamentoMensal.EXCEDIDO)
                .count();

        TipoPerfilInvestidor perfil = perfilRepository
                .findByUsuarioId(usuarioId)
                .map(PerfilInvestidor::getTipoPerfil)
                .orElse(null);

        return new AssistenteContextoMinimizado(
                competencia.toString(),
                perfil,
                valorOuZero(financeiro.getReceitas()),
                valorOuZero(financeiro.getDespesas()),
                valorOuZero(financeiroAnterior.getDespesas()),
                valorOuZero(financeiro.getSaldoLivre()),
                valorOuZero(financeiro.getAportes()),
                valorOuZero(financeiro.getResgates()),
                valorOuZero(carteira.getPatrimonioTotal()),
                valorOuZero(carteira.getSaldoContas()),
                valorOuZero(carteira.getValorAtualInvestimentos()),
                valorOuZero(carteira.getFaturasEmAberto()),
                carteira.getQuantidadeAtivos(),
                metasAtivas,
                metasConcluidas,
                valorMensalMetas,
                orcamentos.size(),
                orcamentosEmAlerta,
                orcamentosExcedidos
        );
    }

    private BigDecimal valorOuZero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
