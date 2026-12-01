package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.BaseDatosPrueba;
import com.pos.core.model.Evento;
import com.pos.core.model.Usuario;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuthServiceTest {

    @TempDir
    Path carpeta;

    private BaseDatosPrueba datos;
    private RelojManual reloj;
    private AuthService auth;
    private Usuario ana;
    private Usuario luis;
    private Usuario jefe;

    @BeforeEach
    void preparar() {
        datos = new BaseDatosPrueba(carpeta);
        ana = datos.cajero("Ana López", "4821");
        luis = datos.cajero("Luis", "1357");
        jefe = datos.jefe("Don Beto", "tortillas2026");
        reloj = new RelojManual();
        auth = nuevoAuth();
    }

    private AuthService nuevoAuth() {
        return new AuthService(datos.bd, datos.usuarios, datos.bitacora, reloj);
    }

    private void fallar(Usuario u, int veces) {
        for (int i = 0; i < veces; i++) {
            assertThrows(ValidacionException.class, () -> auth.autenticar(u.id(), "1111"));
        }
    }

    @Test
    void cajeroEntraConSuPin() {
        assertEquals("Ana López", auth.autenticar(ana.id(), "4821").nombre());
    }

    @Test
    void jefeEntraConSuContrasenaYRecibeSuPropioMensajeDeError() {
        assertTrue(auth.autenticar(jefe.id(), "tortillas2026").esJefe());
        ValidacionException e = assertThrows(ValidacionException.class, () -> auth.autenticar(jefe.id(), "otra-cosa"));
        assertEquals("Contraseña incorrecta.", e.getMessage());
    }

    @Test
    void pinIncorrectoSeRechaza() {
        ValidacionException e = assertThrows(ValidacionException.class, () -> auth.autenticar(ana.id(), "0000"));
        assertEquals("PIN incorrecto.", e.getMessage());
    }

    @Test
    void pinIncompletoNoGastaIntentos() {
        for (int i = 0; i < 10; i++) {
            ValidacionException e = assertThrows(ValidacionException.class, () -> auth.autenticar(ana.id(), "12"));
            assertEquals("Escribe los 4 dígitos del PIN.", e.getMessage());
        }
        assertEquals(0, datos.usuarios.obtenerEstadoAcceso(ana.id()).intentos());
        assertEquals(ana.id(), auth.autenticar(ana.id(), "4821").id());
    }

    @Test
    void seBloqueaTrasCincoFallosQuedaEnBitacoraYSeDesbloqueaDespues() {
        fallar(ana, AuthService.MAX_INTENTOS - 1);
        ValidacionException quinto = assertThrows(ValidacionException.class, () -> auth.autenticar(ana.id(), "1111"));
        assertEquals("Demasiados intentos. Espera 30 segundos.", quinto.getMessage());

        // Bloqueado: ni el PIN correcto entra, y el mensaje redondea hacia arriba (nunca 31)
        reloj.avanzar(Duration.ofMillis(800));
        ValidacionException bloqueado = assertThrows(ValidacionException.class, () -> auth.autenticar(ana.id(), "4821"));
        assertEquals("Demasiados intentos. Espera 30 segundos.", bloqueado.getMessage());
        assertEquals(Evento.ACCESO_BLOQUEADO, datos.bitacora.ultimos(1).get(0).evento());

        reloj.avanzar(AuthService.BLOQUEO);
        assertEquals(ana.id(), auth.autenticar(ana.id(), "4821").id());
    }

    @Test
    void elBloqueoSobreviveAReiniciarLaApp() {
        fallar(ana, AuthService.MAX_INTENTOS);
        AuthService trasReiniciar = nuevoAuth();
        assertThrows(ValidacionException.class, () -> trasReiniciar.autenticar(ana.id(), "4821"));
    }

    @Test
    void unAccesoCorrectoReiniciaElContador() {
        fallar(ana, AuthService.MAX_INTENTOS - 1);
        auth.autenticar(ana.id(), "4821");
        fallar(ana, AuthService.MAX_INTENTOS - 1);
        assertEquals(ana.id(), auth.autenticar(ana.id(), "4821").id(), "No debe estar bloqueada");
    }

    @Test
    void losBloqueosSonIndependientesPorUsuario() {
        fallar(ana, AuthService.MAX_INTENTOS);
        assertEquals(luis.id(), auth.autenticar(luis.id(), "1357").id());
    }

    @Test
    void usuarioInexistenteNoEntra() {
        assertThrows(ValidacionException.class, () -> auth.autenticar(999, "4821"));
    }

    @Test
    void autorizarJefeConSuContrasena() {
        assertEquals(jefe.id(), auth.autorizarJefe("tortillas2026").id());
        ValidacionException e = assertThrows(ValidacionException.class, () -> auth.autorizarJefe("1234"));
        assertEquals("Contraseña del jefe incorrecta.", e.getMessage());
    }

    @Test
    void autorizarJefeCompartaElBloqueoPorIntentos() {
        for (int i = 0; i < AuthService.MAX_INTENTOS; i++) {
            assertThrows(ValidacionException.class, () -> auth.autorizarJefe("adivinando"));
        }
        // Ni la autorización ni el login del jefe funcionan durante el bloqueo
        assertThrows(ValidacionException.class, () -> auth.autorizarJefe("tortillas2026"));
        assertThrows(ValidacionException.class, () -> auth.autenticar(jefe.id(), "tortillas2026"));
        reloj.avanzar(AuthService.BLOQUEO.plusSeconds(1));
        assertEquals(jefe.id(), auth.autorizarJefe("tortillas2026").id());
    }

    @Test
    void autorizacionFallidaQuedaEnBitacora() {
        assertThrows(ValidacionException.class, () -> auth.autorizarJefe("adivinando"));
        assertEquals(Evento.AUTORIZACION_FALLIDA, datos.bitacora.ultimos(1).get(0).evento());
    }

    @Test
    void autorizarJefeDentroDeUnaTransaccionEsUnErrorDeProgramacion() {
        // Si se permitiera, el rollback de la operación borraría el intento fallido
        assertThrows(IllegalStateException.class,
                () -> datos.bd.enTransaccion(c -> auth.autorizarJefe("tortillas2026")));
    }

    @Test
    void dosVentanasALaVezNoPuedenBorrarUnBloqueo() throws Exception {
        // Dos ventanas completas (cada una con su conexión y sus DAO) sobre el mismo archivo
        BaseDatosPrueba otra = new BaseDatosPrueba(carpeta);
        AuthService otraVentana = new AuthService(otra.bd, otra.usuarios, otra.bitacora, reloj);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread a = new Thread(() -> intentarMuchas(auth, ana, error));
        Thread b = new Thread(() -> intentarMuchas(otraVentana, ana, error));
        a.start();
        b.start();
        a.join();
        b.join();
        if (error.get() != null) {
            throw new AssertionError("Un hilo falló con un error inesperado", error.get());
        }

        Instant hasta = datos.usuarios.obtenerEstadoAcceso(ana.id()).bloqueadoHasta();
        assertTrue(hasta != null && hasta.isAfter(reloj.instant()), "El bloqueo debe seguir vigente");
        assertThrows(ValidacionException.class, () -> auth.autenticar(ana.id(), "4821"));
    }

    private static void intentarMuchas(AuthService servicio, Usuario usuario, AtomicReference<Throwable> error) {
        for (int i = 0; i < 8; i++) {
            try {
                servicio.autenticar(usuario.id(), "1111");
            } catch (ValidacionException esperado) {
                // PIN incorrecto o bloqueado: ambos son rechazos esperados
            } catch (Throwable inesperado) {
                error.compareAndSet(null, inesperado);
                return;
            }
        }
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
