package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.datos.InspectorBase;
import com.pos.core.db.BaseAntigua;
import com.pos.core.dao.BitacoraDAO;
import com.pos.core.db.Migraciones;
import com.pos.core.model.Evento;
import com.pos.core.service.RespaldoService.Respaldo;
import com.pos.core.service.RespaldoService.Tipo;
import com.pos.core.session.Sesion;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Respaldos (1.0.1 · G1b): copia verificada, publicación sin sobrescribir, rotación y permisos. */
class RespaldoServiceTest {

    @TempDir
    Path carpeta;

    private CajaPrueba caja;
    private Path respaldos;
    private RespaldoService servicio;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        respaldos = carpeta.resolve("respaldos");
        servicio = new RespaldoService(caja.datos.bd, respaldos, caja.datos.permisos, caja.datos.bitacora, caja.reloj);
        Sesion.iniciar(caja.jefe, null);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    private static boolean esPosix(Path p) {
        return Files.getFileAttributeView(p, java.nio.file.attribute.PosixFileAttributeView.class) != null;
    }

    private List<String> nombres(Path dir) throws Exception {
        try (Stream<Path> l = Files.list(dir)) {
            return l.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    void elJefeRespaldaAhoraUnaCopiaVerificadaYPrivada() throws Exception {
        Respaldo r = servicio.respaldarAhora(null, false).respaldo();

        assertEquals(Tipo.MANUAL, r.tipo());
        assertEquals("okzo-respaldo-2026-12-01_12-00-00-manual.db", r.archivo().getFileName().toString());
        InspectorBase.Info info = InspectorBase.inspeccionarCompleta(r.archivo());
        assertTrue(info.legible() && info.completa());
        assertEquals(Migraciones.versionMasReciente(), info.version());
        assertEquals(List.of(r.archivo().getFileName().toString()), nombres(respaldos), "Sin temporales sobrantes");
        if (esPosix(respaldos)) {
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(r.archivo())));
            assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(respaldos)));
        }
        assertEquals(Evento.RESPALDO, caja.datos.bitacora.ultimos(1).get(0).evento());
    }

    @Test
    void laCopiaLlevaLosDatosDeLaTienda() throws Exception {
        Respaldo r = servicio.respaldarAhora(null, false).respaldo();
        try (var c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + r.archivo());
             var rs = c.createStatement().executeQuery("SELECT nombre FROM usuarios WHERE id = " + caja.jefe.id())) {
            assertTrue(rs.next());
            assertEquals(caja.jefe.nombre(), rs.getString(1));
        }
    }

    @Test
    void unCajeroNoRespaldaAMano() {
        Sesion.cerrar();
        Sesion.iniciar(caja.ana, null);
        assertThrows(RuntimeException.class, () -> servicio.respaldarAhora(null, false));
        assertFalse(Files.exists(respaldos.resolve("okzo-respaldo-2026-12-01_12-00-00-manual.db")));
    }

    @Test
    void trasElCorteSeRespaldaSinPedirJefe() {
        Sesion.cerrar();
        Sesion.iniciar(caja.ana, null);
        Respaldo r = servicio.trasCorte().respaldo();
        assertEquals(Tipo.CORTE, r.tipo());
        assertTrue(Files.exists(r.archivo()));
        assertEquals(Evento.RESPALDO, caja.datos.bitacora.ultimos(1).get(0).evento());
    }

    @Test
    void nuncaSobrescribeUnArchivoConElMismoNombre() throws Exception {
        Files.createDirectories(respaldos);
        Path ocupado = respaldos.resolve("okzo-respaldo-2026-12-01_12-00-00-manual.db");
        Files.writeString(ocupado, "de alguien más");

        Respaldo r = servicio.respaldarAhora(null, false).respaldo();

        assertEquals("okzo-respaldo-2026-12-01_12-00-00-2-manual.db", r.archivo().getFileName().toString());
        assertEquals("de alguien más", Files.readString(ocupado));
    }

    @Test
    void seConservanLosTreintaAutomaticosMasRecientesYLosManualesNoSeTocan() throws Exception {
        Respaldo manual = servicio.respaldarAhora(null, false).respaldo();
        Respaldo primero = null;
        for (int i = 0; i < RespaldoService.AUTOMATICOS_QUE_SE_CONSERVAN + 2; i++) {
            caja.reloj.avanzar(Duration.ofHours(1));
            Respaldo r = servicio.trasCorte().respaldo();
            if (primero == null) {
                primero = r;
            }
        }
        List<Respaldo> quedan = RespaldoService.listar(respaldos);
        assertEquals(RespaldoService.AUTOMATICOS_QUE_SE_CONSERVAN,
                quedan.stream().filter(r -> r.tipo().automatico()).count());
        assertTrue(Files.exists(manual.archivo()), "El manual no rota");
        assertFalse(Files.exists(primero.archivo()), "El automático más viejo se borró");
    }

    @Test
    void conElRelojAtrasadoNoSeBorraElRespaldoRecienHecho() throws Exception {
        Respaldo primero = servicio.trasCorte().respaldo();
        for (int i = 1; i < RespaldoService.AUTOMATICOS_QUE_SE_CONSERVAN; i++) {
            caja.reloj.avanzar(Duration.ofHours(1));
            servicio.trasCorte();
        }
        caja.reloj.poner(LocalDateTime.of(2020, 1, 1, 0, 5)); // la computadora se quedó sin pila y perdió la fecha
        Respaldo nuevo = servicio.trasCorte().respaldo();
        assertTrue(Files.exists(nuevo.archivo()), "Es el único que trae el corte de hoy");
        assertFalse(Files.exists(primero.archivo()), "El que sale es el que se hizo primero");
    }

    @Test
    void elRespaldoDeAntesDeActualizarNoRota() throws Exception {
        // Es la única copia que abre la versión anterior: los cortes de los meses siguientes no lo desplazan
        Path vieja = carpeta.resolve("vieja.db");
        BaseAntigua.enVersion(vieja, Migraciones.versionMasReciente() - 1);
        Respaldo antes = RespaldoService.antesDeActualizar(vieja, respaldos, caja.reloj).orElseThrow();
        servicio.anotarAntesDeActualizar(antes);
        for (int i = 0; i < RespaldoService.AUTOMATICOS_QUE_SE_CONSERVAN + 2; i++) {
            caja.reloj.avanzar(Duration.ofHours(1));
            servicio.trasCorte();
        }
        assertTrue(Files.exists(antes.archivo()), "El de antes de actualizar sigue");
        assertEquals(RespaldoService.AUTOMATICOS_QUE_SE_CONSERVAN, RespaldoService.listar(respaldos).stream()
                .filter(r -> r.tipo() == Tipo.CORTE).count());
    }

    @Test
    void unaCarpetaElegidaQueYaNoExisteNoCreaNada() {
        Path ausente = carpeta.resolve("memoria-usb");
        RespaldoService.RespaldoFallidoException e = assertThrows(RespaldoService.RespaldoFallidoException.class,
                () -> servicio.respaldarAhora(ausente, false));
        assertTrue(e.getMessage().contains("ya no existe"));
        assertFalse(Files.exists(ausente));
    }

    @Test
    void respaldaEnLaCarpetaElegida() throws Exception {
        Path usb = Files.createDirectory(carpeta.resolve("usb"));
        Respaldo r = servicio.respaldarAhora(usb, false).respaldo();
        assertEquals(usb, r.archivo().getParent());
        assertTrue(caja.datos.bitacora.ultimos(1).get(0).detalle().contains(usb.toString()));
    }

    @Test
    void unArchivoQueOtrosPuedenLeerNoEsPrivado() throws Exception {
        Path archivo = Files.createFile(carpeta.resolve("prueba.txt"));
        if (!esPosix(archivo)) {
            return;
        }
        Files.setPosixFilePermissions(archivo, PosixFilePermissions.fromString("rw-r--r--"));
        assertFalse(RespaldoService.quedaPrivado(archivo));
        Files.setPosixFilePermissions(archivo, PosixFilePermissions.fromString("rw-------"));
        assertTrue(RespaldoService.quedaPrivado(archivo));
    }

    @Test
    void antesDeActualizarCopiaLaBaseViejaSinTocarla() throws Exception {
        Path vieja = carpeta.resolve("vieja.db");
        int anterior = Migraciones.versionMasReciente() - 1;
        BaseAntigua.enVersion(vieja, anterior);
        byte[] antes = Files.readAllBytes(vieja);

        Respaldo r = RespaldoService.antesDeActualizar(vieja, respaldos, caja.reloj).orElseThrow();

        assertEquals(Tipo.ANTES_DE_ACTUALIZAR, r.tipo());
        assertEquals(anterior, InspectorBase.inspeccionarCompleta(r.archivo()).version());
        assertTrue(java.util.Arrays.equals(antes, Files.readAllBytes(vieja)), "La base vieja no cambió");
    }

    @Test
    void antesDeActualizarNoHaceNadaSiYaEstaAlDiaONoExiste() {
        assertTrue(RespaldoService.antesDeActualizar(caja.datos.bd.archivo(), respaldos, caja.reloj).isEmpty());
        assertTrue(RespaldoService.antesDeActualizar(carpeta.resolve("no-existe.db"), respaldos, caja.reloj).isEmpty());
        assertFalse(Files.exists(respaldos));
    }

    @Test
    void siLaCopiaFallaNoQuedaElTemporal() throws Exception {
        assertThrows(RespaldoService.RespaldoFallidoException.class, () -> RespaldoService.crear(respaldos, true, true,
                Tipo.CORTE, caja.reloj, Migraciones.versionMasReciente(), temporal -> {
                    throw new java.sql.SQLException("disco lleno");
                }, RespaldoService.PUBLICAR_SIEMPRE));
        assertEquals(List.of(), nombres(respaldos), "Ni temporal ni respaldo");
    }

    @Test
    void siLaCopiaNoPasaLaVerificacionNoSePublica() throws Exception {
        assertThrows(RespaldoService.RespaldoFallidoException.class, () -> RespaldoService.crear(respaldos, true, true,
                Tipo.CORTE, caja.reloj, Migraciones.versionMasReciente(), temporal -> {
                    try {
                        Files.writeString(temporal, "no es una base");
                    } catch (java.io.IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                }, RespaldoService.PUBLICAR_SIEMPRE));
        assertEquals(List.of(), nombres(respaldos));
    }

    @Test
    void conLaSesionCerradaNoSeRespaldaNada() throws Exception {
        Path usb = Files.createDirectory(carpeta.resolve("usb"));
        String sesion = Sesion.id();
        Sesion.cerrar();
        assertThrows(RuntimeException.class, () -> Permisos.enSesion(sesion, () -> servicio.respaldarAhora(usb, false)));
        assertEquals(List.of(), nombres(usb));
    }

    @Test
    void siAlPublicarLaSesionYaNoEstaNoQuedaNada() throws Exception {
        Path usb = Files.createDirectory(carpeta.resolve("usb"));
        assertThrows(RespaldoService.RespaldoFallidoException.class, () -> RespaldoService.crear(usb, false, true,
                Tipo.MANUAL, caja.reloj, Migraciones.versionMasReciente(), temporal -> caja.datos.bd.usar(c -> {
                    try (var ps = c.prepareStatement("VACUUM INTO ?")) {
                        ps.setString(1, temporal.toString());
                        ps.execute();
                    }
                    return null;
                }), paso -> false)); // la sesión se cerró durante la copia: no se publica
        assertEquals(List.of(), nombres(usb), "Ni temporal ni respaldo en la memoria");
    }

    @Test
    void elRespaldoManualAnotaElInicioYElFinal() {
        servicio.respaldarAhora(null, false);
        var ultimos = caja.datos.bitacora.ultimos(2);
        assertEquals(Evento.RESPALDO, ultimos.get(0).evento());
        assertEquals(Evento.RESPALDO_INTENTO, ultimos.get(1).evento());
        assertTrue(ultimos.get(1).detalle().startsWith("Iniciado"));
    }

    @Test
    void antesDeActualizarSeDetieneSiLaBaseNoSePuedeLeer() throws Exception {
        Path rara = Files.writeString(carpeta.resolve("rara.db"), "no es una base de datos");
        assertThrows(RespaldoService.RespaldoFallidoException.class,
                () -> RespaldoService.antesDeActualizar(rara, respaldos, caja.reloj));
    }

    @Test
    void unArchivoVacioNoCuentaComoRespaldoYLosTemporalesViejosSeLimpian() throws Exception {
        Files.createDirectories(respaldos);
        Path reserva = Files.createFile(respaldos.resolve("okzo-respaldo-2026-11-01_10-00-00-corte.db"));
        Path temporal = Files.writeString(respaldos.resolve(".okzo-respaldo-abc.tmp"), "copia cortada");
        Path temporalReciente = Files.writeString(respaldos.resolve(".okzo-respaldo-def.tmp"), "en curso");
        java.nio.file.attribute.FileTime viejo = java.nio.file.attribute.FileTime.from(
                caja.reloj.instant().minus(Duration.ofDays(2)));
        Files.setLastModifiedTime(reserva, viejo);
        Files.setLastModifiedTime(temporal, viejo);
        Files.setLastModifiedTime(temporalReciente, java.nio.file.attribute.FileTime.from(caja.reloj.instant()));
        assertTrue(RespaldoService.listar(respaldos).isEmpty(), "La reserva vacía no es un respaldo");

        servicio.trasCorte();

        assertTrue(Files.exists(reserva), "Un archivo con nombre de respaldo no se borra por estar vacío");
        assertFalse(Files.exists(temporal));
        assertTrue(Files.exists(temporalReciente), "Uno reciente puede estar en curso: no se toca");
    }

    @Test
    void unRespaldoQueNoContieneElCorteNoLoCubre() {
        servicio.trasCorte(); // respaldo anterior al corte
        caja.datos.bitacora.registrar(caja.ana.id(), Evento.CORTE_CAJA, "Esperado $500.00");
        assertTrue(servicio.corteSinRespaldo(), "El respaldo de antes no contiene el corte");
        // Un respaldo anotado después del corte pero cuya copia empezó antes (no lo contiene) tampoco cuenta
        caja.datos.bitacora.registrar(null, Evento.RESPALDO, "Automático tras el corte: x.db (incluye hasta el registro 1)");
        assertTrue(servicio.corteSinRespaldo());
        // Un intento fallido no cuenta
        caja.datos.bitacora.registrar(null, Evento.RESPALDO_INTENTO, "Fallido: respaldo manual en /media/usb");
        assertTrue(servicio.corteSinRespaldo());
        Respaldo r = servicio.trasCorte().respaldo();
        assertTrue(r.hastaRegistro() > 0);
        assertFalse(servicio.corteSinRespaldo());
    }

    @Test
    void elRespaldoPrevioAActualizarAnotadoCubreLosCortesQueContiene() throws Exception {
        caja.datos.bitacora.registrar(caja.ana.id(), Evento.CORTE_CAJA, "Esperado $500.00");
        Respaldo r = RespaldoService.crear(respaldos, true, true, Tipo.ANTES_DE_ACTUALIZAR, caja.reloj,
                Migraciones.versionMasReciente(), temporal -> caja.datos.bd.usar(c -> {
                    try (var ps = c.prepareStatement("VACUUM INTO ?")) {
                        ps.setString(1, temporal.toString());
                        ps.execute();
                    }
                    return null;
                }), RespaldoService.PUBLICAR_SIEMPRE);
        assertTrue(servicio.corteSinRespaldo());
        servicio.anotarAntesDeActualizar(r);
        assertFalse(servicio.corteSinRespaldo());
    }

    @Test
    void unaConfirmacionTardiaDeUnaCopiaMasViejaNoReabreElAviso() {
        caja.datos.bitacora.registrar(caja.ana.id(), Evento.CORTE_CAJA, "Esperado $500.00");
        servicio.trasCorte();
        assertFalse(servicio.corteSinRespaldo());
        // Otra copia que empezó antes del corte termina después y se anota al final
        caja.datos.bitacora.registrar(null, Evento.RESPALDO, "Automático tras el corte: x.db (incluye hasta el registro 1)");
        assertFalse(servicio.corteSinRespaldo(), "Cuenta la copia confirmada que sí contiene el corte");
    }

    @Test
    void unArchivoSinConfirmarNoCuentaNiDesplazaALosConfirmados() throws Exception {
        Files.createDirectories(respaldos);
        // Publicación fallida que conservó su nombre (falló la sincronización y también quitarlo): la más reciente
        Path sinConfirmar = Files.writeString(respaldos.resolve("okzo-respaldo-2030-01-01_00-00-00-corte.db"), "copia");
        for (int i = 0; i < RespaldoService.AUTOMATICOS_QUE_SE_CONSERVAN + 1; i++) {
            caja.reloj.avanzar(Duration.ofHours(1));
            servicio.trasCorte();
        }
        long confirmados = RespaldoService.listar(respaldos).stream()
                .filter(r -> r.tipo().automatico() && !r.archivo().equals(sinConfirmar)).count();
        assertEquals(RespaldoService.AUTOMATICOS_QUE_SE_CONSERVAN, confirmados, "Siguen 30 confirmados");
        assertTrue(Files.exists(sinConfirmar), "No se borra: no es de la rotación");
        assertTrue(servicio.ultimo().orElseThrow().donde().startsWith("automático tras el corte"),
                "El último correcto es el confirmado, no el archivo sin confirmar");
    }

    @Test
    void siFallaLaConstanciaElCorteSigueSinConfirmarYSeSabePorQue() {
        BitacoraDAO real = caja.datos.bitacora;
        BitacoraDAO sinRespaldos = new BitacoraDAO() {
            @Override
            public void registrar(Integer usuarioId, Evento evento, String detalle) {
                if (evento == Evento.RESPALDO) {
                    throw new IllegalStateException("base bloqueada");
                }
                real.registrar(usuarioId, evento, detalle);
            }

            @Override
            public void registrar(Integer usuarioId, Integer autorizoId, Evento evento, String detalle) {
                real.registrar(usuarioId, autorizoId, evento, detalle);
            }

            @Override
            public java.util.Optional<Registro> ultimo(Evento evento) {
                return real.ultimo(evento);
            }

            @Override
            public List<Registro> desde(Evento evento, long despuesDe) {
                return real.desde(evento, despuesDe);
            }

            @Override
            public List<Registro> ultimos(int limite) {
                return real.ultimos(limite);
            }
        };
        RespaldoService conFallo = new RespaldoService(caja.datos.bd, respaldos, caja.datos.permisos, sinRespaldos,
                caja.reloj);
        real.registrar(caja.ana.id(), Evento.CORTE_CAJA, "Esperado $500.00");

        RespaldoService.Guardado g = conFallo.trasCorte();

        assertFalse(g.constanciaCompleta());
        assertTrue(Files.exists(g.respaldo().archivo()), "El archivo sí quedó");
        assertTrue(conFallo.corteSinRespaldo(), "Sin constancia no está confirmado");
        assertTrue(conFallo.corteGuardadoSinConstancia(), "La Caja explica que falló el registro, no la copia");
        // Cualquier Caja (también la del siguiente cajero) sabe cómo terminó sin leer la base
        assertEquals(RespaldoService.FinTrasCorte.SIN_CONSTANCIA, conFallo.ultimoTrasCorte().orElseThrow());
    }

    @Test
    void unNombreQueYaTuvoConstanciaNoSeReutilizaAunqueSuArchivoYaNoEste() throws Exception {
        Respaldo primero = servicio.trasCorte().respaldo();
        Files.delete(primero.archivo()); // como si ya hubiera rotado; el reloj vuelve a la misma fecha
        Respaldo segundo = servicio.trasCorte().respaldo();
        assertEquals(primero.fecha(), segundo.fecha());
        assertFalse(primero.archivo().equals(segundo.archivo()), "No hereda la constancia del primero");
    }

    @Test
    void elServicioRecuerdaComoTerminoElUltimoRespaldoTrasElCorte() throws Exception {
        assertTrue(servicio.ultimoTrasCorte().isEmpty());
        servicio.trasCorte();
        assertEquals(RespaldoService.FinTrasCorte.CONFIRMADO, servicio.ultimoTrasCorte().orElseThrow());
        // Falla: donde va la carpeta de respaldos hay un archivo
        Path ocupado = Files.writeString(carpeta.resolve("no-es-carpeta"), "x");
        RespaldoService sinCarpeta = new RespaldoService(caja.datos.bd, ocupado, caja.datos.permisos,
                caja.datos.bitacora, caja.reloj);
        assertThrows(RuntimeException.class, sinCarpeta::trasCorte);
        assertEquals(RespaldoService.FinTrasCorte.FALLIDO, sinCarpeta.ultimoTrasCorte().orElseThrow());
    }

    @Test
    void elCorteSinRespaldoSeVeHastaQueHayUnoCorrecto() {
        assertFalse(servicio.corteSinRespaldo(), "Sin cortes no hay nada pendiente");
        caja.datos.bitacora.registrar(caja.ana.id(), Evento.CORTE_CAJA, "Esperado $500.00");
        assertTrue(servicio.corteSinRespaldo());
        servicio.trasCorte();
        assertFalse(servicio.corteSinRespaldo());
    }

    @Test
    void enWindowsSoloEsPrivadoSiNadieMasPuedeLeer() {
        java.nio.file.attribute.UserPrincipal dueno = () -> "TIENDA\\beto";
        java.nio.file.attribute.UserPrincipal usuarios = () -> "BUILTIN\\Users";
        java.nio.file.attribute.UserPrincipal sistema = () -> "NT AUTHORITY\\SYSTEM";
        var leer = java.util.Set.of(java.nio.file.attribute.AclEntryPermission.READ_DATA);
        java.util.function.Function<java.nio.file.attribute.UserPrincipal, java.nio.file.attribute.AclEntry> permite =
                quien -> java.nio.file.attribute.AclEntry.newBuilder().setType(java.nio.file.attribute.AclEntryType.ALLOW)
                        .setPrincipal(quien).setPermissions(leer).build();
        assertTrue(RespaldoService.soloElDueno(dueno, List.of(permite.apply(dueno), permite.apply(sistema))));
        assertFalse(RespaldoService.soloElDueno(dueno, List.of(permite.apply(dueno), permite.apply(usuarios))));
    }

    @Test
    void elUltimoRespaldoEsElMasReciente() {
        assertTrue(servicio.ultimo().isEmpty());
        servicio.trasCorte();
        caja.reloj.avanzar(Duration.ofMinutes(5));
        Respaldo r = servicio.trasCorte().respaldo();
        // La bitácora anota con la hora real de SQLite; el archivo, con el reloj de la prueba
        assertFalse(servicio.ultimo().orElseThrow().fecha().isBefore(r.fecha()));
    }
}
