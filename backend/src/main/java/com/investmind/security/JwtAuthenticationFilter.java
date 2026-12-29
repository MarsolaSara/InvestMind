package com.investmind.security;

import com.investmind.entity.Usuario;
import com.investmind.repository.UsuarioRepository;
import com.investmind.repository.SessaoAcessoRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

@Component
public class JwtAuthenticationFilter
        extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final SessaoAcessoRepository sessaoRepository;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UsuarioRepository usuarioRepository,
            SessaoAcessoRepository sessaoRepository
    ) {
        this.jwtService = jwtService;
        this.usuarioRepository = usuarioRepository;
        this.sessaoRepository = sessaoRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authorization =
                request.getHeader("Authorization");

        if (authorization == null
                || !authorization.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);
            return;
        }

        String token =
                authorization.substring(7);

        Optional<JwtService.JwtIdentity> identity =
                jwtService.validarEExtrair(token);
        if (identity.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        String email = identity.get().email();
        Integer versaoToken = identity.get().tokenVersion();

        Usuario usuario =
                usuarioRepository.findByEmailIgnoreCase(email)
                        .orElse(null);

        if (usuario != null
                && Boolean.TRUE.equals(usuario.getAtivo())
                && Boolean.TRUE.equals(usuario.getEmailVerificado())
                && versaoToken != null
                && versaoToken.equals(usuario.getVersaoToken())
                && usuario.getId().equals(identity.get().usuarioId())
                && sessaoRepository
                    .existsByIdAndUsuarioIdAndDataRevogacaoIsNullAndDataExpiracaoAfter(
                            identity.get().sessaoId(), usuario.getId(), LocalDateTime.now()
                    )) {

            SimpleGrantedAuthority autoridade =
                    new SimpleGrantedAuthority(
                            "ROLE_" + usuario.getRole().name()
                    );

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            usuario.getEmail(),
                            null,
                            List.of(autoridade)
                    );

            SecurityContextHolder
                    .getContext()
                    .setAuthentication(authentication);
        }

        filterChain.doFilter(request, response);
    }
}
