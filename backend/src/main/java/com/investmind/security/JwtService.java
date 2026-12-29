package com.investmind.security;

import com.investmind.entity.Usuario;
import com.investmind.entity.SessaoAcesso;
import com.investmind.repository.SessaoAcessoRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
public class JwtService {

    private static final String INSECURE_EXAMPLE_SECRET =
            "troque-por-um-segredo-aleatorio-com-no-minimo-32-bytes";

    private final SecretKey chave;
    private final long expiracao;
    private final String issuer;
    private final String audience;
    private final JwtParser parser;
    private final SessaoAcessoRepository sessaoRepository;

    public JwtService(
            SessaoAcessoRepository sessaoRepository,
            @Value("${security.jwt.secret}") String secret,
            @Value("${security.jwt.expiration-ms:7200000}") long expiracao,
            @Value("${security.jwt.issuer:investmind-backend}") String issuer,
            @Value("${security.jwt.audience:investmind-web}") String audience,
            @Value("${security.jwt.clock-skew-seconds:30}") long clockSkewSeconds
    ) {
        this.sessaoRepository = sessaoRepository;
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);

        if (secretBytes.length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET deve possuir pelo menos 32 bytes"
            );
        }
        if (INSECURE_EXAMPLE_SECRET.equals(secret)) {
            throw new IllegalStateException(
                    "JWT_SECRET não pode usar o valor de exemplo"
            );
        }

        if (expiracao < 300_000 || expiracao > 86_400_000) {
            throw new IllegalStateException(
                    "JWT_EXPIRATION_MS deve ficar entre 5 minutos e 24 horas"
            );
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalStateException("JWT_ISSUER é obrigatório");
        }
        if (audience == null || audience.isBlank()) {
            throw new IllegalStateException("JWT_AUDIENCE é obrigatório");
        }
        if (clockSkewSeconds < 0 || clockSkewSeconds > 300) {
            throw new IllegalStateException(
                    "JWT_CLOCK_SKEW_SECONDS deve ficar entre 0 e 300"
            );
        }

        this.chave = Keys.hmacShaKeyFor(secretBytes);
        this.expiracao = expiracao;
        this.issuer = issuer.trim();
        this.audience = audience.trim();
        this.parser = Jwts.parser()
                .verifyWith(chave)
                .requireIssuer(this.issuer)
                .requireAudience(this.audience)
                .clockSkewSeconds(clockSkewSeconds)
                .build();
    }

    @Transactional
    public String gerarToken(Usuario usuario) {
        return gerarToken(usuario, null, null);
    }

    @Transactional
    public String gerarToken(Usuario usuario, String ip, String userAgent) {
        Instant agora = Instant.now();
        Instant expiraEm = agora.plusMillis(expiracao);
        String id = UUID.randomUUID().toString();

        String token = Jwts.builder()
                .issuer(issuer)
                .subject(usuario.getEmail())
                .audience()
                .add(audience)
                .and()
                .id(id)
                .claim("id", usuario.getId())
                .claim("role", usuario.getRole().name())
                .claim("tokenVersion", usuario.getVersaoToken())
                .issuedAt(Date.from(agora))
                .expiration(Date.from(expiraEm))
                .signWith(chave, Jwts.SIG.HS256)
                .compact();

        SessaoAcesso sessao = new SessaoAcesso();
        sessao.setId(id);
        sessao.setUsuario(usuario);
        sessao.setDataCriacao(LocalDateTime.ofInstant(agora, ZoneId.systemDefault()));
        sessao.setDataExpiracao(LocalDateTime.ofInstant(expiraEm, ZoneId.systemDefault()));
        sessao.setIp(limitar(ip, 100));
        sessao.setUserAgent(limitar(userAgent, 500));
        sessaoRepository.saveAndFlush(sessao);
        return token;
    }

    public Optional<JwtIdentity> validarEExtrair(String token) {
        try {
            Claims claims = parser.parseSignedClaims(token).getPayload();
            String email = claims.getSubject();
            Number versao = claims.get("tokenVersion", Number.class);
            Number usuarioId = claims.get("id", Number.class);
            String sessaoId = claims.getId();
            if (email == null || email.isBlank() || versao == null
                    || usuarioId == null || sessaoId == null || sessaoId.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(
                    new JwtIdentity(email, versao.intValue(), usuarioId.longValue(), sessaoId)
            );
        } catch (JwtException | IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private String limitar(String valor, int tamanho) {
        if (valor == null || valor.isBlank()) return null;
        return valor.length() <= tamanho ? valor : valor.substring(0, tamanho);
    }

    public record JwtIdentity(String email, Integer tokenVersion, Long usuarioId,
                              String sessaoId) {
    }
}
