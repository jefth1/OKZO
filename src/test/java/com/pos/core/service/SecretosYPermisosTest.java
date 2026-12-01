package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.BaseDatosPrueba;
import com.pos.core.model.Evento;
import com.pos.core.model.Usuario;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SecretosYPermisosTest {

    @TempDir
    Path carpeta;

    @Test
    void reglasDelPin() {
        assertDoesNotThrow(() -> Secretos.validarPin("0042"));
        for (String malo : new String[]{null, "", "123", "12345", "12a4", " 123"}) {
            assertThrows(ValidacionException.class, () -> Secretos.validarPin(malo), "PIN: " + malo);
        }
    }

    @Test
    void reglasDeLaContrasena() {
        assertDoesNotThrow(() -> Secretos.validarContrasena("tortillas2026", "tortillas2026"));
        assertThrows(ValidacionException.class, () -> Secretos.validarContrasena("        ", "        "));
        assertThrows(ValidacionException.class, () -> Secretos.validarContrasena("corta", "corta"));
        assertThrows(ValidacionException.class, () -> Secretos.validarContrasena("tortillas2026", "otra"));
        // 37 "ñ" = 74 bytes en UTF-8: pasa el largo en caracteres pero excede el límite de BCrypt
        String larga = "ñ".repeat(37);
        assertThrows(ValidacionException.class, () -> Secretos.validarContrasena(larga, larga));
    }

    @Test
    void elLimiteDe72BytesSeAplicaAlCrearNoAlVerificar() {
        // Una contraseña larga registrada antes del límite debe seguir funcionando
        String larga = "a".repeat(80);
        assertTrue(Secretos.coincide(larga, Secretos.hashear(larga)));
        assertFalse(Secretos.coincide("otra", Secretos.hashear(larga)));
        assertFalse(Secretos.coincide("algo", "hash-dañado"));
    }

    @Test
    void soloElJefeDeLaSesionPuedeDarDeAltaUsuarios() {
        BaseDatosPrueba datos = new BaseDatosPrueba(carpeta);
        Usuario jefe = datos.jefe("Don Beto", "tortillas2026");
        Usuario ana = datos.cajero("Ana", "4821");
        UsuarioService servicio = datos.usuarioService;
        try {
            Sesion.cerrar();
            assertThrows(ValidacionException.class, () -> servicio.crearCajero("Luis", "1357"));

            // Sesión de cajera: no puede, aunque exista un jefe activo en la base
            Sesion.iniciar(ana, null);
            assertThrows(ValidacionException.class, () -> servicio.crearCajero("Luis", "1357"));
            assertThrows(ValidacionException.class, () -> servicio.crearJefe("Pepe", "tortillas2026", "tortillas2026"));

            Sesion.iniciar(jefe, null);
            servicio.crearCajero("Luis", "1357");
            assertEquals(3, datos.usuarios.listarActivos().size());
            assertEquals(Evento.ALTA_USUARIO, datos.bitacora.ultimos(1).get(0).evento());
            assertEquals(jefe.id(), datos.bitacora.ultimos(1).get(0).usuarioId());
        } finally {
            Sesion.cerrar();
        }
    }
}
