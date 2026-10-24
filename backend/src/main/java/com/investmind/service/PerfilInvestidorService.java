package com.investmind.service;

import com.investmind.dto.*;
import com.investmind.entity.*;
import com.investmind.enums.TipoPerfilInvestidor;
import com.investmind.exception.AlternativaNaoEncontradaException;
import com.investmind.exception.PerguntaRespondidaMaisDeUmaVezException;
import com.investmind.exception.QuestionarioIncompletoException;
import com.investmind.exception.RespostaQuestionarioInvalidaException;
import com.investmind.exception.UsuarioNaoEncontradoException;
import com.investmind.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

@Service
public class PerfilInvestidorService {

    private final UsuarioRepository usuarioRepository;
    private final AlternativaRepository alternativaRepository;
    private final RespostaUsuarioRepository respostaUsuarioRepository;
    private final PerfilInvestidorRepository perfilInvestidorRepository;
    private final PerguntaRepository perguntaRepository;

    public PerfilInvestidorService(
            UsuarioRepository usuarioRepository,
            AlternativaRepository alternativaRepository,
            RespostaUsuarioRepository respostaUsuarioRepository,
            PerfilInvestidorRepository perfilInvestidorRepository,
            PerguntaRepository perguntaRepository
    ) {
        this.usuarioRepository = usuarioRepository;
        this.alternativaRepository = alternativaRepository;
        this.respostaUsuarioRepository = respostaUsuarioRepository;
        this.perfilInvestidorRepository = perfilInvestidorRepository;
        this.perguntaRepository = perguntaRepository;
    }

    @Transactional
    public PerfilInvestidorResponseDTO calcularPerfil(
            String email,
            QuestionarioPerfilDTO dto
    ) {

        Usuario usuario = buscarUsuarioPorEmail(email);

        Long usuarioId = usuario.getId();

        respostaUsuarioRepository
                .deleteByUsuarioId(usuarioId);

        List<Pergunta> perguntasAtivas =
                perguntaRepository.findByAtivaTrue();

        Set<Long> idsPerguntasAtivas = perguntasAtivas
                .stream()
                .map(Pergunta::getId)
                .collect(java.util.stream.Collectors.toSet());

        if (dto.getRespostas().size() != perguntasAtivas.size()) {
            throw new QuestionarioIncompletoException();
        }

        int pontuacaoTotal = 0;

        Set<Long> perguntasRespondidas = new HashSet<>();

        for (RespostaPerfilDTO respostaDTO : dto.getRespostas()) {

            Alternativa alternativa =
                    alternativaRepository
                            .findById(
                                    respostaDTO.getAlternativaId()
                            )
                            .orElseThrow(
                                    () ->
                                            new AlternativaNaoEncontradaException(
                                                    respostaDTO.getAlternativaId()
                                            )

                            );

            Long perguntaId =
                    alternativa.getPergunta().getId();

            if (!idsPerguntasAtivas.contains(perguntaId)) {
                throw new RespostaQuestionarioInvalidaException(
                        respostaDTO.getAlternativaId()
                );
            }

            if (!perguntasRespondidas.add(perguntaId)) {

                throw new PerguntaRespondidaMaisDeUmaVezException(
                        perguntaId
                );
            }

            pontuacaoTotal += alternativa.getPontos();

            RespostaUsuario resposta =
                    new RespostaUsuario();

            resposta.setUsuario(usuario);
            resposta.setPergunta(alternativa.getPergunta());
            resposta.setAlternativa(alternativa);
            resposta.setDataResposta(
                    LocalDateTime.now()
            );

            respostaUsuarioRepository.save(resposta);
        }

        if (perguntasRespondidas.size()
                != perguntasAtivas.size()) {

            throw new QuestionarioIncompletoException();
        }

        TipoPerfilInvestidor perfil =
                classificarPerfil(pontuacaoTotal);

        PerfilInvestidor perfilInvestidor =
                perfilInvestidorRepository
                        .findByUsuarioId(usuarioId)
                        .orElse(new PerfilInvestidor());

        perfilInvestidor.setUsuario(usuario);
        perfilInvestidor.setTipoPerfil(perfil);
        perfilInvestidor.setPontuacao(
                pontuacaoTotal
        );
        perfilInvestidor.setDataCalculo(
                LocalDateTime.now()
        );

        PerfilInvestidor salvo =
                perfilInvestidorRepository
                        .save(perfilInvestidor);

        return new PerfilInvestidorResponseDTO(
                salvo.getTipoPerfil(),
                salvo.getPontuacao(),
                salvo.getDataCalculo()
        );
    }

    public PerfilInvestidorResponseDTO buscarMeuPerfil(
            String email
    ) {

        Usuario usuario = buscarUsuarioPorEmail(email);

        PerfilInvestidor perfil =
                perfilInvestidorRepository
                        .findByUsuarioId(usuario.getId())
                        .orElseThrow(
                                () -> new RuntimeException(
                                        "Perfil do investidor ainda não calculado"
                                )
                        );

        return new PerfilInvestidorResponseDTO(
                perfil.getTipoPerfil(),
                perfil.getPontuacao(),
                perfil.getDataCalculo()
        );
    }

    private TipoPerfilInvestidor classificarPerfil(
            int pontuacao
    ) {

        if (pontuacao <= 20) {
            return TipoPerfilInvestidor.CONSERVADOR;
        }

        if (pontuacao <= 40) {
            return TipoPerfilInvestidor.MODERADO;
        }

        return TipoPerfilInvestidor.ARROJADO;
    }

    private Usuario buscarUsuarioPorEmail(String email) {

        return usuarioRepository.findByEmail(email)
                .orElseThrow(
                        () -> new RuntimeException(
                                "Usuário autenticado não encontrado"
                        )
                );
    }

    public List<PerguntaResponseDTO> listarQuestionario() {

        return perguntaRepository
                .findByAtivaTrue()
                .stream()
                .map(pergunta -> {

                    List<AlternativaResponseDTO> alternativas =
                            pergunta
                                    .getAlternativas()
                                    .stream()
                                    .map(alternativa ->
                                            new AlternativaResponseDTO(
                                                    alternativa.getId(),
                                                    alternativa.getTexto()
                                            )
                                    )
                                    .toList();

                    return new PerguntaResponseDTO(
                            pergunta.getId(),
                            pergunta.getTexto(),
                            alternativas
                    );
                })
                .toList();
    }

}
