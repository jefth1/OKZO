package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.BaseDatosPrueba;
import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import com.pos.core.service.ConfiguracionService.CajeroNuevo;
import com.pos.core.service.ConfiguracionService.DatosConfiguracionInicial;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfiguracionServiceTest {

    @TempDir
    Path carpeta;

    private BaseDatosPrueba datos;
    private ConfiguracionService config;

    @BeforeEach
    void preparar() {
        datos = new BaseDatosPrueba(carpeta);
        config = new ConfiguracionService(datos.bd, datos.tienda, datos.usuarios, new UsuarioService(datos.usuarios));
    }

    @Test
    void tiendaNuevaRequiereConfiguracion() {
        assertTrue(config.requiereConfiguracionInicial());
        assertEquals("OKZO", config.nombreTienda());
    }

    @Test
    void guardaTiendaJefeYCajeros() {
        config.completar(new DatosConfiguracionInicial("OKZO Centro", "Don Beto", "tortillas2026", "tortillas2026",
                List.of(new CajeroNuevo("Ana López", "4821"), new CajeroNuevo("Luis", "1357"))));

        assertFalse(config.requiereConfiguracionInicial());
        assertEquals("OKZO Centro", config.nombreTienda());
        List<Usuario> activos = datos.usuarios.listarActivos();
        assertEquals(List.of("Ana López", "Luis", "Don Beto"), activos.stream().map(Usuario::nombre).toList());
        assertEquals(Rol.ADMINISTRADOR, activos.get(2).rol());
    }

    @Test
    void siUnDatoFallaNoSeGuardaNada() {
        // El segundo cajero tiene un PIN inválido: la transacción debe revertir al jefe y a Ana
        DatosConfiguracionInicial malos = new DatosConfiguracionInicial("OKZO", "Don Beto", "tortillas2026",
                "tortillas2026", List.of(new CajeroNuevo("Ana", "4821"), new CajeroNuevo("Luis", "12")));

        assertThrows(ValidacionException.class, () -> config.completar(malos));
        assertTrue(config.requiereConfiguracionInicial());
        assertTrue(datos.usuarios.listarActivos().isEmpty());
    }

    @Test
    void rechazaNombresRepetidos() {
        DatosConfiguracionInicial repetidos = new DatosConfiguracionInicial("OKZO", "Don Beto", "tortillas2026",
                "tortillas2026", List.of(new CajeroNuevo("Ana", "4821"), new CajeroNuevo(" ana ", "1357")));
        assertThrows(ValidacionException.class, () -> config.completar(repetidos));
    }

    @Test
    void contrasenaCortaOSinCoincidirSeRechaza() {
        assertThrows(ValidacionException.class, () -> config.completar(
                new DatosConfiguracionInicial("OKZO", "Don Beto", "corta", "corta", List.of())));
        assertThrows(ValidacionException.class, () -> config.completar(
                new DatosConfiguracionInicial("OKZO", "Don Beto", "tortillas2026", "tortillas2025", List.of())));
    }

    @Test
    void noSePuedeConfigurarDosVeces() {
        DatosConfiguracionInicial ok = new DatosConfiguracionInicial("OKZO", "Don Beto", "tortillas2026",
                "tortillas2026", List.of());
        config.completar(ok);
        assertThrows(ValidacionException.class, () -> config.completar(ok));
    }
}
