package com.pos.core.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.core.db.BaseAntigua;
import com.pos.core.db.ConexionBD;
import com.pos.core.db.Migraciones;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Arranque de la 1.0.1: cada regla de «Al arrancar» (contexto/05-modulos.md, G1.1), el traslado de la base de la
 * 1.0.0 con sus interrupciones, la base ocupada y la privacidad de los archivos.
 */
class ArranqueTest {

    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-07T18:00:00Z"), ZoneId.of("America/Monterrey"));

    @TempDir
    Path raiz;
    private CarpetaDatos carpeta;
    private Arranque arranque;

    @BeforeEach
    void preparar() {
        carpeta = new CarpetaDatos(raiz.resolve(".okzo"));
        arranque = new Arranque(carpeta, Migraciones.versionMasReciente(), RELOJ);
    }

    // ---------- Apoyo ----------

    private static Connection abrir(Path base) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + base);
    }

    private static boolean tieneTabla(Path base, String tabla) throws SQLException {
        try (Connection c = abrir(base); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = '"
                     + tabla + "'")) {
            return rs.next() && rs.getInt(1) > 0;
        }
    }

    private static String texto(Path base, String sql) throws SQLException {
        try (Connection c = abrir(base); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    private void crearVieja(boolean conTienda) throws Exception {
        Files.createDirectories(carpeta.raiz());
        BaseAntigua.crear(carpeta.vieja(), conTienda);
    }

    /** Copia la base vieja como si el traslado se hubiera interrumpido después de publicarla. */
    private void copiaPublicada(String id) throws Exception {
        Files.createDirectories(carpeta.datos());
        try (Connection c = abrir(carpeta.vieja()); Statement s = c.createStatement()) {
            s.execute("VACUUM INTO '" + carpeta.vigente() + "'");
        }
        try (Connection c = abrir(carpeta.vigente()); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE traslado_origen (id TEXT NOT NULL)");
            s.execute("INSERT INTO traslado_origen VALUES ('" + id + "')");
        }
    }

    private long archivosQueEmpiezanCon(Path dir, String prefijo) throws Exception {
        try (Stream<Path> l = Files.list(dir)) {
            return l.filter(p -> p.getFileName().toString().startsWith(prefijo)).count();
        }
    }

    // ---------- Una sola instancia ----------

    @Test
    void unaSegundaVentanaNoTomaElCandado() throws Exception {
        try (CandadoInstancia primero = CandadoInstancia.tomar(carpeta.candado())) {
            assertNotNull(primero);
            assertNull(CandadoInstancia.tomar(carpeta.candado()));
        }
        try (CandadoInstancia otraVez = CandadoInstancia.tomar(carpeta.candado())) {
            assertNotNull(otraVez, "al cerrar la primera, el candado queda libre");
        }
    }

    // ---------- Regla 4: instalación nueva ----------

    @Test
    void instalacionNuevaCreaLaBaseYUnaMarcaQueLaVersionAnteriorNoPuedeUsar() throws Exception {
        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.LISTA, r.tipo());
        assertEquals(carpeta.vigente(), r.base());
        assertTrue(Files.exists(carpeta.vigente()));
        assertTrue(Files.exists(carpeta.instalada()));
        // La marca: version_esquema en 8 y traslado, sin tablas de operación
        assertEquals("8", texto(carpeta.vieja(), "SELECT MAX(version) FROM version_esquema"));
        assertTrue(tieneTabla(carpeta.vieja(), "traslado"));
        assertFalse(tieneTabla(carpeta.vieja(), "tienda"));
        assertFalse(tieneTabla(carpeta.vieja(), "usuarios"));
    }

    @Test
    void laVersionAnteriorSobreLaMarcaNoMigraYFallaAlLeerLaTienda() throws Exception {
        arranque.preparar();
        // Lo que hace la 1.0.0 al abrir: crea version_esquema si falta, lee la versión y migra lo que falte
        ConexionBD bd = new ConexionBD(carpeta.vieja());
        assertEquals(Integer.valueOf(8), bd.<Integer>usar(c -> {
            c.createStatement().execute("CREATE TABLE IF NOT EXISTS version_esquema (version INTEGER NOT NULL)");
            try (ResultSet rs = c.createStatement().executeQuery("SELECT MAX(version) FROM version_esquema")) {
                rs.next();
                return rs.getInt(1);
            }
        }));
        // …y como no hay migraciones pendientes, su primera consulta falla antes del asistente
        assertThrows(RuntimeException.class, () -> bd.usar(c ->
                c.createStatement().executeQuery("SELECT COUNT(*) FROM usuarios").next()));
    }

    @Test
    void elSegundoArranqueUsaLaMismaBase() throws Exception {
        arranque.preparar();
        Arranque.Resultado r = arranque.preparar();
        assertEquals(Arranque.Tipo.LISTA, r.tipo());
        assertFalse(r.otraBaseAnterior());
    }

    // ---------- Regla 3: primer traslado ----------

    @Test
    void primerTrasladoLlevaLosDatosYDejaMarcadaLaBaseVieja() throws Exception {
        crearVieja(true);

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.LISTA, r.tipo());
        assertEquals("Abarrotes Lupita", texto(carpeta.vigente(), "SELECT nombre FROM tienda"));
        assertNotNull(texto(carpeta.vigente(), "SELECT id FROM traslado_origen"));
        // La vieja conserva los datos, renombrados, y la marca con el mismo identificador
        assertTrue(tieneTabla(carpeta.vieja(), "traslado"));
        assertFalse(tieneTabla(carpeta.vieja(), "tienda"));
        assertEquals("Abarrotes Lupita", texto(carpeta.vieja(), "SELECT nombre FROM tienda_trasladada"));
        assertEquals(texto(carpeta.vigente(), "SELECT id FROM traslado_origen"),
                texto(carpeta.vieja(), "SELECT id FROM traslado"));
        assertFalse(Files.exists(carpeta.enCurso()));
        assertFalse(Files.exists(carpeta.temporalTraslado()));
        assertTrue(Files.exists(carpeta.instalada()));
        // La base trasladada abre por la ruta normal y migra
        Migraciones.aplicar(new ConexionBD(carpeta.vigente()));
    }

    @Test
    void conLaBaseViejaAbiertaEnOtraVentanaNoSeTocaNada() throws Exception {
        crearVieja(true);
        // Una conexión en WAL abierta (otra ventana de la 1.0.0) impide cambiar el diario
        try (Connection otra = abrir(carpeta.vieja()); Statement s = otra.createStatement()) {
            s.executeQuery("SELECT COUNT(*) FROM tienda").close();

            Arranque.Resultado r = arranque.preparar();

            assertEquals(Arranque.Tipo.OCUPADA, r.tipo());
        }
        assertFalse(Files.exists(carpeta.vigente()));
        assertFalse(tieneTabla(carpeta.vieja(), "traslado"));
        assertTrue(tieneTabla(carpeta.vieja(), "tienda"));
    }

    @Test
    void mientrasSeTrasladaOtraVentanaNoPuedeAbrirLaBaseVieja() throws Exception {
        crearVieja(true);
        try (Connection exclusiva = Traslado.abrirExclusiva(carpeta.vieja())) {
            // Lo que hace la 1.0.0 al abrir: conexión con WAL y espera corta
            org.sqlite.SQLiteConfig config = new org.sqlite.SQLiteConfig();
            config.setJournalMode(org.sqlite.SQLiteConfig.JournalMode.WAL);
            config.setBusyTimeout(200);
            assertThrows(SQLException.class, () -> {
                try (Connection otra = DriverManager.getConnection("jdbc:sqlite:" + carpeta.vieja(),
                        config.toProperties()); Statement s = otra.createStatement()) {
                    s.executeQuery("SELECT COUNT(*) FROM tienda").next();
                }
            });
        }
    }

    // ---------- Regla 1: traslado interrumpido ----------

    @Test
    void interrumpidoAntesDeLaMarcaApartaLaCopiaYRepite() throws Exception {
        crearVieja(true);
        copiaPublicada("intento-1");
        Files.writeString(carpeta.enCurso(), "intento-1");

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.LISTA, r.tipo());
        assertEquals(1, archivosQueEmpiezanCon(carpeta.datos(), "okzo-traslado-incompleto-"));
        String idNuevo = texto(carpeta.vigente(), "SELECT id FROM traslado_origen");
        assertFalse("intento-1".equals(idNuevo));
        assertEquals(idNuevo, texto(carpeta.vieja(), "SELECT id FROM traslado"));
        assertFalse(Files.exists(carpeta.enCurso()));
    }

    @Test
    void interrumpidoAntesDePublicarConservaElTemporalYRepite() throws Exception {
        crearVieja(true);
        Files.createDirectories(carpeta.datos());
        Files.writeString(carpeta.enCurso(), "intento-1");
        Files.writeString(carpeta.temporalTraslado(), "copia a medias");

        assertEquals(Arranque.Tipo.LISTA, arranque.preparar().tipo());
        assertEquals(1, archivosQueEmpiezanCon(carpeta.datos(), "okzo-traslado-incompleto-"));
        assertEquals("Abarrotes Lupita", texto(carpeta.vigente(), "SELECT nombre FROM tienda"));
    }

    @Test
    void interrumpidoAntesDeEscribirEnCursoSeRepiteComoPrimerTraslado() throws Exception {
        crearVieja(true);
        Files.createDirectories(carpeta.datos()); // solo alcanzó a crear la carpeta

        assertEquals(Arranque.Tipo.LISTA, arranque.preparar().tipo());
        assertEquals("Abarrotes Lupita", texto(carpeta.vigente(), "SELECT nombre FROM tienda"));
    }

    @Test
    void interrumpidoDespuesDeLaMarcaSoloTermina() throws Exception {
        crearVieja(true);
        arranque.preparar();
        String id = texto(carpeta.vieja(), "SELECT id FROM traslado");
        Files.writeString(carpeta.enCurso(), id); // como si no hubiera alcanzado a borrarlo

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.LISTA, r.tipo());
        assertFalse(Files.exists(carpeta.enCurso()));
        assertEquals(id, texto(carpeta.vigente(), "SELECT id FROM traslado_origen"));
    }

    @Test
    void marcaSinBaseNuevaYConEvidenciaDeshaceYRepite() throws Exception {
        crearVieja(true);
        arranque.preparar();
        String id = texto(carpeta.vieja(), "SELECT id FROM traslado");
        Files.delete(carpeta.vigente()); // la copia no llegó al disco
        Files.delete(carpeta.instalada());
        Files.writeString(carpeta.enCurso(), id);

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.LISTA, r.tipo());
        assertEquals("Abarrotes Lupita", texto(carpeta.vigente(), "SELECT nombre FROM tienda"));
        assertTrue(tieneTabla(carpeta.vieja(), "tienda_trasladada"));
    }

    @Test
    void enCursoConUnaBaseNuevaDeOtroTrasladoPideRecuperacionSinTocarNada() throws Exception {
        crearVieja(true);
        copiaPublicada("otro");
        Files.writeString(carpeta.enCurso(), "intento-1");

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.RECUPERACION, r.tipo());
        assertEquals(Arranque.Motivo.TRASLADO_INCONSISTENTE, r.motivo());
        assertEquals("otro", texto(carpeta.vigente(), "SELECT id FROM traslado_origen"));
        assertFalse(tieneTabla(carpeta.vieja(), "traslado"));
    }

    // ---------- Regla 2: base vigente ----------

    @Test
    void unaBaseSinJefeCreadaDespuesPorLaVersionAnteriorSeMarca() throws Exception {
        arranque.preparar();
        Files.delete(carpeta.vieja());
        BaseAntigua.crear(carpeta.vieja(), false); // el portable abrió y creó su esquema

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.LISTA, r.tipo());
        assertFalse(r.otraBaseAnterior());
        assertTrue(tieneTabla(carpeta.vieja(), "traslado"));
        assertFalse(tieneTabla(carpeta.vieja(), "usuarios"));
    }

    @Test
    void unaBaseConDatosDeLaVersionAnteriorNoSeTocaYSeAvisaUnaVez() throws Exception {
        arranque.preparar();
        Files.delete(carpeta.vieja());
        BaseAntigua.crear(carpeta.vieja(), true);

        assertTrue(arranque.preparar().otraBaseAnterior());
        assertTrue(arranque.preparar().otraBaseAnterior());

        assertTrue(tieneTabla(carpeta.vieja(), "tienda"));
        assertFalse(tieneTabla(carpeta.vieja(), "traslado"));
        long lineas = Files.readAllLines(carpeta.registroRestauraciones(), StandardCharsets.UTF_8).stream()
                .filter(l -> l.contains("otra base")).count();
        assertEquals(1, lineas);
    }

    @Test
    void unaBaseDeUnaVersionMasNuevaNoSeAbre() throws Exception {
        arranque.preparar();
        try (Connection c = abrir(carpeta.vigente()); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE version_esquema (version INTEGER NOT NULL)");
            s.execute("INSERT INTO version_esquema VALUES (" + (Migraciones.versionMasReciente() + 1) + ")");
        }
        assertEquals(Arranque.Tipo.VERSION_NUEVA, arranque.preparar().tipo());
    }

    @Test
    void unaBaseDanadaPideRecuperacion() throws Exception {
        arranque.preparar();
        Files.writeString(carpeta.vigente(), "esto no es una base de datos de sqlite, solo texto suelto");

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.RECUPERACION, r.tipo());
        assertEquals(Arranque.Motivo.DANADA, r.motivo());
    }

    // ---------- Regla 5: recuperación ----------

    @Test
    void siFaltaLaBaseYLaComputadoraYaUsabaOkzoNoSeCreaUnaTiendaVacia() throws Exception {
        crearVieja(true);
        arranque.preparar();
        Files.delete(carpeta.vigente());

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.RECUPERACION, r.tipo());
        assertEquals(Arranque.Motivo.FALTA_BASE, r.motivo());
        assertFalse(Files.exists(carpeta.vigente()));
        assertTrue(tieneTabla(carpeta.vieja(), "tienda_trasladada"), "no vuelve sola a la base vieja");
    }

    @Test
    void conRastroUnaBaseViejaSinMarcaNoSeTraslada() throws Exception {
        arranque.preparar();
        Files.delete(carpeta.vigente());
        Files.delete(carpeta.vieja());
        BaseAntigua.crear(carpeta.vieja(), false); // portable abierto después

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.RECUPERACION, r.tipo());
        assertFalse(Files.exists(carpeta.vigente()));
    }

    @Test
    void sinVigenteYConRespaldosAutomaticosTambienEsRecuperacion() throws Exception {
        Files.createDirectories(carpeta.respaldos());
        Files.writeString(carpeta.respaldos().resolve("okzo-2026-12-01.db"), "x");

        assertEquals(Arranque.Tipo.RECUPERACION, arranque.preparar().tipo());
    }

    @Test
    void empezarDeCeroApartaLaBaseYDejaUnaVacia() throws Exception {
        arranque.preparar();
        Files.writeString(carpeta.vigente(), "dañada");

        Arranque.Resultado r = arranque.empezarDeCero();

        assertEquals(Arranque.Tipo.LISTA, r.tipo());
        assertEquals(1, archivosQueEmpiezanCon(carpeta.datos(), "okzo-apartada-"));
        assertEquals(0, Files.size(carpeta.vigente()));
        assertTrue(Files.exists(carpeta.registroRestauraciones()));
    }

    // ---------- Ruta de pruebas y privacidad ----------

    @Test
    void rutaPersonalizadaSoloRevisaVersionYLectura() throws Exception {
        Path base = raiz.resolve("otra.db");
        assertEquals(Arranque.Tipo.LISTA, Arranque.paraRuta(base, 8).tipo());
        Files.writeString(base, "no es una base de datos, es texto plano de prueba");
        assertEquals(Arranque.Tipo.RECUPERACION, Arranque.paraRuta(base, 8).tipo());
    }

    @Test
    void losArchivosQuedanSoloParaElUsuario() throws Exception {
        crearVieja(true);
        arranque.preparar();
        if (!CarpetaDatos.admitePermisosPrivados(carpeta.raiz())) {
            return; // Windows: la carpeta del usuario ya es privada
        }
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(carpeta.raiz())));
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(carpeta.datos())));
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(carpeta.vigente())));
    }

    // ---------- Casos borde (revisión G1a) ----------

    /** Simula que la base ya se abrió por la ruta normal (migraciones aplicadas). */
    private void abrirComoLaApp() throws Exception {
        Migraciones.aplicar(new ConexionBD(carpeta.vigente()));
        arranque.baseAbierta();
    }

    @Test
    void unaBaseQueQuedoEnCeroBytesDespuesDeUsarseNoSeAcepta() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Files.write(carpeta.vigente(), new byte[0]); // truncada

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.RECUPERACION, r.tipo());
        assertEquals(Arranque.Motivo.DANADA, r.motivo());
    }

    @Test
    void unaBaseVaciaRecienCreadaSiSeAceptaHastaQueSeAbre() throws Exception {
        arranque.preparar();
        assertTrue(Files.exists(carpeta.baseNueva()));
        assertEquals(Arranque.Tipo.LISTA, arranque.preparar().tipo(), "se cerró antes de migrar: sigue siendo nueva");
        abrirComoLaApp();
        assertFalse(Files.exists(carpeta.baseNueva()));
    }

    @Test
    void unaBaseSinLasTablasDeSuVersionNoSeAcepta() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        try (Connection c = abrir(carpeta.vigente()); Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys = OFF");
            s.execute("DROP TABLE ventas");
        }
        assertEquals(Arranque.Motivo.DANADA, arranque.preparar().motivo());
    }

    @Test
    void conTrasladoEnCursoUnaBaseMasNuevaSeAvisaSinTocarArchivos() throws Exception {
        crearVieja(true);
        copiaPublicada("intento-1");
        try (Connection c = abrir(carpeta.vigente()); Statement s = c.createStatement()) {
            s.execute("UPDATE version_esquema SET version = " + (Migraciones.versionMasReciente() + 1));
        }
        Files.writeString(carpeta.enCurso(), "intento-1");

        assertEquals(Arranque.Tipo.VERSION_NUEVA, arranque.preparar().tipo());
        assertTrue(Files.exists(carpeta.enCurso()));
        assertEquals("intento-1", texto(carpeta.vigente(), "SELECT id FROM traslado_origen"));
        assertEquals(0, archivosQueEmpiezanCon(carpeta.datos(), "okzo-traslado-incompleto-"));
    }

    @Test
    void unTemporalCompletoDeUnIntentoAnteriorSeApartaNoSeBorra() throws Exception {
        crearVieja(true);
        Files.createDirectories(carpeta.datos());
        try (Connection c = abrir(carpeta.vieja()); Statement s = c.createStatement()) {
            s.execute("VACUUM INTO '" + carpeta.temporalTraslado() + "'");
        }
        Files.writeString(carpeta.enCurso(), "intento-1");

        assertEquals(Arranque.Tipo.LISTA, arranque.preparar().tipo());
        assertEquals(1, archivosQueEmpiezanCon(carpeta.datos(), "okzo-traslado-incompleto-"));
    }

    @Test
    void enCursoVacioEsEvidenciaInsuficiente() throws Exception {
        crearVieja(true);
        Files.createDirectories(carpeta.datos());
        Files.writeString(carpeta.enCurso(), "");

        assertEquals(Arranque.Motivo.TRASLADO_INCONSISTENTE, arranque.preparar().motivo());
        assertFalse(Files.exists(carpeta.vigente()));
        assertFalse(tieneTabla(carpeta.vieja(), "traslado"));
    }

    @Test
    void conElBloqueoUnaBaseQueYaTieneJefeNoSeMarca() throws Exception {
        Files.createDirectories(carpeta.raiz());
        BaseAntigua.crear(carpeta.vieja(), true);

        assertFalse(new Traslado(carpeta, RELOJ).marcarSinCopia());
        assertFalse(tieneTabla(carpeta.vieja(), "traslado"));
    }

    @Test
    void marcarUnaBaseDeCeroBytesTambienLeDaLaVersionDeLaVersionAnterior() throws Exception {
        arranque.preparar();
        Files.delete(carpeta.vieja());
        Files.write(carpeta.vieja(), new byte[0]);

        arranque.preparar();

        assertTrue(tieneTabla(carpeta.vieja(), "traslado"));
        assertEquals("8", texto(carpeta.vieja(), "SELECT MAX(version) FROM version_esquema"));
    }

    /** Escribe un registro de apartado como lo deja {@code Traslado.apartar}. */
    private void registroApartado(String fase, Path destino, long tamanoWal) throws Exception {
        Files.writeString(carpeta.apartadoEnCurso(), "okzo.db\n" + destino.getFileName() + "\n" + fase + "\n"
                + Files.size(carpeta.vigente()) + "\n" + tamanoWal);
    }

    @Test
    void unApartadoInterrumpidoBorrandoTerminaDeBorrarElOriginal() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Path destino = Files.createDirectory(carpeta.datos().resolve("okzo-apartada-2026-12-07_10-00-00"));
        Files.writeString(carpeta.vigente().resolveSibling("okzo.db-wal"), "wal original");
        Files.copy(carpeta.vigente(), destino.resolve("okzo.db"));
        Files.writeString(destino.resolve("okzo.db-wal"), "wal original");
        registroApartado("borrando", destino, 12);

        arranque.preparar();

        assertFalse(Files.exists(carpeta.vigente()));
        assertFalse(Files.exists(carpeta.vigente().resolveSibling("okzo.db-wal")));
        assertTrue(Files.exists(destino.resolve("okzo.db")));
        assertTrue(Files.exists(destino.resolve("okzo.db-wal")));
        assertFalse(Files.exists(carpeta.apartadoEnCurso()));
    }

    @Test
    void borrandoConLaCopiaSinSuWalNoBorraElOriginal() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Path destino = Files.createDirectory(carpeta.datos().resolve("okzo-apartada-2026-12-07_10-00-00"));
        Files.writeString(carpeta.vigente().resolveSibling("okzo.db-wal"), "wal original");
        Files.copy(carpeta.vigente(), destino.resolve("okzo.db")); // la base sí, el WAL no
        registroApartado("borrando", destino, 12);

        assertThrows(java.io.IOException.class, () -> arranque.preparar());
        assertTrue(Files.exists(carpeta.vigente()));
        assertEquals("wal original", Files.readString(carpeta.vigente().resolveSibling("okzo.db-wal")));
        assertTrue(Files.exists(carpeta.apartadoEnCurso()));
    }

    @Test
    void borrandoSinLaCopiaNoBorraElOriginalNiSuWal() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Files.writeString(carpeta.vigente().resolveSibling("okzo.db-wal"), "wal original");
        registroApartado("borrando", carpeta.datos().resolve("okzo-apartada-2026-12-07_10-00-00"), 12);

        assertThrows(java.io.IOException.class, () -> arranque.preparar());
        assertTrue(Files.exists(carpeta.vigente()));
        assertTrue(Files.exists(carpeta.vigente().resolveSibling("okzo.db-wal")));
        assertTrue(Files.exists(carpeta.apartadoEnCurso()));
    }

    @Test
    void borrandoConTamanoDeBaseNegativoNoBorraNada() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Files.writeString(carpeta.vigente().resolveSibling("okzo.db-wal"), "wal original");
        Files.writeString(carpeta.apartadoEnCurso(),
                "okzo.db\nokzo-apartada-2026-12-07_10-00-00\nborrando\n-1\n-1");

        assertThrows(java.io.IOException.class, () -> arranque.preparar());
        assertTrue(Files.exists(carpeta.vigente()));
        assertTrue(Files.exists(carpeta.vigente().resolveSibling("okzo.db-wal")));
        assertTrue(Files.exists(carpeta.apartadoEnCurso()));
    }

    @Test
    void copiandoConDestinoEnLaPropiaCarpetaNoBorraElOriginal() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Files.writeString(carpeta.vigente().resolveSibling("okzo.db-wal"), "wal original");
        long tamano = Files.size(carpeta.vigente());
        for (String destino : new String[] {".", "okzo.db"}) {
            Files.writeString(carpeta.apartadoEnCurso(), "okzo.db\n" + destino + "\ncopiando\n" + tamano + "\n12");

            assertThrows(java.io.IOException.class, () -> arranque.preparar(), destino);
            assertTrue(Files.exists(carpeta.vigente()), destino);
            assertTrue(Files.exists(carpeta.vigente().resolveSibling("okzo.db-wal")), destino);
        }
    }

    @Test
    void copiandoConDestinoEnlazadoNoBorraLoQueApunta() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Path otra = Files.createDirectory(raiz.resolve("otra"));
        Files.writeString(otra.resolve("okzo.db"), "de alguien más");
        Path enlace = carpeta.datos().resolve("okzo-apartada-2026-12-07_10-00-00");
        Files.createSymbolicLink(enlace, otra);
        registroApartado("copiando", enlace, -1);

        assertThrows(java.io.IOException.class, () -> arranque.preparar());
        assertTrue(Files.exists(otra.resolve("okzo.db")));
        assertTrue(Files.exists(carpeta.apartadoEnCurso()));
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledOnOs(org.junit.jupiter.api.condition.OS.WINDOWS)
    void copiandoConDestinoEnUnionDeNtfsNoBorraElOriginal() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Files.writeString(carpeta.vigente().resolveSibling("okzo.db-wal"), "wal original");
        Path union = carpeta.datos().resolve("okzo-apartada-2026-12-07_10-00-00");
        // Unión de NTFS que apunta a la propia carpeta de datos (Java puede verla como directorio)
        Process mklink = new ProcessBuilder("cmd", "/c", "mklink", "/J", union.toString(), carpeta.datos().toString())
                .redirectErrorStream(true).start();
        assertEquals(0, mklink.waitFor());
        registroApartado("copiando", union, 12);

        assertThrows(java.io.IOException.class, () -> arranque.preparar());
        assertTrue(Files.exists(carpeta.vigente()));
        assertTrue(Files.exists(carpeta.vigente().resolveSibling("okzo.db-wal")));
    }

    @Test
    void unApartadoInterrumpidoCopiandoDescartaLaCopiaYDejaElOriginalIntacto() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Path destino = Files.createDirectory(carpeta.datos().resolve("okzo-apartada-2026-12-07_10-00-00"));
        Files.writeString(destino.resolve("okzo.db"), "copia a medias");
        registroApartado("copiando", destino, -1);

        assertEquals(Arranque.Tipo.LISTA, arranque.preparar().tipo());
        assertFalse(Files.exists(destino));
        assertTrue(Files.exists(carpeta.vigente()));
        assertFalse(Files.exists(carpeta.apartadoEnCurso()));
    }

    @Test
    void copiandoNoBorraUnArchivoAjenoDentroDeLaCarpeta() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Path destino = Files.createDirectory(carpeta.datos().resolve("okzo-apartada-2026-12-07_10-00-00"));
        Files.writeString(destino.resolve("notas.txt"), "de alguien más");
        registroApartado("copiando", destino, -1);

        assertThrows(java.io.IOException.class, () -> arranque.preparar());
        assertTrue(Files.exists(destino.resolve("notas.txt")));
    }

    @Test
    void unApartadoCopiandoNoTocaUnaBaseDeUnaVersionMasNueva() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        try (Connection c = abrir(carpeta.vigente()); Statement s = c.createStatement()) {
            s.execute("UPDATE version_esquema SET version = " + (Migraciones.versionMasReciente() + 1));
        }
        registroApartado("copiando", Files.createDirectory(carpeta.datos().resolve("okzo-apartada-2026-12-07_10-00-00")), -1);

        assertEquals(Arranque.Tipo.VERSION_NUEVA, arranque.preparar().tipo());
        assertTrue(Files.exists(carpeta.vigente()));
    }

    @Test
    void apartarCopiaBaseYWalAntesDeBorrar() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Files.writeString(carpeta.vigente().resolveSibling("okzo.db-wal"), "wal original");

        Path destino = new Traslado(carpeta, RELOJ).apartar(carpeta.vigente(), "okzo-apartada");

        assertTrue(Files.isDirectory(destino));
        assertTrue(Files.exists(destino.resolve("okzo.db")));
        assertEquals("wal original", Files.readString(destino.resolve("okzo.db-wal")));
        assertFalse(Files.exists(carpeta.vigente()));
        assertFalse(Files.exists(carpeta.apartadoEnCurso()));
    }

    @Test
    void unRegistroDeApartadoIlegibleNoSeBorra() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        Files.writeString(carpeta.apartadoEnCurso(), "../fuera");

        assertThrows(java.io.IOException.class, () -> arranque.preparar());
        assertTrue(Files.exists(carpeta.apartadoEnCurso()));
    }

    @Test
    void unaBaseViejaMarcadaPuestaComoVigenteNoSeAbre() throws Exception {
        crearVieja(true);
        arranque.preparar();
        Files.copy(carpeta.vieja(), carpeta.vigente(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.RECUPERACION, r.tipo());
        assertEquals(Arranque.Motivo.DANADA, r.motivo());
    }

    /** Temporal completo del traslado «intento-1» (como si se hubiera interrumpido antes de publicarlo). */
    private void temporalDelIntento(String id) throws Exception {
        Files.createDirectories(carpeta.datos());
        try (Connection c = abrir(carpeta.vieja()); Statement s = c.createStatement()) {
            s.execute("VACUUM INTO '" + carpeta.temporalTraslado() + "'");
        }
        try (Connection c = abrir(carpeta.temporalTraslado()); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE traslado_origen (id TEXT NOT NULL)");
            s.execute("INSERT INTO traslado_origen VALUES ('" + id + "')");
        }
    }

    @Test
    void elTemporalDelMismoTrasladoSeApartaAntesDeCambiarElIdentificador() throws Exception {
        crearVieja(true);
        temporalDelIntento("intento-1");
        Files.writeString(carpeta.enCurso(), "intento-1");

        assertEquals(Arranque.Tipo.LISTA, arranque.preparar().tipo());
        assertEquals(1, archivosQueEmpiezanCon(carpeta.datos(), "okzo-traslado-incompleto-"));
        assertEquals("intento-1", texto(carpeta.datos().resolve(nombreDe("okzo-traslado-incompleto-"))
                .resolve("okzo.db.traslado-tmp"), "SELECT id FROM traslado_origen"));
    }

    @Test
    void unTemporalBloqueadoNoSeAparta() throws Exception {
        crearVieja(true);
        temporalDelIntento("intento-1");
        Files.writeString(carpeta.enCurso(), "intento-1");

        try (Connection exclusiva = Traslado.abrirExclusiva(carpeta.temporalTraslado())) {
            assertEquals(Arranque.Tipo.OCUPADA, arranque.preparar().tipo());
        }
        assertTrue(Files.exists(carpeta.temporalTraslado()));
        assertEquals("intento-1", Files.readString(carpeta.enCurso()));
        assertEquals(0, archivosQueEmpiezanCon(carpeta.datos(), "okzo-traslado-incompleto-"));
    }

    private String nombreDe(String prefijo) throws Exception {
        try (Stream<Path> l = Files.list(carpeta.datos())) {
            return l.map(p -> p.getFileName().toString()).filter(n -> n.startsWith(prefijo)).findFirst().orElseThrow();
        }
    }

    @Test
    void lasTablasEsperadasCoincidenConUnaBaseRecienMigrada() throws Exception {
        Path base = raiz.resolve("migrada.db");
        Migraciones.aplicar(new ConexionBD(base));
        java.util.Set<String> reales = new java.util.TreeSet<>();
        try (Connection c = abrir(base); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table' "
                     + "AND name NOT LIKE 'sqlite_%' AND name <> 'version_esquema'")) {
            while (rs.next()) {
                reales.add(rs.getString(1).toLowerCase());
            }
        }
        assertEquals(reales, new java.util.TreeSet<>(Migraciones.tablasEsperadas(Migraciones.versionMasReciente())));
        assertFalse(Migraciones.tablasEsperadas(1).contains("ventas"));
    }

    @Test
    void unaBaseSinPagosNoSeAceptaNiSeTraslada() throws Exception {
        crearVieja(true);
        try (Connection c = abrir(carpeta.vieja()); Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys = OFF");
            s.execute("DROP TABLE pagos");
        }
        Arranque.Resultado r = arranque.preparar();

        assertEquals(Arranque.Tipo.RECUPERACION, r.tipo());
        assertFalse(Files.exists(carpeta.vigente()));
        assertFalse(tieneTabla(carpeta.vieja(), "traslado"));
    }

    @Test
    void unTemporalCompletoDeOtroTrasladoPideRecuperacion() throws Exception {
        crearVieja(true);
        Files.createDirectories(carpeta.datos());
        try (Connection c = abrir(carpeta.vieja()); Statement s = c.createStatement()) {
            s.execute("VACUUM INTO '" + carpeta.temporalTraslado() + "'");
        }
        try (Connection c = abrir(carpeta.temporalTraslado()); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE traslado_origen (id TEXT NOT NULL)");
            s.execute("INSERT INTO traslado_origen VALUES ('otro')");
        }
        Files.writeString(carpeta.enCurso(), "intento-1");

        assertEquals(Arranque.Motivo.TRASLADO_INCONSISTENTE, arranque.preparar().motivo());
        assertTrue(Files.exists(carpeta.temporalTraslado()));
        assertEquals("intento-1", Files.readString(carpeta.enCurso()));
    }

    @Test
    void unaViejaSinAccesoNoDetieneUnaVigenteSana() throws Exception {
        crearVieja(true);
        arranque.preparar();
        if (!CarpetaDatos.admitePermisosPrivados(carpeta.raiz()) || "root".equals(System.getProperty("user.name"))) {
            return;
        }
        Files.setPosixFilePermissions(carpeta.vieja(), PosixFilePermissions.fromString("---------"));
        try {
            assertEquals(Arranque.Tipo.LISTA, arranque.preparar().tipo());
        } finally {
            Files.setPosixFilePermissions(carpeta.vieja(), PosixFilePermissions.fromString("rw-------"));
        }
    }

    @Test
    void unaBaseBloqueadaPorOtraVentanaEsOcupadaNoDanada() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        try (Connection exclusiva = Traslado.abrirExclusiva(carpeta.vigente())) {
            assertEquals(Arranque.Tipo.OCUPADA, arranque.preparar().tipo());
        }
    }

    @Test
    void sinPermisoDeLecturaSeAvisaEnLugarDeOfrecerEmpezarDeCero() throws Exception {
        arranque.preparar();
        abrirComoLaApp();
        if (!CarpetaDatos.admitePermisosPrivados(carpeta.raiz()) || "root".equals(System.getProperty("user.name"))) {
            return; // sin permisos POSIX (o como root) no se puede quitar la lectura
        }
        Files.setPosixFilePermissions(carpeta.vigente(), PosixFilePermissions.fromString("---------"));
        try {
            assertEquals(Arranque.Tipo.SIN_ACCESO, arranque.preparar().tipo());
        } finally {
            Files.setPosixFilePermissions(carpeta.vigente(), PosixFilePermissions.fromString("rw-------"));
        }
    }
}
