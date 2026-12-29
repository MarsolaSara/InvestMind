package com.investmind.security;

import com.investmind.entity.Usuario;
import com.investmind.repository.SessaoAcessoRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.argThat;

class JwtServiceTest {

    private static final String SECRET =
            "segredo-de-teste-com-mais-de-trinta-e-dois-bytes";

    @Test
    void deveValidarAssinaturaEmissorEAudiencia() {
        SessaoAcessoRepository repository = mock(SessaoAcessoRepository.class);
        JwtService service = service(repository, "investmind-backend", "investmind-web");
        Usuario usuario = new Usuario();
        usuario.setId(42L);
        usuario.setEmail("sara@example.com");

        String token = service.gerarToken(usuario);
        JwtService.JwtIdentity identity = service.validarEExtrair(token)
                .orElseThrow();

        assertEquals("sara@example.com", identity.email());
        assertEquals(0, identity.tokenVersion());
        assertEquals(42L, identity.usuarioId());
        verify(repository).saveAndFlush(argThat(sessao ->
                sessao.getId().equals(identity.sessaoId())
                        && sessao.getUsuario() == usuario
        ));
        assertTrue(
                service(mock(SessaoAcessoRepository.class), "outro-emissor", "investmind-web")
                        .validarEExtrair(token)
                        .isEmpty()
        );
        assertTrue(
                service(mock(SessaoAcessoRepository.class), "investmind-backend", "outra-audiencia")
                        .validarEExtrair(token)
                        .isEmpty()
        );
    }

    @Test
    void deveRecusarExpiracaoForaDoIntervaloSeguro() {
        assertThrows(
                IllegalStateException.class,
                () -> new JwtService(
                        mock(SessaoAcessoRepository.class),
                        SECRET,
                        86_400_001,
                        "investmind-backend",
                        "investmind-web",
                        30
                )
        );
    }

    @Test
    void deveRecusarSegredoMantidoComValorDeExemplo() {
        assertThrows(
                IllegalStateException.class,
                () -> new JwtService(
                        mock(SessaoAcessoRepository.class),
                        "troque-por-um-segredo-aleatorio-com-no-minimo-32-bytes",
                        7_200_000,
                        "investmind-backend",
                        "investmind-web",
                        30
                )
        );
    }

    private JwtService service(SessaoAcessoRepository repository,
                               String issuer, String audience) {
        return new JwtService(
                repository,
                SECRET,
                7_200_000,
                issuer,
                audience,
                30
        );
    }
}
