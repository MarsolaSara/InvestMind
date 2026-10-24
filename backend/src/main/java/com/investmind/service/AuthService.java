package com.investmind.service;

import com.investmind.dto.LoginRequestDTO;
import com.investmind.dto.LoginResponseDTO;
import com.investmind.dto.Verificar2FADTO;
import com.investmind.entity.Usuario;
import com.investmind.repository.UsuarioRepository;
import com.investmind.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.investmind.dto.LoginInicioResponseDTO;
import com.investmind.entity.DesafioAutenticacao;
import com.investmind.email.EmailService;
import com.investmind.repository.DesafioAutenticacaoRepository;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final DesafioAutenticacaoRepository desafioRepository;
    private final EmailService emailService;

    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            DesafioAutenticacaoRepository desafioRepository,
            EmailService emailService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.desafioRepository = desafioRepository;
        this.emailService = emailService;
    }

    public LoginInicioResponseDTO login(
            LoginRequestDTO dto
    ) {

        Usuario usuario =
                usuarioRepository
                        .findByEmail(dto.getEmail())
                        .orElseThrow(
                                () -> new BadCredentialsException(
                                        "Email ou senha inválidos"
                                )
                        );

        verificarBloqueio(usuario);

        boolean senhaCorreta =
                passwordEncoder.matches(
                        dto.getSenha(),
                        usuario.getSenha()
                );

        if (!senhaCorreta) {

            registrarFalhaLogin(usuario);

            throw new BadCredentialsException(
                    "Email ou senha inválidos"
            );
        }

        if (!Boolean.TRUE.equals(
                usuario.getEmailVerificado()
        )) {
            throw new RuntimeException(
                    "Confirme seu e-mail antes de realizar o login"
            );
        }

        if (!Boolean.TRUE.equals(
                usuario.getAtivo()
        )) {
            throw new RuntimeException(
                    "Usuário desativado"
            );
        }

        limparTentativasLogin(usuario);

        String codigo =
                String.format(
                        "%06d",
                        secureRandom.nextInt(1_000_000)
                );

        DesafioAutenticacao desafio =
                new DesafioAutenticacao();

        desafio.setUsuario(usuario);

        desafio.setCodigoHash(
                passwordEncoder.encode(codigo)
        );

        desafio.setDataExpiracao(
                LocalDateTime.now()
                        .plusMinutes(10)
        );

        DesafioAutenticacao salvo =
                desafioRepository.save(desafio);

        emailService.enviarCodigoLogin(
                usuario.getEmail(),
                codigo
        );

        return new LoginInicioResponseDTO(
                true,
                salvo.getId(),
                "Código de segurança enviado para seu e-mail"
        );
    }

    private void registrarFalhaLogin(
            Usuario usuario
    ) {

        int tentativas =
                usuario.getTentativasLogin() == null
                        ? 1
                        : usuario.getTentativasLogin() + 1;

        usuario.setTentativasLogin(tentativas);

        if (tentativas >= 5) {

            usuario.setBloqueadoAte(
                    LocalDateTime.now()
                            .plusMinutes(15)
            );

            usuario.setTentativasLogin(0);
        }

        usuarioRepository.save(usuario);
    }

    private void verificarBloqueio(
            Usuario usuario
    ) {

        if (
                usuario.getBloqueadoAte() != null
                        &&
                        usuario.getBloqueadoAte()
                                .isAfter(LocalDateTime.now())
        ) {

            throw new RuntimeException(
                    "Conta temporariamente bloqueada. Tente novamente mais tarde."
            );
        }
    }

    private void limparTentativasLogin(
            Usuario usuario
    ) {

        usuario.setTentativasLogin(0);
        usuario.setBloqueadoAte(null);

        usuarioRepository.save(usuario);
    }

    public LoginResponseDTO verificar2FA(
            Verificar2FADTO dto
    ) {

        DesafioAutenticacao desafio =
                desafioRepository
                        .findById(dto.getDesafioId())
                        .orElseThrow(
                                () -> new RuntimeException(
                                        "Desafio de autenticação inválido"
                                )
                        );

        if (Boolean.TRUE.equals(
                desafio.getUsado()
        )) {
            throw new RuntimeException(
                    "Este código já foi utilizado"
            );
        }

        if (
                desafio.getDataExpiracao()
                        .isBefore(LocalDateTime.now())
        ) {
            throw new RuntimeException(
                    "Código expirado"
            );
        }

        if (desafio.getTentativas() >= 5) {

            throw new RuntimeException(
                    "Número máximo de tentativas excedido"
            );
        }

        boolean correto =
                passwordEncoder.matches(
                        dto.getCodigo(),
                        desafio.getCodigoHash()
                );

        if (!correto) {

            desafio.setTentativas(
                    desafio.getTentativas() + 1
            );

            desafioRepository.save(desafio);

            throw new RuntimeException(
                    "Código inválido"
            );
        }

        desafio.setUsado(true);

        desafioRepository.save(desafio);

        String token =
                jwtService.gerarToken(
                        desafio.getUsuario()
                );

        return new LoginResponseDTO(
                token
        );
    }

    public void reenviar2FA(
            String desafioId
    ) {

        DesafioAutenticacao desafio =
                desafioRepository
                        .findById(desafioId)
                        .orElseThrow(
                                () -> new RuntimeException(
                                        "Desafio inválido"
                                )
                        );

        LocalDateTime permitidoDepois =
                desafio.getUltimoEnvio()
                        .plusSeconds(60);

        if (
                permitidoDepois
                        .isAfter(LocalDateTime.now())
        ) {

            throw new RuntimeException(
                    "Aguarde antes de solicitar outro código"
            );
        }

        String codigo =
                String.format(
                        "%06d",
                        secureRandom.nextInt(1_000_000)
                );

        desafio.setCodigoHash(
                passwordEncoder.encode(codigo)
        );

        desafio.setDataExpiracao(
                LocalDateTime.now()
                        .plusMinutes(10)
        );

        desafio.setUltimoEnvio(
                LocalDateTime.now()
        );

        desafio.setTentativas(0);

        desafioRepository.save(desafio);

        emailService.enviarCodigoLogin(
                desafio.getUsuario().getEmail(),
                codigo
        );
    }

}