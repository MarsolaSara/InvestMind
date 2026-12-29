package com.investmind;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OracleTestSchemaGuardTest {

    private static final String URL_LOCAL = "jdbc:oracle:thin:@localhost:1522/FREEPDB1";

    @Test
    void aceitaSomenteSchemasTemporariosComSenhaNaInstanciaLocal() {
        assertDoesNotThrow(() -> OracleTestSchemaGuard.validarDestino(
                "INV_MIG_ABCDEF012345", URL_LOCAL, "senha-temporaria", "INV_MIG_"));
        assertDoesNotThrow(() -> OracleTestSchemaGuard.validarDestino(
                "INV_RACE_ABCDEF012345", URL_LOCAL, "senha-temporaria", "INV_RACE_"));
    }

    @Test
    void recusaSchemaPersistenteOuDoOutroGrupoMesmoComOptIn() {
        assertThrows(IllegalStateException.class, () -> OracleTestSchemaGuard.validarDestino(
                "INVESTMIND_V2", URL_LOCAL, "senha", "INV_MIG_"));
        assertThrows(IllegalStateException.class, () -> OracleTestSchemaGuard.validarDestino(
                "INV_RACE_ABCDEF012345", URL_LOCAL, "senha", "INV_MIG_"));
    }

    @Test
    void recusaNomeForaDoFormatoEInstanciaNaoLocal() {
        assertThrows(IllegalStateException.class, () -> OracleTestSchemaGuard.validarDestino(
                "INV_MIG_ABCDEF", URL_LOCAL, "senha", "INV_MIG_"));
        assertThrows(IllegalStateException.class, () -> OracleTestSchemaGuard.validarDestino(
                "INV_MIG_ABCDEF012345", "jdbc:oracle:thin:@localhost:1521/FREEPDB1",
                "senha", "INV_MIG_"));
        assertThrows(IllegalStateException.class, () -> OracleTestSchemaGuard.validarDestino(
                "INV_MIG_ABCDEF012345", "jdbc:oracle:thin:@oracle:1521/FREEPDB1",
                "senha", "INV_MIG_"));
    }

    @Test
    void recusaCredencialAusente() {
        assertThrows(IllegalStateException.class, () -> OracleTestSchemaGuard.validarDestino(
                "INV_MIG_ABCDEF012345", URL_LOCAL, " ", "INV_MIG_"));
        assertThrows(IllegalStateException.class, () -> OracleTestSchemaGuard.validarDestino(
                "INV_MIG_ABCDEF012345", URL_LOCAL, null, "INV_MIG_"));
    }

    @Test
    void fixaDatasourceFlywayEHibernateNoMesmoSchemaValidado() {
        Map<String, Supplier<Object>> propriedades = new HashMap<>();
        String usuario = "INV_MIG_ABCDEF012345";
        String senha = "senha-temporaria";
        OracleTestSchemaGuard.configurar(propriedades::put, usuario, URL_LOCAL, senha, "INV_MIG_");

        assertEquals(URL_LOCAL, propriedades.get("spring.datasource.url").get());
        assertEquals(usuario, propriedades.get("spring.datasource.username").get());
        assertEquals(senha, propriedades.get("spring.datasource.password").get());
        assertEquals(URL_LOCAL, propriedades.get("spring.flyway.url").get());
        assertEquals(usuario, propriedades.get("spring.flyway.user").get());
        assertEquals(senha, propriedades.get("spring.flyway.password").get());
        assertEquals(usuario, propriedades.get("spring.flyway.schemas").get());
        assertEquals(usuario, propriedades.get("spring.flyway.default-schema").get());
        assertEquals(usuario, propriedades.get("spring.jpa.properties.hibernate.default_schema").get());
        assertEquals(true, propriedades.get("spring.flyway.clean-disabled").get());
    }

    @Test
    void naoRegistraPropriedadesParaDestinoInseguro() {
        Map<String, Supplier<Object>> propriedades = new HashMap<>();
        assertThrows(IllegalStateException.class, () -> OracleTestSchemaGuard.configurar(
                propriedades::put, "INVESTMIND_V2", URL_LOCAL, "senha", "INV_MIG_"));
        assertTrue(propriedades.isEmpty());
    }
}
