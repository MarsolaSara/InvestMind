package com.investmind;

import org.springframework.test.context.DynamicPropertyRegistry;

final class OracleTestSchemaGuard {

    private static final String URL_LOCAL = "jdbc:oracle:thin:@localhost:1522/FREEPDB1";

    private OracleTestSchemaGuard() {
    }

    static void configurar(DynamicPropertyRegistry registry, String prefixo) {
        String usuario = System.getenv("DB_USERNAME");
        String url = System.getenv("DB_URL");
        String senha = System.getenv("DB_PASSWORD");
        configurar(registry, usuario, url, senha, prefixo);
    }

    static void configurar(DynamicPropertyRegistry registry, String usuario, String url,
                           String senha, String prefixo) {
        validarDestino(usuario, url, senha, prefixo);

        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> usuario);
        registry.add("spring.datasource.password", () -> senha);
        registry.add("spring.flyway.url", () -> url);
        registry.add("spring.flyway.user", () -> usuario);
        registry.add("spring.flyway.password", () -> senha);
        registry.add("spring.flyway.schemas", () -> usuario);
        registry.add("spring.flyway.default-schema", () -> usuario);
        registry.add("spring.flyway.clean-disabled", () -> true);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> usuario);
    }

    static void validarDestino(String usuario, String url, String senha, String prefixo) {
        if (usuario == null || !usuario.matches(prefixo + "[A-F0-9]{12}")
                || !URL_LOCAL.equals(url) || senha == null || senha.isBlank()) {
            throw new IllegalStateException(
                    "Teste Oracle exige schema local descartável " + prefixo + "* e credenciais próprias"
            );
        }
    }
}
