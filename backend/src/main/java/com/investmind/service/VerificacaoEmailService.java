package com.investmind.service;

import com.investmind.email.EmailService;
import com.investmind.entity.CodigoVerificacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoCodigoVerificacao;
import com.investmind.exception.OperacaoIdentidadeInvalidaException;
import com.investmind.exception.SolicitacaoMuitoFrequenteException;
import com.investmind.repository.CodigoVerificacaoRepository;
import com.investmind.repository.UsuarioRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class VerificacaoEmailService {

    private static final int MAXIMO_TENTATIVAS = 5;

    private final CodigoVerificacaoRepository codigoRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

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

    @Transactional
    public void gerarEEnviarCodigo(Usuario usuario) {
        codigoRepository.invalidarPendentes(
                usuario.getId(),
                TipoCodigoVerificacao.CONFIRMACAO_EMAIL
        );

        String codigo = gerarCodigo();
        CodigoVerificacao verificacao = new CodigoVerificacao();
        verificacao.setUsuario(usuario);
        verificacao.setCodigoHash(passwordEncoder.encode(codigo));
        verificacao.setDataExpiracao(LocalDateTime.now().plusMinutes(10));
        verificacao.setUsado(false);
        verificacao.setTipoCodigo(TipoCodigoVerificacao.CONFIRMACAO_EMAIL);
        verificacao.setTentativas(0);
        codigoRepository.save(verificacao);

        emailService.enviarCodigoVerificacao(usuario.getEmail(), codigo);
    }

    @Transactional(
            noRollbackFor = {
                    BadCredentialsException.class,
                    LockedException.class
            }
    )
    public void confirmar(String email, String codigo) {
        Usuario usuario = usuarioRepository
                .buscarPorEmailParaAtualizacao(normalizarEmail(email))
                .orElseThrow(this::codigoInvalido);

        if (Boolean.TRUE.equals(usuario.getEmailVerificado())) {
            return;
        }

        CodigoVerificacao verificacao = codigoRepository
                .findTopByUsuarioIdAndTipoCodigoAndUsadoFalseOrderByDataCriacaoDesc(
                        usuario.getId(),
                        TipoCodigoVerificacao.CONFIRMACAO_EMAIL
                )
                .orElseThrow(this::codigoInvalido);

        if (verificacao.getDataExpiracao().isBefore(LocalDateTime.now())) {
            verificacao.setUsado(true);
            codigoRepository.save(verificacao);
            throw codigoInvalido();
        }

        if (verificacao.getTentativas() >= MAXIMO_TENTATIVAS) {
            verificacao.setUsado(true);
            codigoRepository.save(verificacao);
            throw new LockedException(
                    "Número máximo de tentativas excedido"
            );
        }

        if (!passwordEncoder.matches(codigo, verificacao.getCodigoHash())) {
            int tentativas = verificacao.getTentativas() + 1;
            verificacao.setTentativas(tentativas);
            if (tentativas >= MAXIMO_TENTATIVAS) {
                verificacao.setUsado(true);
            }
            codigoRepository.save(verificacao);

            if (tentativas >= MAXIMO_TENTATIVAS) {
                throw new LockedException(
                        "Número máximo de tentativas excedido"
                );
            }
            throw codigoInvalido();
        }

        verificacao.setUsado(true);
        usuario.setEmailVerificado(true);
        codigoRepository.save(verificacao);
        usuarioRepository.save(usuario);
    }

    @Transactional
    public void reenviarCodigo(String email) {
        Usuario usuario = usuarioRepository
                .buscarPorEmailParaAtualizacao(normalizarEmail(email))
                .orElseThrow(this::codigoInvalido);

        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new OperacaoIdentidadeInvalidaException(
                    "Não foi possível reenviar o código"
            );
        }
        if (Boolean.TRUE.equals(usuario.getEmailVerificado())) {
            throw new OperacaoIdentidadeInvalidaException(
                    "Este e-mail já foi verificado"
            );
        }

        CodigoVerificacao pendente = codigoRepository
                .findTopByUsuarioIdAndTipoCodigoAndUsadoFalseOrderByDataCriacaoDesc(
                        usuario.getId(),
                        TipoCodigoVerificacao.CONFIRMACAO_EMAIL
                )
                .orElse(null);

        if (pendente != null
                && pendente.getDataCriacao()
                .plusSeconds(60)
                .isAfter(LocalDateTime.now())) {
            throw new SolicitacaoMuitoFrequenteException(
                    "Aguarde antes de solicitar outro código"
            );
        }

        gerarEEnviarCodigo(usuario);
    }

    private BadCredentialsException codigoInvalido() {
        return new BadCredentialsException(
                "Código de verificação inválido ou expirado"
        );
    }

    private String gerarCodigo() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
