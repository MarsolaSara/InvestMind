package com.investmind.service;

import com.investmind.dto.LoginInicioResponseDTO;
import com.investmind.dto.LoginRequestDTO;
import com.investmind.dto.LoginResponseDTO;
import com.investmind.dto.Verificar2FADTO;
import com.investmind.email.EmailService;
import com.investmind.entity.DesafioAutenticacao;
import com.investmind.entity.Usuario;
import com.investmind.enums.ResultadoLogin;
import com.investmind.exception.SolicitacaoMuitoFrequenteException;
import com.investmind.repository.DesafioAutenticacaoRepository;
import com.investmind.repository.UsuarioRepository;
import com.investmind.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class AuthService {

    private static final int MAXIMO_TENTATIVAS = 5;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final DesafioAutenticacaoRepository desafioRepository;
    private final EmailService emailService;
    private final HistoricoLoginService historicoLoginService;
    private final String senhaFicticiaHash;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            DesafioAutenticacaoRepository desafioRepository,
            EmailService emailService,
            HistoricoLoginService historicoLoginService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.desafioRepository = desafioRepository;
        this.emailService = emailService;
        this.historicoLoginService = historicoLoginService;
        this.senhaFicticiaHash = passwordEncoder.encode(
                "comparacao-de-tempo-para-email-inexistente"
        );
    }

    @Transactional(noRollbackFor = AuthenticationException.class)
    public LoginInicioResponseDTO login(
            LoginRequestDTO dto,
            String ip,
            String userAgent
    ) {
        String email = normalizarEmail(dto.getEmail());
        Usuario usuario = usuarioRepository
                .buscarPorEmailParaAtualizacao(email)
                .orElse(null);

        if (usuario == null) {
            passwordEncoder.matches(dto.getSenha(), senhaFicticiaHash);
            registrarHistorico(
                    null,
                    ResultadoLogin.SENHA_INCORRETA,
                    ip,
                    userAgent
            );
            throw new BadCredentialsException("Email ou senha inválidos");
        }

        if (estaBloqueado(usuario)) {
            registrarHistorico(
                    usuario,
                    ResultadoLogin.BLOQUEADO,
                    ip,
                    userAgent
            );
            throw new LockedException(
                    "Conta temporariamente bloqueada. Tente novamente mais tarde."
            );
        }

        if (!passwordEncoder.matches(dto.getSenha(), usuario.getSenha())) {
            boolean bloqueado = registrarFalhaLogin(usuario);
            registrarHistorico(
                    usuario,
                    bloqueado
                            ? ResultadoLogin.BLOQUEADO
                            : ResultadoLogin.SENHA_INCORRETA,
                    ip,
                    userAgent
            );
            throw new BadCredentialsException("Email ou senha inválidos");
        }

        validarUsuarioHabilitado(usuario, ip, userAgent);
        limparTentativasLogin(usuario);
        desafioRepository.invalidarPendentesDoUsuario(usuario.getId());

        String codigo = gerarCodigo();
        DesafioAutenticacao desafio = new DesafioAutenticacao();
        desafio.setUsuario(usuario);
        desafio.setCodigoHash(passwordEncoder.encode(codigo));
        desafio.setDataExpiracao(LocalDateTime.now().plusMinutes(10));
        DesafioAutenticacao salvo = desafioRepository.save(desafio);

        emailService.enviarCodigoLogin(usuario.getEmail(), codigo);

        return new LoginInicioResponseDTO(
                true,
                salvo.getId(),
                "Código de segurança enviado para seu e-mail"
        );
    }

    @Transactional(noRollbackFor = AuthenticationException.class)
    public LoginResponseDTO verificar2FA(
            Verificar2FADTO dto,
            String ip,
            String userAgent
    ) {
        DesafioAutenticacao desafio = desafioRepository
                .buscarParaAtualizacao(dto.getDesafioId())
                .orElseThrow(
                        () -> new BadCredentialsException(
                                "Desafio de autenticação inválido"
                        )
                );
        Usuario usuario = desafio.getUsuario();
        validarUsuarioHabilitado(usuario, ip, userAgent);

        if (Boolean.TRUE.equals(desafio.getUsado())) {
            registrarCodigoInvalido(usuario, ip, userAgent);
            throw new BadCredentialsException("Este código já foi utilizado");
        }

        if (desafio.getDataExpiracao().isBefore(LocalDateTime.now())) {
            desafio.setUsado(true);
            desafioRepository.save(desafio);
            registrarCodigoInvalido(usuario, ip, userAgent);
            throw new BadCredentialsException("Código expirado");
        }

        if (desafio.getTentativas() >= MAXIMO_TENTATIVAS) {
            registrarHistorico(
                    usuario,
                    ResultadoLogin.BLOQUEADO,
                    ip,
                    userAgent
            );
            throw new LockedException("Número máximo de tentativas excedido");
        }

        if (!passwordEncoder.matches(dto.getCodigo(), desafio.getCodigoHash())) {
            int tentativas = desafio.getTentativas() + 1;
            desafio.setTentativas(tentativas);
            if (tentativas >= MAXIMO_TENTATIVAS) {
                desafio.setUsado(true);
            }
            desafioRepository.save(desafio);
            if (tentativas >= MAXIMO_TENTATIVAS) {
                registrarHistorico(
                        usuario,
                        ResultadoLogin.BLOQUEADO,
                        ip,
                        userAgent
                );
                throw new LockedException(
                        "Número máximo de tentativas excedido"
                );
            }
            registrarCodigoInvalido(usuario, ip, userAgent);
            throw new BadCredentialsException("Código inválido");
        }

        desafio.setUsado(true);
        desafioRepository.save(desafio);
        String token = jwtService.gerarToken(usuario, ip, userAgent);
        registrarHistorico(
                usuario,
                ResultadoLogin.SUCESSO,
                ip,
                userAgent
        );
        return new LoginResponseDTO(token);
    }

    @Transactional(noRollbackFor = AuthenticationException.class)
    public void reenviar2FA(String desafioId) {
        DesafioAutenticacao desafio = desafioRepository
                .buscarParaAtualizacao(desafioId)
                .orElseThrow(
                        () -> new BadCredentialsException("Desafio inválido")
                );

        if (Boolean.TRUE.equals(desafio.getUsado())) {
            throw new BadCredentialsException("Desafio inválido");
        }
        if (desafio.getTentativas() >= MAXIMO_TENTATIVAS) {
            throw new LockedException("Número máximo de tentativas excedido");
        }
        validarUsuarioHabilitado(desafio.getUsuario(), null, null);

        LocalDateTime agora = LocalDateTime.now();
        if (desafio.getUltimoEnvio().plusSeconds(60).isAfter(agora)) {
            throw new SolicitacaoMuitoFrequenteException(
                    "Aguarde antes de solicitar outro código"
            );
        }

        String codigo = gerarCodigo();
        desafio.setCodigoHash(passwordEncoder.encode(codigo));
        desafio.setDataExpiracao(agora.plusMinutes(10));
        desafio.setUltimoEnvio(agora);
        desafioRepository.save(desafio);
        emailService.enviarCodigoLogin(
                desafio.getUsuario().getEmail(),
                codigo
        );
    }

    private boolean registrarFalhaLogin(Usuario usuario) {
        int tentativas = usuario.getTentativasLogin() == null
                ? 1
                : usuario.getTentativasLogin() + 1;
        usuario.setTentativasLogin(tentativas);

        if (tentativas >= MAXIMO_TENTATIVAS) {
            usuario.setBloqueadoAte(LocalDateTime.now().plusMinutes(15));
            usuario.setTentativasLogin(0);
            usuarioRepository.save(usuario);
            return true;
        }
        usuarioRepository.save(usuario);
        return false;
    }

    private boolean estaBloqueado(Usuario usuario) {
        return usuario.getBloqueadoAte() != null
                && usuario.getBloqueadoAte().isAfter(LocalDateTime.now());
    }

    private void limparTentativasLogin(Usuario usuario) {
        usuario.setTentativasLogin(0);
        usuario.setBloqueadoAte(null);
        usuarioRepository.save(usuario);
    }

    private void validarUsuarioHabilitado(
            Usuario usuario,
            String ip,
            String userAgent
    ) {
        if (!Boolean.TRUE.equals(usuario.getEmailVerificado())) {
            registrarHistorico(
                    usuario,
                    ResultadoLogin.BLOQUEADO,
                    ip,
                    userAgent
            );
            throw new InsufficientAuthenticationException(
                    "Confirme seu e-mail antes de realizar o login"
            );
        }
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            registrarHistorico(
                    usuario,
                    ResultadoLogin.BLOQUEADO,
                    ip,
                    userAgent
            );
            throw new DisabledException("Usuário desativado");
        }
    }

    private void registrarCodigoInvalido(
            Usuario usuario,
            String ip,
            String userAgent
    ) {
        registrarHistorico(
                usuario,
                ResultadoLogin.CODIGO_INCORRETO,
                ip,
                userAgent
        );
    }

    private void registrarHistorico(
            Usuario usuario,
            ResultadoLogin resultado,
            String ip,
            String userAgent
    ) {
        historicoLoginService.registrar(usuario, resultado, ip, userAgent);
    }

    private String gerarCodigo() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
