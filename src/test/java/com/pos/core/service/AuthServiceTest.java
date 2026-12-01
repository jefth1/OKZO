package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.BaseDatosPrueba;
import com.pos.core.model.Usuario;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuthServiceTest {

    @TempDir
    Path carpeta;

    private RelojManual reloj;
    private AuthService auth;
    private int idAna;
    private int idJefe;

    @BeforeEach
    void preparar() {
        BaseDatosPrueba datos = new BaseDatosPrueba(carpeta);
        UsuarioService usuarios = new UsuarioService(datos.usuarios);
        idAna = usuarios.crearCajero("Ana López", "4821");
        idJefe = usuarios.crearJefe("Don Beto", "tortillas2026", "tortillas2026");
        reloj = new RelojManual();
        auth = new AuthService(datos.usuarios, reloj);
    }

    @Test
    void cajeroEntraConSuPin() {
        Usuario u = auth.autenticar(idAna, "4821");
        assertEquals("Ana López", u.nombre());
    }

    @Test
    void jefeEntraConSuContrasena() {
        assertTrue(auth.autenticar(idJefe, "tortillas2026").esJefe());
    }

    @Test
    void pinIncorrectoSeRechaza() {
        ValidacionException e = assertThrows(ValidacionException.class, () -> auth.autenticar(idAna, "0000"));
        assertEquals("PIN incorrecto.", e.getMessage());
    }

    @Test
    void seBloqueaTrasCincoFallosYSeDesbloqueaDespues() {
        for (int i = 0; i < AuthService.MAX_INTENTOS - 1; i++) {
            assertThrows(ValidacionException.class, () -> auth.autenticar(idAna, "1111"));
        }
        ValidacionException quinto = assertThrows(ValidacionException.class, () -> auth.autenticar(idAna, "1111"));
        assertTrue(quinto.getMessage().startsWith("Demasiados intentos"));

        // Bloqueado: ni el PIN correcto entra
        assertThrows(ValidacionException.class, () -> auth.autenticar(idAna, "4821"));

        reloj.avanzar(AuthService.BLOQUEO.plusSeconds(1));
        assertEquals(idAna, auth.autenticar(idAna, "4821").id());
    }

    @Test
    void usuarioInexistenteNoEntra() {
        assertThrows(ValidacionException.class, () -> auth.autenticar(999, "4821"));
    }

    /** Reloj que solo avanza cuando la prueba lo pide. */
    private static final class RelojManual extends Clock {
        private Instant ahora = Instant.parse("2026-11-30T18:00:00Z");

        void avanzar(Duration d) {
            ahora = ahora.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }
}
