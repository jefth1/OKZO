package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.dao.TurnoDAOSQLite;
import com.pos.core.dao.VentaDAOSQLite;
import com.pos.core.datos.Arranque;
import com.pos.core.datos.CarpetaDatos;
import com.pos.core.datos.Restauracion;
import com.pos.core.db.BaseAntigua;
import com.pos.core.db.ConexionBD;
import com.pos.core.db.Migraciones;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Unidad;
import com.pos.core.service.RestauracionService.Preparada;
import com.pos.core.session.Sesion;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Restaurar un respaldo (1.0.1 · G1c): verificación, tienda, folios, confirmación e instalación. */
class RestauracionServiceTest {

    @TempDir
    Path carpeta;

    private CajaPrueba caja;
    private Path base;
    private RespaldoService respaldos;
    private RestauracionService restauracion;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        caja.datos.tienda.guardarNombre("Abarrotes Lupita");
        base = caja.datos.bd.archivo();
        respaldos = new RespaldoService(caja.datos.bd, carpeta.resolve("respaldos"), caja.datos.permisos,
                caja.datos.bitacora, caja.reloj);
        restauracion = new RestauracionService(caja.datos.bd, caja.datos.permisos, caja.auth,
                new TurnoDAOSQLite(caja.datos.bd), respaldos, caja.datos.bitacora);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
        RestauracionService.olvidarIntentos();
    }

    private void comoJefe() {
        Sesion.cerrar();
        Sesion.iniciar(caja.jefe, null);
    }

    private void comoCajero() {
        Sesion.cerrar();
        Sesion.iniciar(caja.ana, null);
    }

    /** Un turno con {@code n} ventas cobradas (abre y cierra la caja como el cajero). */
    private void turnoConVentas(int n) {
        comoCajero();
        caja.abrirCaja(50_000);
        for (int i = 0; i < n; i++) {
            Ticket t = new Ticket();
            caja.ventas.agregar(t, caja.leche, Unidad.MIL);
            caja.ventas.cobrar(t, List.of(new Pago(MetodoPago.EFECTIVO, t.totalCentavos(), "")));
        }
        caja.cerrarCaja(caja.turnos.resumen().esperadoCentavos());
    }

    private Path respaldoManual() {
        comoJefe();
        return respaldos.respaldarAhora(null, false).respaldo().archivo();
    }

    private static long numero(ConexionBD bd, String sql) {
        return bd.usar(c -> {
            try (ResultSet rs = c.createStatement().executeQuery(sql)) {
                rs.next();
                return rs.getLong(1);
            }
        });
    }

    private Optional<Restauracion.Instalacion> instalar(Path enBase) throws IOException {
        return instalar(enBase, () -> { });
    }

    private Optional<Restauracion.Instalacion> instalar(Path enBase, Restauracion.AlInstalar alInstalar)
            throws IOException {
        return Restauracion.instalarSiHay(enBase, enBase.resolveSibling("restauraciones.log"),
                Migraciones.versionMasReciente(), alInstalar);
    }

    /** Temporales de preparación que quedan en la carpeta privada de la base. */
    private List<String> temporales() throws IOException {
        Path privada = Restauracion.carpetaRestauracion(base);
        return Files.isDirectory(privada)
                ? nombres(privada).stream().filter(n -> n.startsWith("preparando-")).toList() : List.of();
    }

    private static List<String> nombres(Path dir) throws IOException {
        try (Stream<Path> l = Files.list(dir)) {
            return l.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    void restauraUnRespaldoDeLaTiendaSinRepetirFolios() throws Exception {
        turnoConVentas(2);
        Path copia = respaldoManual();
        turnoConVentas(3); // folios 3, 4 y 5: se entregaron después de la copia
        comoJefe();

        Preparada p = restauracion.preparar(copia);
        assertEquals("Abarrotes Lupita", p.resumen().tienda());
        assertEquals(2, p.resumen().ultimoFolio());
        assertFalse(p.resumen().turnoAbierto());
        assertFalse(p.resumen().sinIdentificador());

        restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, null);

        assertTrue(Files.exists(Restauracion.archivoPendiente(base)));
        assertTrue(Files.exists(Restauracion.archivoMarca(base)));
        assertTrue(RespaldoService.disponibles(carpeta.resolve("respaldos")).stream()
                .anyMatch(r -> r.tipo() == RespaldoService.Tipo.ANTES_DE_RESTAURAR), "La base actual quedó respaldada");

        Restauracion.Instalacion hecha = instalar(base).orElseThrow();

        assertEquals(2, numero(caja.datos.bd, "SELECT COUNT(*) FROM ventas"));
        assertEquals(6, new VentaDAOSQLite(caja.datos.bd).siguienteFolio(), "Los folios 3 a 5 no se repiten");
        assertTrue(hecha.instalada());
        assertTrue(hecha.carpeta().getFileName().toString().startsWith("okzo-reemplazada-"));
        assertEquals(5, numero(new ConexionBD(hecha.carpeta().resolve(base.getFileName())),
                "SELECT COUNT(*) FROM ventas"), "La base anterior quedó guardada aparte");
        assertTrue(Files.readString(carpeta.resolve("restauraciones.log")).contains("Restauración instalada"));
        assertFalse(Files.exists(Restauracion.archivoMarca(base)));
        assertEquals(1, numero(caja.datos.bd, "SELECT COUNT(*) FROM bitacora WHERE evento = 'RESTAURACION'"));
    }

    @Test
    void sinLaContrasenaDelJefeOConTurnoAbiertoNoSeRestaura() {
        turnoConVentas(1);
        Path copia = respaldoManual();
        Preparada p = restauracion.preparar(copia);

        assertThrows(ValidacionException.class, () -> restauracion.confirmarComoJefe(p, "otra", null));
        comoCajero();
        caja.abrirCaja(10_000);
        comoJefe();
        ValidacionException turno = assertThrows(ValidacionException.class,
                () -> restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, null));
        assertTrue(turno.getMessage().contains("turno abierto"), turno.getMessage());
        assertFalse(Files.exists(Restauracion.archivoMarca(base)));
        RestauracionService.descartar(p);
    }

    @Test
    void unCajeroNoPuedeRestaurar() {
        Path copia = respaldoManual();
        Preparada p = restauracion.preparar(copia);
        comoCajero();
        assertThrows(ValidacionException.class,
                () -> restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, null));
        RestauracionService.descartar(p);
    }

    @Test
    void unRespaldoDeOtraTiendaSeRechaza() throws Exception {
        Path otraCarpeta = Files.createDirectory(carpeta.resolve("otra"));
        CajaPrueba otra = new CajaPrueba(otraCarpeta);
        otra.datos.tienda.guardarNombre("Miscelánea Juárez");
        Sesion.cerrar();
        Sesion.iniciar(otra.jefe, null);
        Path copia = new RespaldoService(otra.datos.bd, otraCarpeta.resolve("respaldos"), otra.datos.permisos,
                otra.datos.bitacora, otra.reloj).respaldarAhora(null, false).respaldo().archivo();
        comoJefe();

        Preparada p = restauracion.preparar(copia);
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, null));
        assertTrue(e.getMessage().contains("otra tienda"), e.getMessage());
        RestauracionService.descartar(p);
    }

    @Test
    void unArchivoQueNoEsDeOkzoSeRechazaSinDejarTemporales() throws Exception {
        Path texto = Files.writeString(carpeta.resolve("notas.db"), "no es una base");
        assertThrows(ValidacionException.class, () -> restauracion.preparar(texto));
        assertThrows(ValidacionException.class, () -> restauracion.preparar(carpeta.resolve("no-existe.db")));
        assertTrue(temporales().isEmpty());
    }

    @Test
    void enUnaComputadoraNuevaConfirmaUnJefeDeLaCopiaYLosFoliosPasanALaSerieSiguiente() throws Exception {
        turnoConVentas(2);
        Path copia = respaldoManual();
        Path nueva = Files.createDirectories(carpeta.resolve("nueva").resolve("datos")).resolve("okzo.db");
        RestauracionService sinBase = RestauracionService.sinBase(nueva);

        Preparada p = sinBase.preparar(copia);
        assertThrows(ValidacionException.class, () -> sinBase.confirmarConJefeDeLaCopia(p, "Don Beto", "otra", null));
        assertThrows(ValidacionException.class,
                () -> sinBase.confirmarConJefeDeLaCopia(p, "Ana López", "4821", null), "Un cajero no confirma");
        assertThrows(IllegalStateException.class, () -> sinBase.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, null));
        sinBase.confirmarConJefeDeLaCopia(p, "  don beto ", CajaPrueba.CONTRASENA_JEFE, null);

        assertTrue(instalar(nueva).isPresent());
        ConexionBD restaurada = new ConexionBD(nueva);
        assertEquals(1_000_001, new VentaDAOSQLite(restaurada).siguienteFolio(), "Serie nueva: 2 → 1000001");
    }

    @Test
    void enLaConfiguracionInicialSoloSiLaTiendaNoEstaConfigurada() {
        Path copia = respaldoManual();
        Preparada p = restauracion.preparar(copia);
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> restauracion.confirmarConJefeDeLaCopia(p, "Don Beto", CajaPrueba.CONTRASENA_JEFE, null));
        assertTrue(e.getMessage().contains("Configuración"), e.getMessage());
        RestauracionService.descartar(p);
    }

    @Test
    void unaCopiaDeLaVersionAnteriorPideElNombreYRecibeElIdentificadorDeEstaTienda() throws Exception {
        Path vieja = carpeta.resolve("de-la-1.0.0.db");
        BaseAntigua.crear(vieja, true); // «Abarrotes Lupita», esquema V8 (sin identificador)
        String identificador = caja.datos.bd.usar(c -> {
            try (ResultSet rs = c.createStatement().executeQuery("SELECT identificador FROM tienda")) {
                rs.next();
                return rs.getString(1);
            }
        });
        comoJefe();

        Preparada p = restauracion.preparar(vieja);
        assertTrue(p.resumen().sinIdentificador());
        assertThrows(ValidacionException.class,
                () -> restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, null));
        assertThrows(ValidacionException.class,
                () -> restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, "Otra tienda"));
        restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, " abarrotes  lupita ");

        instalar(base).orElseThrow();
        assertEquals(identificador, caja.datos.bd.usar(c -> {
            try (ResultSet rs = c.createStatement().executeQuery("SELECT identificador FROM tienda")) {
                rs.next();
                return rs.getString(1);
            }
        }));
        // Un respaldo de la 1.0.0 trae el horario de alcohol sin confirmar: Caja no lo vende hasta que el jefe lo revise
        ReglaAlcoholService regla = new ReglaAlcoholService(new com.pos.core.dao.ReglaAlcoholDAOSQLite(caja.datos.bd),
                caja.reloj);
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> regla.validar(true, "Cerveza", java.time.LocalDateTime.of(2026, 12, 1, 12, 0)));
        assertTrue(e.getMessage().contains("falta que el jefe confirme"), e.getMessage());
        regla.validar(false, "Leche", java.time.LocalDateTime.of(2026, 12, 1, 12, 0)); // lo demás sí
    }

    @Test
    void unaCopiaSinMarcaEsDeUnaPreparacionCortadaYSeBorra() throws Exception {
        Files.createDirectories(Restauracion.carpetaRestauracion(base));
        Path pendiente = Files.writeString(Restauracion.archivoPendiente(base), "a medias");
        assertTrue(instalar(base).isEmpty());
        assertFalse(Files.exists(pendiente));
        assertEquals(1, numero(caja.datos.bd, "SELECT COUNT(*) FROM tienda"), "La base no cambió");
    }

    @Test
    void unaMarcaSinCopiaYSinLaBaseRestauradaNoSeDaPorInstalada() throws Exception {
        Files.createDirectories(Restauracion.carpetaRestauracion(base));
        Files.writeString(Restauracion.archivoMarca(base), "respaldo «x.db»\nhuella=abc\n");
        Restauracion.Instalacion r = instalar(base).orElseThrow();
        assertEquals(Restauracion.Estado.FALLIDA, r.estado());
        assertEquals(null, r.carpeta());
        assertFalse(Files.exists(Restauracion.archivoMarca(base)));
        assertTrue(Files.readString(carpeta.resolve("restauraciones.log")).contains("NO instalada"));
        assertEquals(1, numero(caja.datos.bd, "SELECT COUNT(*) FROM tienda"), "La base no cambió");
    }

    @Test
    void unaCopiaPendienteVaciaNoReemplazaLaBase() throws Exception {
        Path copia = respaldoManual();
        restauracion.confirmarComoJefe(restauracion.preparar(copia), CajaPrueba.CONTRASENA_JEFE, null);
        Path pendiente = Restauracion.archivoPendiente(base);
        Files.write(pendiente, new byte[0]); // truncada a cero bytes después de confirmar

        Restauracion.Instalacion r = instalar(base).orElseThrow();

        assertEquals(Restauracion.Estado.FALLIDA, r.estado());
        assertTrue(r.carpeta().getFileName().toString().startsWith("prueba.db.restauracion-fallida-"));
        assertEquals(1, numero(caja.datos.bd, "SELECT COUNT(*) FROM tienda"), "La base sigue");
        assertTrue(nombres(carpeta).stream().noneMatch(n -> n.startsWith("okzo-reemplazada-")));
    }

    @Test
    void sinBaseUnDiarioSueltoSeApartaParaQueNoSeLePegueALaCopia() throws Exception {
        Path copia = respaldoManual();
        Path nueva = Files.createDirectories(carpeta.resolve("suelto")).resolve("okzo.db");
        Files.writeString(Path.of(nueva + "-wal"), "de otra base");
        RestauracionService sinBase = RestauracionService.sinBase(nueva);
        sinBase.confirmarConJefeDeLaCopia(sinBase.preparar(copia), "Don Beto", CajaPrueba.CONTRASENA_JEFE, null);

        assertTrue(instalar(nueva).orElseThrow().instalada());

        assertFalse(Files.exists(Path.of(nueva + "-wal")));
        assertTrue(nombres(nueva.getParent()).stream().anyMatch(n -> n.startsWith("okzo.db-wal.suelto-")));
        assertEquals(1, numero(new ConexionBD(nueva), "SELECT COUNT(*) FROM tienda"));
    }

    @Test
    void conUnaCopiaDeLaVersionAnteriorDeOtroNombreSeEscribeElDeEstaTienda() throws Exception {
        Path vieja = carpeta.resolve("de-la-1.0.0.db");
        BaseAntigua.crear(vieja, true); // «Abarrotes Lupita»
        caja.datos.tienda.guardarNombre("Abarrotes Lupita Centro");
        comoJefe();
        Preparada p = restauracion.preparar(vieja);
        assertEquals(Optional.of("Abarrotes Lupita Centro"), restauracion.tiendaActual());

        ValidacionException e = assertThrows(ValidacionException.class,
                () -> restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, "Abarrotes Lupita"));
        assertTrue(e.getMessage().contains("no «Abarrotes Lupita Centro»"), "Señala que los nombres difieren");
        restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, "abarrotes lupita centro");
        assertTrue(Files.exists(Restauracion.archivoMarca(base)));
    }

    @Test
    void unaCopiaPendienteDanadaSeAparteYSeSigueConLaBase() throws Exception {
        Files.createDirectories(Restauracion.carpetaRestauracion(base));
        Files.writeString(Restauracion.archivoPendiente(base), "dañada");
        Files.writeString(Restauracion.archivoMarca(base), "respaldo «x.db»");

        Restauracion.Instalacion r = instalar(base).orElseThrow();

        assertFalse(r.instalada());
        assertTrue(r.carpeta().getFileName().toString().startsWith("prueba.db.restauracion-fallida-"));
        assertEquals("dañada", Files.readString(r.carpeta()), "Se conserva para revisarla");
        assertFalse(Files.exists(Restauracion.archivoMarca(base)), "No se repite en cada arranque");
        assertFalse(Files.exists(Restauracion.archivoPendiente(base)));
        assertEquals(1, numero(caja.datos.bd, "SELECT COUNT(*) FROM tienda"), "La base no cambió");
        assertTrue(Files.readString(carpeta.resolve("restauraciones.log")).contains("NO instalada"));
        assertTrue(instalar(base).isEmpty());
    }

    @Test
    void recuperarDosVecesElMismoRespaldoNoRepiteLaSerieDeFolios() throws Exception {
        turnoConVentas(2);
        Path copia = respaldoManual();
        Path nueva = Files.createDirectories(carpeta.resolve("nueva")).resolve("okzo.db");

        RestauracionService primera = RestauracionService.sinBase(nueva);
        primera.confirmarConJefeDeLaCopia(primera.preparar(copia), "Don Beto", CajaPrueba.CONTRASENA_JEFE, null);
        instalar(nueva).orElseThrow();
        assertEquals(1_000_001, new VentaDAOSQLite(new ConexionBD(nueva)).siguienteFolio());
        // Se pierde la base (con ventas desde el 1000001) y se recupera otra vez el mismo respaldo
        Files.delete(nueva);
        RestauracionService segunda = RestauracionService.sinBase(nueva);
        segunda.confirmarConJefeDeLaCopia(segunda.preparar(copia), "Don Beto", CajaPrueba.CONTRASENA_JEFE, null);
        instalar(nueva).orElseThrow();

        assertEquals(2_000_001, new VentaDAOSQLite(new ConexionBD(nueva)).siguienteFolio(),
                "La serie 1000001 ya se dio en esta computadora");
    }

    @Test
    void conUnJefeDeLaCopiaCincoFallosBloqueanAunqueDespuesAcierte() {
        Path copia = respaldoManual();
        RestauracionService sinBase = RestauracionService.sinBase(carpeta.resolve("otra.db"));
        Preparada p = sinBase.preparar(copia);
        for (int i = 0; i < 4; i++) {
            ValidacionException e = assertThrows(ValidacionException.class,
                    () -> sinBase.confirmarConJefeDeLaCopia(p, "Don Beto", "mal", null));
            assertTrue(e.getMessage().startsWith("Ese nombre"), e.getMessage());
        }
        ValidacionException quinto = assertThrows(ValidacionException.class,
                () -> sinBase.confirmarConJefeDeLaCopia(p, "Don Beto", "mal", null));
        assertTrue(quinto.getMessage().startsWith("Demasiados intentos"), quinto.getMessage());
        // Ni con la contraseña correcta, ni preparando la copia de nuevo
        Preparada otraVez = sinBase.preparar(copia);
        ValidacionException bloqueado = assertThrows(ValidacionException.class,
                () -> sinBase.confirmarConJefeDeLaCopia(otraVez, " DON BETO ", CajaPrueba.CONTRASENA_JEFE, null));
        assertTrue(bloqueado.getMessage().startsWith("Demasiados intentos"), bloqueado.getMessage());
        assertFalse(Files.exists(Restauracion.archivoMarca(base)));
        RestauracionService.descartar(p);
        RestauracionService.descartar(otraVez);
    }

    @Test
    void unaCopiaDescartadaYaNoSePuedeConfirmar() {
        Path copia = respaldoManual();
        Preparada p = restauracion.preparar(copia);
        RestauracionService.descartar(p);
        assertFalse(p.sigueDisponible());
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, null));
        assertTrue(e.getMessage().contains("otra vez"), e.getMessage());
        assertFalse(Files.exists(Restauracion.archivoPendiente(base)));
    }

    @Test
    void losTemporalesDeUnaPreparacionSinConfirmarSeBorranAlArrancar() throws Exception {
        Path copia = respaldoManual();
        restauracion.preparar(copia); // se cierra OKZO sin confirmar ni volver
        Path marcaAMedias = Restauracion.carpetaRestauracion(base).resolve("marca.tmp");
        Files.writeString(marcaAMedias, "a medias");
        assertFalse(temporales().isEmpty());

        assertTrue(instalar(base).isEmpty());

        assertTrue(temporales().isEmpty());
        assertFalse(Files.exists(marcaAMedias));
    }

    @Test
    void siLaBaseActualEsDeUnaVersionMasNuevaOEstaEnUsoLaRestauracionEspera() throws Exception {
        Path copia = respaldoManual();
        Preparada p = restauracion.preparar(copia);
        restauracion.confirmarComoJefe(p, CajaPrueba.CONTRASENA_JEFE, null);
        // En uso por otro programa: una transacción de escritura abierta
        try (var otro = java.sql.DriverManager.getConnection("jdbc:sqlite:" + base);
             var st = otro.createStatement()) {
            st.execute("BEGIN EXCLUSIVE");
            assertEquals(Restauracion.Estado.OCUPADA, instalar(base).orElseThrow().estado());
            st.execute("ROLLBACK");
        }
        assertTrue(Files.exists(Restauracion.archivoMarca(base)), "Sigue pendiente");
        // De una versión más nueva
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate(
                "INSERT INTO version_esquema (version) VALUES (" + (Migraciones.versionMasReciente() + 1) + ")"));
        assertEquals(Restauracion.Estado.VERSION_NUEVA, instalar(base).orElseThrow().estado());
        assertTrue(Files.exists(Restauracion.archivoPendiente(base)), "No se apartó nada");
        assertTrue(nombres(carpeta).stream().noneMatch(n -> n.startsWith("okzo-reemplazada-")));
    }

    @Test
    void siSeCortaAntesDeQuitarLaMarcaElSiguienteArranqueLoTermina() throws Exception {
        turnoConVentas(1);
        Path copia = respaldoManual();
        restauracion.confirmarComoJefe(restauracion.preparar(copia), CajaPrueba.CONTRASENA_JEFE, null);
        int[] veces = {0};

        assertThrows(IOException.class, () -> instalar(base, () -> {
            veces[0]++;
            throw new IOException("corte");
        }));
        assertTrue(Files.exists(Restauracion.archivoMarca(base)), "La marca sigue");
        assertFalse(Files.exists(Restauracion.archivoPendiente(base)), "La copia ya está en su lugar");

        Restauracion.Instalacion hecha = instalar(base, () -> veces[0]++).orElseThrow();
        assertEquals(2, veces[0], "Lo de después de instalar se repite");
        assertTrue(hecha.carpeta().getFileName().toString().startsWith("okzo-reemplazada-"),
                "Recuerda dónde quedó la base anterior");
        assertFalse(Files.exists(Restauracion.archivoMarca(base)));
    }

    @Test
    void alArrancarSeInstalaLaRestauracionPendienteAntesDeDecidir() throws Exception {
        turnoConVentas(2);
        Path copia = respaldoManual();
        CarpetaDatos okzo = new CarpetaDatos(carpeta.resolve("okzo"));
        // Recuperación sin base: la vigente falta
        Files.createDirectories(okzo.datos());
        RestauracionService sinBase = RestauracionService.sinBase(okzo.vigente());
        sinBase.confirmarConJefeDeLaCopia(sinBase.preparar(copia), "Don Beto", CajaPrueba.CONTRASENA_JEFE, null);

        Arranque arranque = new Arranque(okzo, Migraciones.versionMasReciente(), caja.reloj);
        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.LISTA, r.tipo());
        assertTrue(arranque.restauracionInstalada().isPresent());
        assertEquals(2, numero(new ConexionBD(okzo.vigente()), "SELECT COUNT(*) FROM ventas"));
        assertTrue(Files.readString(okzo.registroRestauraciones()).contains("Restauración instalada"));
    }

    @Test
    void siOtroProgramaLeeLaBaseEnWalElArranqueNoLaAbreYLaRestauracionEspera() throws Exception {
        Path copia = respaldoManual();
        CarpetaDatos okzo = new CarpetaDatos(carpeta.resolve("okzo-wal"));
        Files.createDirectories(okzo.datos());
        ConexionBD vigente = new ConexionBD(okzo.vigente());
        Migraciones.aplicar(vigente);
        vigente.usar(c -> c.createStatement().executeUpdate("INSERT INTO tienda (id, nombre) VALUES (1, 'Abarrotes Lupita')"));
        RestauracionService sinBase = RestauracionService.sinBase(okzo.vigente());
        sinBase.confirmarConJefeDeLaCopia(sinBase.preparar(copia), "Don Beto", CajaPrueba.CONTRASENA_JEFE, null);

        try (var otro = java.sql.DriverManager.getConnection("jdbc:sqlite:" + okzo.vigente());
             var st = otro.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("BEGIN");
            try (var rs = st.executeQuery("SELECT COUNT(*) FROM tienda")) {
                rs.next(); // lectura abierta: se puede leer, pero no cambiar el diario
            }
            Arranque arranque = new Arranque(okzo, Migraciones.versionMasReciente(), caja.reloj);
            Arranque.Resultado r = arranque.preparar();

            assertEquals(Arranque.Tipo.OCUPADA, r.tipo(), "No se abre la base con la restauración pendiente");
            assertTrue(arranque.hayRestauracionAplazada());
            st.execute("ROLLBACK");
        }
        assertTrue(Files.exists(Restauracion.archivoMarca(okzo.vigente())), "Sigue pendiente");
        assertTrue(Files.exists(Restauracion.archivoPendiente(okzo.vigente())));
    }

    @Test
    void unDiarioDeReversionDeUnaBaseDanadaNoSeLePegaALaRestaurada() throws Exception {
        Path copia = respaldoManual();
        Path otra = Files.createDirectories(carpeta.resolve("danada")).resolve("okzo.db");
        Files.writeString(otra, "no es una base");
        Files.writeString(Path.of(otra + "-journal"), "diario caliente de la base anterior");
        RestauracionService sinBase = RestauracionService.sinBase(otra);
        sinBase.confirmarConJefeDeLaCopia(sinBase.preparar(copia), "Don Beto", CajaPrueba.CONTRASENA_JEFE, null);

        Restauracion.Instalacion r = instalar(otra).orElseThrow();

        assertTrue(r.instalada());
        assertFalse(Files.exists(Path.of(otra + "-journal")), "No queda junto a la restaurada");
        assertTrue(Files.exists(r.carpeta().resolve("okzo.db-journal")), "Se guardó con la base anterior");
        assertEquals("no es una base", Files.readString(r.carpeta().resolve("okzo.db")));
        assertEquals(1, numero(new ConexionBD(otra), "SELECT COUNT(*) FROM tienda"));
    }

    @Test
    void dosBasesEnLaMismaCarpetaNoCompartenLaRestauracion() throws Exception {
        Path copia = respaldoManual();
        restauracion.confirmarComoJefe(restauracion.preparar(copia), CajaPrueba.CONTRASENA_JEFE, null);
        Path vecina = carpeta.resolve("vecina.db");
        Migraciones.aplicar(new ConexionBD(vecina));

        assertTrue(instalar(vecina).isEmpty(), "La restauración es de prueba.db, no de vecina.db");
        assertTrue(Files.exists(Restauracion.archivoMarca(base)), "Sigue pendiente para su base");
        assertTrue(Files.exists(Restauracion.archivoPendiente(base)));
    }

    @Test
    void cajaYCajaDbNoCompartenRestauracionYLaLimpiezaNoTocaVecinos() throws Exception {
        Path copia = respaldoManual();
        Path dir = Files.createDirectories(carpeta.resolve("vecinas"));
        Path cajaDb = dir.resolve("caja.db");
        Path caja = dir.resolve("caja");
        Migraciones.aplicar(new ConexionBD(caja));
        // Archivos ajenos con nombres parecidos a los de una restauración
        Path vecina = Files.writeString(dir.resolve("caja-restauracion-pendiente.db"), "otra base");
        Path historico = Files.writeString(dir.resolve(".caja-restauracion-historico.db"), "otra más");
        RestauracionService paraCajaDb = RestauracionService.sinBase(cajaDb);
        paraCajaDb.confirmarConJefeDeLaCopia(paraCajaDb.preparar(copia), "Don Beto", CajaPrueba.CONTRASENA_JEFE, null);

        assertTrue(instalar(caja).isEmpty(), "La restauración es de caja.db, no de caja");
        assertEquals(0, numero(new ConexionBD(caja), "SELECT COUNT(*) FROM tienda"), "caja no cambió");
        assertTrue(instalar(cajaDb).orElseThrow().instalada());
        assertEquals(1, numero(new ConexionBD(cajaDb), "SELECT COUNT(*) FROM tienda"));
        assertTrue(Files.exists(vecina) && Files.exists(historico), "Los vecinos se conservan");
    }

    @Test
    void unaMarcaDeOtraBaseNoSeInstala() throws Exception {
        Path copia = respaldoManual();
        restauracion.confirmarComoJefe(restauracion.preparar(copia), CajaPrueba.CONTRASENA_JEFE, null);
        Path marca = Restauracion.archivoMarca(base);
        Files.writeString(marca, Files.readString(marca).replaceAll("(?m)^destino=.*$", "destino=/otra/carpeta/prueba.db"));

        Restauracion.Instalacion r = instalar(base).orElseThrow();

        assertEquals(Restauracion.Estado.FALLIDA, r.estado());
        assertEquals(1, numero(caja.datos.bd, "SELECT COUNT(*) FROM tienda"), "La base no cambió");
        assertTrue(nombres(carpeta).stream().noneMatch(n -> n.startsWith("okzo-reemplazada-")));
    }

    @Test
    void unaRestauracionCopiadaJuntoAOtraBaseDelMismoNombreNoSeInstala() throws Exception {
        Path copia = respaldoManual();
        Path a = Files.createDirectories(carpeta.resolve("a")).resolve("okzo.db");
        Path b = Files.createDirectories(carpeta.resolve("b")).resolve("okzo.db");
        Migraciones.aplicar(new ConexionBD(b));
        RestauracionService paraA = RestauracionService.sinBase(a);
        paraA.confirmarConJefeDeLaCopia(paraA.preparar(copia), "Don Beto", CajaPrueba.CONTRASENA_JEFE, null);
        // Alguien copia la carpeta de restauración de a/ junto a b/okzo.db
        Path origen = Restauracion.carpetaRestauracion(a);
        Path destino = Files.createDirectories(Restauracion.carpetaRestauracion(b));
        try (Stream<Path> l = Files.list(origen)) {
            for (Path f : l.toList()) {
                Files.copy(f, destino.resolve(f.getFileName()));
            }
        }

        assertEquals(Restauracion.Estado.FALLIDA, instalar(b).orElseThrow().estado());
        assertEquals(0, numero(new ConexionBD(b), "SELECT COUNT(*) FROM tienda"), "b no cambió");
        assertTrue(instalar(a).orElseThrow().instalada(), "En a sí se instala");
    }

    @Test
    void siLaCarpetaDeRestauracionEsUnEnlaceNoSeSigueNiSeLimpia() throws Exception {
        Path ajena = Files.createDirectories(carpeta.resolve("ajena"));
        Path pendienteAjeno = Files.writeString(ajena.resolve("pendiente.db"), "no es de OKZO");
        Path preparandoAjeno = Files.writeString(ajena.resolve("preparando-1.tmp"), "tampoco");
        Path enlace = Restauracion.carpetaRestauracion(base);
        try {
            Files.createSymbolicLink(enlace, ajena);
        } catch (UnsupportedOperationException | IOException e) {
            org.junit.jupiter.api.Assumptions.abort("Sin enlaces simbólicos en este sistema");
        }

        assertTrue(instalar(base).isEmpty());
        assertTrue(Files.exists(pendienteAjeno) && Files.exists(preparandoAjeno), "No se borró nada ajeno");
        assertThrows(ValidacionException.class, () -> restauracion.preparar(respaldoManual()),
                "Tampoco se prepara una copia ahí");
        assertTrue(Files.exists(preparandoAjeno));
    }

    @Test
    void unNombreQueTerminaEnEspacioNoSeConfundeConElVecinoSinEspacio() throws Exception {
        noSeInstalaEnLaVecina("okzo.db ", "okzo.db"); // el strip() de la marca anterior los igualaba
    }

    @Test
    void unNombreConSaltoDeLineaNoSeConfundeConElVecinoCortado() throws Exception {
        noSeInstalaEnLaVecina("okzo.db\nx", "okzo.db"); // la lectura por líneas cortaba en el salto
    }

    /**
     * Una restauración confirmada para {@code propio}, copiada junto a {@code vecino} (misma carpeta, nombres que la
     * marca en texto plano confundía), no se instala en el vecino; en su propia base sí. Se omite si el sistema no
     * admite el nombre (Windows no acepta espacios finales ni saltos de línea).
     */
    private void noSeInstalaEnLaVecina(String propio, String vecino) throws Exception {
        Path dir = Files.createDirectories(carpeta.resolve("vecinas-exactas"));
        Path basePropia;
        try {
            basePropia = dir.resolve(propio);
            Files.createDirectories(Restauracion.carpetaRestauracion(basePropia));
        } catch (java.nio.file.InvalidPathException e) {
            org.junit.jupiter.api.Assumptions.abort("El sistema no admite el nombre «" + propio + "»");
            return;
        }
        Path baseVecina = dir.resolve(vecino);
        Migraciones.aplicar(new ConexionBD(baseVecina));
        Path copia = respaldoManual();
        RestauracionService paraPropia = RestauracionService.sinBase(basePropia);
        paraPropia.confirmarConJefeDeLaCopia(paraPropia.preparar(copia), "Don Beto", CajaPrueba.CONTRASENA_JEFE, null);
        Path ajena = Files.createDirectories(Restauracion.carpetaRestauracion(baseVecina));
        try (Stream<Path> l = Files.list(Restauracion.carpetaRestauracion(basePropia))) {
            for (Path f : l.toList()) {
                Files.copy(f, ajena.resolve(f.getFileName()));
            }
        }

        assertEquals(Restauracion.Estado.FALLIDA, instalar(baseVecina).orElseThrow().estado());
        assertEquals(0, numero(new ConexionBD(baseVecina), "SELECT COUNT(*) FROM tienda"), "La vecina no cambió");
        assertTrue(instalar(basePropia).orElseThrow().instalada(), "En su propia base sí se instala");
    }
}
