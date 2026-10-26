package com.investmind.security;

import com.investmind.entity.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey chave;
    private final long expiracao;

    public JwtService(
            @Value("${security.jwt.secret}") String secret,
            @Value("${security.jwt.expiration-ms:7200000}") long expiracao
    ) {
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);

        if (secretBytes.length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET deve possuir pelo menos 32 bytes"
            );
        }

        if (expiracao <= 0) {
            throw new IllegalStateException(
                    "O tempo de expiração do JWT deve ser positivo"
            );
        }

        this.chave = Keys.hmacShaKeyFor(secretBytes);
        this.expiracao = expiracao;
    }

    public String gerarToken(Usuario usuario) {

        return Jwts.builder()
                .subject(usuario.getEmail())
                .claim("id", usuario.getId())
                .claim("role", usuario.getRole().name())
                .claim("tokenVersion", usuario.getVersaoToken())
                .issuedAt(new Date())
                .expiration(
                        new Date(
                                        System.currentTimeMillis()
                                        + expiracao
                        )
                )
                .signWith(chave)
                .compact();
    }

    public String extrairEmail(String token) {
        return extrairClaims(token).getSubject();
    }

    public Integer extrairVersaoToken(String token) {
        Number versao = extrairClaims(token).get(
                "tokenVersion",
                Number.class
        );
        return versao == null ? null : versao.intValue();
    }

    public boolean tokenValido(String token) {

        try {

            Jwts.parser()
                    .verifyWith(chave)
                    .build()
                    .parseSignedClaims(token);

            return true;

        } catch (Exception exception) {

            return false;
        }
    }

    private Claims extrairClaims(String token) {
        return Jwts.parser()
                .verifyWith(chave)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
