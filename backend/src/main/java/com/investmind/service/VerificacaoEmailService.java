package com.investmind.service;

import com.investmind.email.EmailService;
import com.investmind.entity.CodigoVerificacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoCodigoVerificacao;
import com.investmind.repository.CodigoVerificacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class VerificacaoEmailService {

    private final CodigoVerificacaoRepository codigoRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    private final SecureRandom secureRandom =
            new SecureRandom();

    public VerificacaoEmailService(
            CodigoVerificacaoRepository codigoRepository,
            UsuarioRepository usuarioRepository,
            EmailService emailService,
            PasswordEncoder passwordEncoder
    ) {
        this.codigoRepository = codigoRepository;
        this.usuarioRepository = usuarioRepository;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    public void gerarEEnviarCodigo(
            Usuario usuario
    ) {

        String codigo =
                String.format(
                        "%06d",
                        secureRandom.nextInt(1_000_000)
                );

        CodigoVerificacao verificacao =
                new CodigoVerificacao();

        verificacao.setUsuario(usuario);

        verificacao.setCodigoHash(
                passwordEncoder.encode(codigo)
        );

        verificacao.setDataExpiracao(
                LocalDateTime.now()
                        .plusMinutes(10)
        );

        verificacao.setUsado(false);
        verificacao.setTipoCodigo(TipoCodigoVerificacao.CONFIRMACAO_EMAIL);
        verificacao.setTentativas(0);

        codigoRepository.save(verificacao);

        emailService.enviarCodigoVerificacao(
                usuario.getEmail(),
                codigo
        );
    }

    @Transactional
    public void confirmar(
            String email,
            String codigo
    ) {

        Usuario usuario =
                usuarioRepository
                        .findByEmail(email)
                        .orElseThrow(
                                () -> new RuntimeException(
                                        "Usuário não encontrado"
                                )
                        );

        CodigoVerificacao verificacao =
                codigoRepository
                        .findTopByUsuarioIdAndTipoCodigoAndUsadoFalseOrderByDataCriacaoDesc(
                                usuario.getId(),
                                TipoCodigoVerificacao.CONFIRMACAO_EMAIL
                        )
                        .orElseThrow(
                                () -> new RuntimeException(
                                        "Código de verificação não encontrado"
                                )
                        );

        if (
                verificacao
                        .getDataExpiracao()
                        .isBefore(LocalDateTime.now())
        ) {

            throw new RuntimeException(
                    "Código expirado"
            );
        }

        boolean codigoCorreto =
                passwordEncoder.matches(
                        codigo,
                        verificacao.getCodigoHash()
                );

        if (!codigoCorreto) {
            throw new RuntimeException(
                    "Código inválido"
            );
        }

        verificacao.setUsado(true);

        usuario.setEmailVerificado(true);

        codigoRepository.save(verificacao);
        usuarioRepository.save(usuario);
    }

    public void reenviarCodigo(String email) {

        Usuario usuario =
                usuarioRepository
                        .findByEmail(email)
                        .orElseThrow(
                                () -> new RuntimeException(
                                        "Usuário não encontrado"
                                )
                        );

        if (Boolean.TRUE.equals(usuario.getEmailVerificado())) {
            throw new RuntimeException(
                    "Este e-mail já foi verificado"
            );
        }

        gerarEEnviarCodigo(usuario);
    }

}