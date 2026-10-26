package com.investmind.service;

import com.investmind.dto.RedefinirSenhaDTO;
import com.investmind.email.EmailService;
import com.investmind.entity.CodigoVerificacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.TipoCodigoVerificacao;
import com.investmind.repository.CodigoVerificacaoRepository;
import com.investmind.repository.DesafioAutenticacaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.security.PoliticaSenha;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class RecuperacaoSenhaService {

    private static final int MAXIMO_TENTATIVAS = 5;

    private final UsuarioRepository usuarioRepository;
    private final CodigoVerificacaoRepository codigoRepository;
    private final DesafioAutenticacaoRepository desafioRepository;
    private final PasswordEncoder passwordEncoder;
    private final PoliticaSenha politicaSenha;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    public RecuperacaoSenhaService(
            UsuarioRepository usuarioRepository,
            CodigoVerificacaoRepository codigoRepository,
            DesafioAutenticacaoRepository desafioRepository,
            PasswordEncoder passwordEncoder,
            PoliticaSenha politicaSenha,
            EmailService emailService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.codigoRepository = codigoRepository;
        this.desafioRepository = desafioRepository;
        this.passwordEncoder = passwordEncoder;
        this.politicaSenha = politicaSenha;
        this.emailService = emailService;
    }

    @Transactional
    public void solicitar(String email) {
        Usuario usuario = usuarioRepository
                .buscarPorEmailParaAtualizacao(normalizarEmail(email))
                .orElse(null);

        if (usuario == null
                || !Boolean.TRUE.equals(usuario.getAtivo())
                || !Boolean.TRUE.equals(usuario.getEmailVerificado())) {
            return;
        }

        CodigoVerificacao pendente = codigoRepository
                .findTopByUsuarioIdAndTipoCodigoAndUsadoFalseOrderByDataCriacaoDesc(
                        usuario.getId(),
                        TipoCodigoVerificacao.RECUPERACAO_SENHA
                )
                .orElse(null);

        LocalDateTime agora = LocalDateTime.now();
        if (pendente != null
                && pendente.getDataCriacao().plusSeconds(60).isAfter(agora)) {
            return;
        }

        codigoRepository.invalidarPendentes(
                usuario.getId(),
                TipoCodigoVerificacao.RECUPERACAO_SENHA
        );

        String codigo = gerarCodigo();
        CodigoVerificacao verificacao = new CodigoVerificacao();
        verificacao.setUsuario(usuario);
        verificacao.setCodigoHash(passwordEncoder.encode(codigo));
        verificacao.setDataExpiracao(agora.plusMinutes(10));
        verificacao.setUsado(false);
        verificacao.setTipoCodigo(TipoCodigoVerificacao.RECUPERACAO_SENHA);
        verificacao.setTentativas(0);
        codigoRepository.save(verificacao);

        emailService.enviarCodigoRecuperacaoSenha(
                usuario.getEmail(),
                codigo
        );
    }

    @Transactional(
            noRollbackFor = {
                    BadCredentialsException.class,
                    LockedException.class
            }
    )
    public void redefinir(RedefinirSenhaDTO dto) {
        politicaSenha.validar(dto.getNovaSenha(), dto.getConfirmacaoSenha());

        Usuario usuario = usuarioRepository
                .buscarPorEmailParaAtualizacao(normalizarEmail(dto.getEmail()))
                .filter(u -> Boolean.TRUE.equals(u.getAtivo()))
                .orElseThrow(this::credencialInvalida);

        CodigoVerificacao verificacao = codigoRepository
                .findTopByUsuarioIdAndTipoCodigoAndUsadoFalseOrderByDataCriacaoDesc(
                        usuario.getId(),
                        TipoCodigoVerificacao.RECUPERACAO_SENHA
                )
                .orElseThrow(this::credencialInvalida);

        LocalDateTime agora = LocalDateTime.now();
        if (verificacao.getDataExpiracao().isBefore(agora)) {
            verificacao.setUsado(true);
            codigoRepository.save(verificacao);
            throw credencialInvalida();
        }

        if (verificacao.getTentativas() >= MAXIMO_TENTATIVAS) {
            verificacao.setUsado(true);
            codigoRepository.save(verificacao);
            throw new LockedException(
                    "Número máximo de tentativas excedido"
            );
        }

        if (!passwordEncoder.matches(
                dto.getCodigo(),
                verificacao.getCodigoHash()
        )) {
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
            throw credencialInvalida();
        }

        if (passwordEncoder.matches(dto.getNovaSenha(), usuario.getSenha())) {
            throw new com.investmind.exception.OperacaoIdentidadeInvalidaException(
                    "A nova senha deve ser diferente da senha atual"
            );
        }

        verificacao.setUsado(true);
        usuario.setSenha(passwordEncoder.encode(dto.getNovaSenha()));
        usuario.setTentativasLogin(0);
        usuario.setBloqueadoAte(null);
        usuario.atualizarCredenciais();
        codigoRepository.save(verificacao);
        codigoRepository.invalidarPendentes(
                usuario.getId(),
                TipoCodigoVerificacao.RECUPERACAO_SENHA
        );
        desafioRepository.invalidarPendentesDoUsuario(usuario.getId());
        usuarioRepository.save(usuario);
    }

    private BadCredentialsException credencialInvalida() {
        return new BadCredentialsException(
                "Código de recuperação inválido ou expirado"
        );
    }

    private String gerarCodigo() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
