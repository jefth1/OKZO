package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.BaseDatosPrueba;
import com.pos.core.dao.BitacoraDAO;
import com.pos.core.model.Evento;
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
        config = new ConfiguracionService(datos.bd, datos.tienda, datos.usuarios, datos.usuarioService, datos.bitacora,
                new com.pos.core.dao.ReglaAlcoholDAOSQLite(datos.bd));
    }

    @Test
    void tiendaNuevaRequiereConfiguracion() {
        assertTrue(config.requiereConfiguracionInicial());
        assertEquals("OKZO", config.nombreTienda());
    }

    @Test
    void guardaTiendaJefeYCajeros() {
        config.completar(com.pos.ConfiguracionPrueba.datos("OKZO Centro", "Don Beto", "tortillas2026", "tortillas2026",
                List.of(new CajeroNuevo("Ana López", "4821"), new CajeroNuevo("Luis", "1357"))));

        assertFalse(config.requiereConfiguracionInicial());
        assertEquals("OKZO Centro", config.nombreTienda());
        List<Usuario> activos = datos.usuarios.listarActivos();
        assertEquals(List.of("Ana López", "Luis", "Don Beto"), activos.stream().map(Usuario::nombre).toList());
        assertEquals(Rol.ADMINISTRADOR, activos.get(2).rol());

        // Bitácora: configuración + horario de alcohol + jefe + 2 cajeros, sin credenciales
        List<BitacoraDAO.Registro> registros = datos.bitacora.ultimos(10);
        assertEquals(5, registros.size());
        assertTrue(registros.stream().anyMatch(r -> r.evento() == Evento.CONFIGURACION_INICIAL));
        assertTrue(registros.stream().noneMatch(r -> r.detalle().contains("4821") || r.detalle().contains("tortillas")));
        // Ocurrieron sin sesión: el actor se lee como nulo (no como el usuario 0)
        assertTrue(registros.stream().allMatch(r -> r.usuarioId() == null));
    }

    @Test
    void laConfiguracionInicialGuardaYConfirmaElHorarioDeAlcohol() {
        datos.bd.usar(c -> c.createStatement().executeUpdate("UPDATE regla_alcohol SET confirmada = 0")); // tienda nueva
        var alcohol = new com.pos.core.dao.ReglaAlcoholDAOSQLite(datos.bd);
        assertThrows(ValidacionException.class, () -> config.completar(com.pos.ConfiguracionPrueba.datos("OKZO", "Don Beto",
                "tortillas2026", "tortillas2026", List.of(),
                new com.pos.core.dao.ReglaAlcoholDAO.Horario(java.time.LocalTime.of(9, 0), java.time.LocalTime.of(9, 0)))));
        assertTrue(config.requiereConfiguracionInicial(), "Con el horario inválido no se guardó nada");
        assertFalse(alcohol.horarioConfirmado());
        config.completar(com.pos.ConfiguracionPrueba.datos("OKZO", "Don Beto", "tortillas2026", "tortillas2026", List.of(),
                new com.pos.core.dao.ReglaAlcoholDAO.Horario(java.time.LocalTime.of(11, 0), java.time.LocalTime.of(21, 0))));
        assertTrue(alcohol.horarioConfirmado());
        assertEquals(java.time.LocalTime.of(21, 0), alcohol.horario().fin());
    }

    @Test
    void unaTiendaConfiguradaSinJefesActivosNoVuelveALaConfiguracionInicial() {
        config.completar(com.pos.ConfiguracionPrueba.datos("OKZO", "Don Beto", "tortillas2026", "tortillas2026", List.of()));
        datos.bd.usar(c -> c.createStatement().executeUpdate("UPDATE usuarios SET activo = 0"));
        assertFalse(config.requiereConfiguracionInicial());
        assertThrows(ValidacionException.class, () -> config.completar(com.pos.ConfiguracionPrueba.datos(
                "Otra tienda", "Intruso", "tortillas2026", "tortillas2026", List.of())));
        assertEquals("OKZO", config.nombreTienda());
    }

    @Test
    void pinNoNumericoSeRechaza() {
        assertThrows(ValidacionException.class, () -> config.completar(com.pos.ConfiguracionPrueba.datos("OKZO",
                "Don Beto", "tortillas2026", "tortillas2026", List.of(new CajeroNuevo("Ana", "12a4")))));
        assertTrue(config.requiereConfiguracionInicial());
    }

    @Test
    void siUnDatoFallaNoSeGuardaNada() {
        // El segundo cajero tiene un PIN inválido: la transacción debe revertir al jefe y a Ana
        DatosConfiguracionInicial malos = com.pos.ConfiguracionPrueba.datos("OKZO", "Don Beto", "tortillas2026",
                "tortillas2026", List.of(new CajeroNuevo("Ana", "4821"), new CajeroNuevo("Luis", "12")));

        assertThrows(ValidacionException.class, () -> config.completar(malos));
        assertTrue(config.requiereConfiguracionInicial());
        assertTrue(datos.usuarios.listarActivos().isEmpty());
    }

    @Test
    void rechazaNombresRepetidos() {
        DatosConfiguracionInicial repetidos = com.pos.ConfiguracionPrueba.datos("OKZO", "Don Beto", "tortillas2026",
                "tortillas2026", List.of(new CajeroNuevo("Ana", "4821"), new CajeroNuevo(" ana ", "1357")));
        assertThrows(ValidacionException.class, () -> config.completar(repetidos));
    }

    @Test
    void contrasenaCortaOSinCoincidirSeRechaza() {
        assertThrows(ValidacionException.class, () -> config.completar(
                com.pos.ConfiguracionPrueba.datos("OKZO", "Don Beto", "corta", "corta", List.of())));
        assertThrows(ValidacionException.class, () -> config.completar(
                com.pos.ConfiguracionPrueba.datos("OKZO", "Don Beto", "tortillas2026", "tortillas2025", List.of())));
    }

    @Test
    void noSePuedeConfigurarDosVeces() {
        DatosConfiguracionInicial ok = com.pos.ConfiguracionPrueba.datos("OKZO", "Don Beto", "tortillas2026",
                "tortillas2026", List.of());
        config.completar(ok);
        assertThrows(ValidacionException.class, () -> config.completar(ok));
    }
}
