package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.BitacoraDAOSQLite;
import com.pos.core.dao.TurnoDAO;
import com.pos.core.datos.CarpetaDatos;
import com.pos.core.datos.InspectorBase;
import com.pos.core.datos.Restauracion;
import com.pos.core.datos.Traslado;
import com.pos.core.db.ConexionBD;
import com.pos.core.db.Migraciones;
import com.pos.core.model.Evento;
import com.pos.core.model.Usuario;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.sqlite.SQLiteConfig;

/**
 * Restaurar un respaldo (1.0.1 · G1c). Pasos:
 * <ol>
 *   <li>{@link #preparar}: el archivo elegido se copia a un temporal privado junto a la base, se verifica, se migra
 *       ahí y se lee lo que el jefe debe ver antes de confirmar. No toca la base vigente.</li>
 *   <li>Confirmar, por una de dos vías: {@link #confirmarComoJefe} (Configuración: el jefe en sesión con su
 *       contraseña, sin turno abierto; antes se respalda la base actual) o {@link #confirmarConJefeDeLaCopia}
 *       (configuración inicial o recuperación: un jefe activo <b>de la copia</b>).</li>
 *   <li>Al confirmar se ajustan en la copia la tienda y los folios, y queda como restauración pendiente
 *       ({@link Restauracion#fijarPendiente}). OKZO se cierra; al abrir, antes de conectar, se instala.</li>
 * </ol>
 * Sirve sin base abierta (recuperación, {@link #sinBase}).
 */
public final class RestauracionService {

    /** Folios por serie: en una computadora nueva los folios pasan al siguiente millón. */
    public static final long FOLIOS_POR_SERIE = 1_000_000;
    /** Primera versión del esquema con identificador de tienda (V9): una copia anterior no lo trae. */
    static final int VERSION_CON_IDENTIFICADOR = 9;
    private static final String ULTIMO_FOLIO = "SELECT COALESCE(MAX(folio), 0) FROM ventas";
    /** Última fecha con actividad en la copia: ventas, devoluciones, inventario, turnos o bitácora (mismo formato). */
    private static final String ULTIMO_MOVIMIENTO = "SELECT MAX(f) FROM ("
            + "SELECT MAX(fecha) AS f FROM bitacora UNION ALL SELECT MAX(COALESCE(cobrada_en, creada_en)) FROM ventas "
            + "UNION ALL SELECT MAX(creada_en) FROM devoluciones UNION ALL SELECT MAX(fecha) FROM movimientos_inventario "
            + "UNION ALL SELECT MAX(COALESCE(cerrado_en, abierto_en)) FROM turnos)";

    /**
     * Lo que se le muestra al jefe antes de confirmar.
     *
     * @param ultimoMovimiento fecha de la última actividad de la copia (texto de SQLite), o null si no tiene
     * @param sinIdentificador la copia es anterior al identificador de tienda (1.0.0): se confirma escribiendo el nombre
     */
    public record Resumen(String tienda, String ultimoMovimiento, long ultimoFolio, boolean turnoAbierto,
                          boolean sinIdentificador) {
    }

    /** Copia verificada y migrada en un temporal privado, lista para confirmar (o descartar). */
    public static final class Preparada {
        private final Path temporal;
        private final Path origen;
        private final Resumen resumen;
        private final String identificador;
        private final long folioMinimo;
        /** Jefes activos de la copia: nombre en minúsculas → hash (solo para autenticar, nunca se muestra). */
        private final Map<String, String> jefes;
        /** Una sola confirmación a la vez. */
        private final AtomicBoolean confirmando = new AtomicBoolean();
        /** Ya se empezó a ajustar (o se descartó): para otro intento hay que preparar de nuevo. */
        private volatile boolean usada;

        private Preparada(Path temporal, Path origen, Resumen resumen, String identificador, long folioMinimo,
                          Map<String, String> jefes) {
            this.temporal = temporal;
            this.origen = origen;
            this.resumen = resumen;
            this.identificador = identificador;
            this.folioMinimo = folioMinimo;
            this.jefes = jefes;
        }

        public Resumen resumen() {
            return resumen;
        }

        /** Nombre del archivo elegido (para mostrarlo). */
        public String archivo() {
            return origen.getFileName().toString();
        }

        /** false si ya no sirve para confirmar (se intentó instalar y falló, o se descartó): hay que elegirla otra vez. */
        public boolean sigueDisponible() {
            return !usada;
        }
    }

    /** Intentos fallidos con un jefe de la copia (en memoria: sobrevive a volver a abrir la pantalla). */
    private record Intentos(int fallos, Instant bloqueadoHasta) {
    }

    private static final Map<String, Intentos> INTENTOS = new HashMap<>();

    /** Lo que se sabe de la base que se reemplaza (tienda configurada). */
    record Vigente(String identificador, String nombre, long ultimoFolio, long folioMinimo) {
    }

    private final Path base;
    private final ConexionBD actual;
    private final Permisos permisos;
    private final AuthService auth;
    private final TurnoDAO turnos;
    private final RespaldoService respaldos;
    private final BitacoraDAO bitacora;

    /**
     * Con la base abierta (Configuración y configuración inicial).
     *
     * @param base ruta de la base vigente: la copia se prepara junto a ella y ahí se instala
     */
    public RestauracionService(ConexionBD actual, Permisos permisos, AuthService auth, TurnoDAO turnos,
                               RespaldoService respaldos, BitacoraDAO bitacora) {
        this.base = actual.archivo();
        this.actual = actual;
        this.permisos = permisos;
        this.auth = auth;
        this.turnos = turnos;
        this.respaldos = respaldos;
        this.bitacora = bitacora;
    }

    private RestauracionService(Path base) {
        this.base = base.toAbsolutePath();
        this.actual = null;
        this.permisos = null;
        this.auth = null;
        this.turnos = null;
        this.respaldos = null;
        this.bitacora = null;
    }

    /** Sin base abierta (recuperación: la base falta o está dañada). Solo admite {@link #confirmarConJefeDeLaCopia}. */
    public static RestauracionService sinBase(Path base) {
        return new RestauracionService(base);
    }

    // ---------- Preparar ----------

    /**
     * Copia el archivo elegido a un temporal privado, lo verifica, lo migra y lee el resumen. No toca la base vigente.
     *
     * @throws ValidacionException si el archivo no es un respaldo de OKZO que se pueda usar (mensaje listo para mostrar)
     */
    public Preparada preparar(Path archivo) {
        int version = Migraciones.versionMasReciente();
        InspectorBase.Info info = InspectorBase.inspeccionarCompleta(archivo);
        if (info.estado() == InspectorBase.Estado.NO_EXISTE) {
            throw new ValidacionException("Ese archivo ya no existe. Elige otro.");
        }
        if (info.estado() == InspectorBase.Estado.BLOQUEADA || info.estado() == InspectorBase.Estado.SIN_ACCESO) {
            throw new ValidacionException("No se pudo leer ese archivo: puede estar abierto en otro programa o sin "
                    + "permiso de lectura.");
        }
        if (info.legible() && info.version() > version) {
            throw new ValidacionException("Ese respaldo es de una versión más nueva de OKZO: instala esa versión para "
                    + "usarlo.");
        }
        if (!info.legible() || info.vacia() || !info.completa() || info.marcada()) {
            throw new ValidacionException("Ese archivo no es un respaldo de OKZO o está dañado.");
        }
        Path temporal;
        try {
            temporal = Restauracion.nuevoTemporal(base);
        } catch (IOException e) {
            e.printStackTrace();
            throw new ValidacionException("No se pudo preparar ese respaldo. Revisa que haya espacio libre en el disco.");
        }
        try {
            CarpetaDatos.crearPrivada(temporal.getParent());
            Traslado.crearArchivoPrivado(temporal);
            copiar(archivo, temporal);
            CarpetaDatos.privado(temporal);
            InspectorBase.Info copia = InspectorBase.inspeccionarCompleta(temporal);
            if (!copia.legible() || !copia.completa() || copia.version() != info.version()) {
                throw new ValidacionException("La copia de ese archivo no pasó la verificación. Elige otro respaldo.");
            }
            ConexionBD bd = new ConexionBD(temporal);
            Migraciones.aplicar(bd);
            Preparada p = leer(bd, temporal, archivo, info.version() < VERSION_CON_IDENTIFICADOR);
            dejarSinDiario(temporal);
            return p;
        } catch (ValidacionException e) {
            borrar(temporal);
            throw e;
        } catch (IOException | SQLException | RuntimeException e) {
            borrar(temporal);
            e.printStackTrace();
            throw new ValidacionException("No se pudo preparar ese respaldo. Revisa que haya espacio libre en el disco "
                    + "y que el archivo sea un respaldo de OKZO.");
        }
    }

    /** Copia consistente del archivo elegido (con su WAL, si lo trae) sin escribir en él. */
    private static void copiar(Path archivo, Path temporal) throws SQLException {
        SQLiteConfig soloLectura = new SQLiteConfig();
        soloLectura.setReadOnly(true);
        soloLectura.setBusyTimeout(5000);
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + archivo.toAbsolutePath(),
                soloLectura.toProperties());
             PreparedStatement ps = c.prepareStatement("VACUUM INTO ?")) {
            ps.setString(1, temporal.toAbsolutePath().toString());
            ps.execute();
        }
    }

    private static Preparada leer(ConexionBD bd, Path temporal, Path origen, boolean sinIdentificador) {
        return bd.usar(c -> {
            String tienda;
            String identificador;
            long minimo;
            try (Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery("SELECT nombre, identificador, folio_minimo FROM tienda WHERE id = 1")) {
                if (!rs.next()) {
                    throw new ValidacionException("Ese respaldo no tiene una tienda configurada: no hay nada que "
                            + "restaurar.");
                }
                tienda = rs.getString(1);
                identificador = rs.getString(2);
                minimo = rs.getLong(3);
            }
            Map<String, String> jefes = new LinkedHashMap<>();
            try (Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery("SELECT nombre, hash_secreto FROM usuarios "
                         + "WHERE rol = 'ADMINISTRADOR' AND activo = 1")) {
                while (rs.next()) {
                    jefes.put(clave(rs.getString(1)), rs.getString(2));
                }
            }
            if (jefes.isEmpty()) {
                throw new ValidacionException("Ese respaldo no tiene un jefe activo: nadie podría entrar con él.");
            }
            Resumen resumen = new Resumen(tienda, texto(c, ULTIMO_MOVIMIENTO), numero(c, ULTIMO_FOLIO),
                    numero(c, "SELECT COUNT(*) FROM turnos WHERE cerrado_en IS NULL") > 0, sinIdentificador);
            return new Preparada(temporal, origen, resumen, identificador, minimo, Map.copyOf(jefes));
        });
    }

    /** Descarta una copia preparada que no se confirmó (Volver, otro archivo). */
    public static void descartar(Preparada p) {
        if (p != null && !p.confirmando.get()) {
            p.usada = true;
            borrar(p.temporal);
        }
    }

    // ---------- Confirmar ----------

    /**
     * Desde Configuración: el jefe en sesión confirma con su contraseña; no puede haber turno abierto. Respalda la
     * base actual antes de dejar la copia pendiente.
     *
     * @param nombreTienda el nombre escrito para confirmar una copia sin identificador (si no hace falta, se ignora)
     * @throws ValidacionException con el motivo (contraseña, turno abierto, otra tienda, nombre)
     */
    public void confirmarComoJefe(Preparada p, String contrasena, String nombreTienda) {
        if (actual == null) {
            throw new IllegalStateException("Sin base abierta solo se confirma con un jefe de la copia");
        }
        tomar(p);
        try {
            Usuario jefe = actual.enLectura(c -> permisos.exigirJefe());
            auth.autenticar(jefe.id(), contrasena); // cuenta intentos y bloquea igual que el login
            if (turnos.abierto().isPresent()) {
                throw new ValidacionException("Hay un turno abierto: haz el corte de caja antes de restaurar.");
            }
            Optional<Vigente> vigente = vigente();
            String identificador = validarTienda(p, vigente, nombreTienda);
            // La base actual queda respaldada antes de reemplazarla (si falla, no se sigue)
            respaldos.antesDeRestaurar();
            String detalle = instalarAlAbrir(p, identificador, vigente, "jefe " + jefe.nombre());
            try {
                bitacora.registrar(jefe.id(), Evento.RESTAURACION, "Preparada: " + detalle + ". OKZO se cierra "
                        + "para instalarla.");
            } catch (RuntimeException e) {
                e.printStackTrace(); // ya quedó pendiente: la constancia también va en la copia y en su registro
            }
        } finally {
            p.confirmando.set(false);
        }
    }

    /**
     * Desde la configuración inicial (computadora nueva) o la recuperación: confirma un jefe activo <b>de la copia</b>.
     * Si hay base abierta, debe ser una tienda sin configurar.
     */
    public void confirmarConJefeDeLaCopia(Preparada p, String nombreJefe, String contrasena, String nombreTienda) {
        tomar(p);
        try {
            if (actual != null && hayTiendaConfigurada()) {
                throw new ValidacionException("Esta tienda ya está configurada: restaura desde Configuración.");
            }
            String clave = clave(nombreJefe == null ? "" : nombreJefe);
            if (clave.isEmpty() || contrasena == null || contrasena.isEmpty()) {
                throw new ValidacionException("Escribe el nombre y la contraseña de un jefe de ese respaldo.");
            }
            autenticarJefeDeLaCopia(p, clave, contrasena);
            String identificador = validarTienda(p, Optional.empty(), nombreTienda);
            instalarAlAbrir(p, identificador, Optional.empty(), "jefe " + nombreJefe.strip() + " (del respaldo)");
        } finally {
            p.confirmando.set(false);
        }
    }

    /** Una sola confirmación a la vez por copia, y solo si sigue disponible. */
    private static void tomar(Preparada p) {
        if (!p.confirmando.compareAndSet(false, true)) {
            throw new ValidacionException("Ya se está restaurando ese respaldo. Espera un momento.");
        }
        if (p.usada) {
            p.confirmando.set(false);
            throw new ValidacionException("Elige el respaldo otra vez para restaurarlo.");
        }
    }

    /**
     * Jefe de la copia: nombre y contraseña (BCrypt) con el mismo bloqueo que el login, {@value AuthService#MAX_INTENTOS}
     * fallos seguidos → {@link AuthService#BLOQUEO}, por tienda de la copia y nombre. Se guarda en memoria: la copia
     * no se modifica antes de confirmar y, sin base, no hay dónde más guardarlo.
     */
    private static void autenticarJefeDeLaCopia(Preparada p, String clave, String contrasena) {
        String cuenta = clave(p.resumen.tienda()) + "|" + clave;
        Instant ahora = Instant.now();
        synchronized (INTENTOS) {
            Intentos previos = INTENTOS.get(cuenta);
            if (previos != null && previos.bloqueadoHasta() != null && ahora.isBefore(previos.bloqueadoHasta())) {
                throw new ValidacionException(mensajeBloqueo(Duration.between(ahora, previos.bloqueadoHasta())));
            }
        }
        // BCrypt fuera del candado (tarda); el conteo se actualiza después
        boolean bien = Secretos.coincide(contrasena, p.jefes.get(clave));
        synchronized (INTENTOS) {
            if (bien) {
                INTENTOS.remove(cuenta);
                return;
            }
            Intentos previos = INTENTOS.get(cuenta);
            int fallos = (previos == null || previos.bloqueadoHasta() != null ? 0 : previos.fallos()) + 1;
            if (fallos >= AuthService.MAX_INTENTOS) {
                INTENTOS.put(cuenta, new Intentos(0, ahora.plus(AuthService.BLOQUEO)));
                throw new ValidacionException(mensajeBloqueo(AuthService.BLOQUEO));
            }
            INTENTOS.put(cuenta, new Intentos(fallos, null));
        }
        throw new ValidacionException("Ese nombre y contraseña no son de un jefe activo de ese respaldo.");
    }

    private static String mensajeBloqueo(Duration restante) {
        return "Demasiados intentos. Espera " + (restante.toMillis() + 999) / 1000 + " segundos.";
    }

    /** Solo pruebas: olvida los intentos fallidos con jefes de copias. */
    static void olvidarIntentos() {
        synchronized (INTENTOS) {
            INTENTOS.clear();
        }
    }

    /**
     * Tienda: con base vigente, una copia de otra tienda se rechaza. Una copia sin identificador (1.0.0) se confirma
     * escribiendo el nombre de <b>esta</b> tienda (la vigente; sin vigente, el de la copia) y recibe el identificador
     * de la vigente (sin vigente, conserva el nuevo). Si los nombres difieren, el mensaje lo dice.
     *
     * @return el identificador que tendrá la base restaurada
     */
    static String validarTienda(Preparada p, Optional<Vigente> vigente, String nombreTienda) {
        Resumen r = p.resumen;
        if (!r.sinIdentificador()) {
            if (vigente.isPresent() && !vigente.get().identificador().equals(p.identificador)) {
                throw new ValidacionException("Ese respaldo es de otra tienda («" + r.tienda() + "»). Solo se puede "
                        + "restaurar un respaldo de esta tienda.");
            }
            return p.identificador;
        }
        String esperado = vigente.map(Vigente::nombre).orElse(r.tienda());
        if (nombreTienda == null || !clave(nombreTienda).equals(clave(esperado))) {
            throw new ValidacionException(textoConfirmarTienda(r.tienda(), vigente.map(Vigente::nombre)));
        }
        return vigente.map(Vigente::identificador).orElse(p.identificador);
    }

    /**
     * Qué escribir para confirmar una copia de la versión anterior: el nombre de esta tienda; si el de la copia es
     * otro, se señala (puede ser un respaldo de antes de cambiarle el nombre, o de otra tienda).
     */
    public static String textoConfirmarTienda(String tiendaDeLaCopia, Optional<String> tiendaActual) {
        if (tiendaActual.isPresent() && !clave(tiendaActual.get()).equals(clave(tiendaDeLaCopia))) {
            return "Este respaldo es de una versión anterior de OKZO y su tienda se llama «" + tiendaDeLaCopia
                    + "», no «" + tiendaActual.get() + "». Si de verdad es de esta tienda (por ejemplo, de antes de "
                    + "cambiarle el nombre), escribe «" + tiendaActual.get() + "» para confirmar.";
        }
        String nombre = tiendaActual.orElse(tiendaDeLaCopia);
        return "Este respaldo es de una versión anterior de OKZO. Para confirmar que es de tu tienda, escribe su "
                + "nombre: «" + nombre + "».";
    }

    /** Nombre de la tienda vigente (Configuración), o vacío sin base o sin tienda. */
    public Optional<String> tiendaActual() {
        return actual == null ? Optional.empty() : vigente().map(Vigente::nombre);
    }

    /**
     * Folios: nunca se repite uno ya entregado. Con base reemplazada, el mínimo es el mayor de los mínimos y de los
     * siguientes folios de ambas. Sin ella (computadora nueva) no se sabe qué folios se dieron después de la copia:
     * pasan a la serie siguiente (último 4521 → 1000001).
     */
    static long folioMinimo(Preparada p, Optional<Vigente> vigente, long reservado) {
        long ultimoCopia = Math.max(p.resumen.ultimoFolio(), p.folioMinimo - 1);
        if (vigente.isPresent()) {
            Vigente v = vigente.get();
            return Math.max(ultimoCopia, Math.max(v.ultimoFolio(), v.folioMinimo() - 1)) + 1;
        }
        // Una serie ya reservada en esta computadora (otra recuperación) cuenta como dada: se pasa a la siguiente
        long ultimo = Math.max(ultimoCopia, reservado - 1);
        return (ultimo / FOLIOS_POR_SERIE + 1) * FOLIOS_POR_SERIE + 1;
    }

    /**
     * Ajusta la copia, reserva sus folios y la deja pendiente. Si algo falla, la copia se descarta (hay que elegirla
     * otra vez) y la base actual no cambia.
     *
     * @return el detalle anotado
     */
    private String instalarAlAbrir(Preparada p, String identificador, Optional<Vigente> vigente, String quien) {
        p.usada = true;
        try {
            long reservado;
            try {
                reservado = Restauracion.folioReservado(base);
            } catch (IOException e) {
                e.printStackTrace();
                throw new ValidacionException("No se pudo leer el registro de folios de OKZO. Pide ayuda a quien "
                        + "instaló OKZO. La base actual no cambió.");
            }
            long minimo = folioMinimo(p, vigente, reservado);
            String detalle = ajustar(p, identificador, minimo, vigente.isEmpty(), quien);
            try {
                Restauracion.reservarFolios(base, identificador, minimo);
                Restauracion.fijarPendiente(p.temporal, base, detalle);
            } catch (IOException e) {
                e.printStackTrace();
                throw new ValidacionException("No se pudo dejar listo el respaldo. Revisa que haya espacio libre en el "
                        + "disco y elige el respaldo otra vez. La base actual no cambió.");
            }
            return detalle;
        } catch (RuntimeException e) {
            borrar(p.temporal);
            throw e;
        }
    }

    /** Escribe en la copia el identificador, el folio mínimo y la constancia; la deja lista para instalar. */
    private static String ajustar(Preparada p, String identificador, long minimo, boolean serieNueva, String quien) {
        String detalle = "respaldo «" + p.archivo() + "» de la tienda «" + p.resumen.tienda() + "», por " + quien
                + "; último folio de la copia " + p.resumen.ultimoFolio() + ", siguiente folio desde " + minimo
                + (serieNueva ? " (serie nueva: computadora sin la base anterior)" : "");
        try {
            ConexionBD bd = new ConexionBD(p.temporal);
            bd.enTransaccion(c -> {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE tienda SET identificador = ?, folio_minimo = ? WHERE id = 1")) {
                    ps.setString(1, identificador);
                    ps.setLong(2, minimo);
                    ps.executeUpdate();
                }
                new BitacoraDAOSQLite(bd).registrar(null, Evento.RESTAURACION, "Restaurado: " + detalle);
                return null;
            });
            dejarSinDiario(p.temporal);
        } catch (SQLException | IOException | RuntimeException e) {
            e.printStackTrace();
            throw new ValidacionException("No se pudo preparar el respaldo para instalarlo. Revisa que haya espacio "
                    + "libre en el disco y elige el respaldo otra vez. La base actual no cambió.");
        }
        return detalle;
    }

    // ---------- Lecturas ----------

    private boolean hayTiendaConfigurada() {
        return actual.enLectura(c -> numero(c, "SELECT COUNT(*) FROM usuarios") > 0
                || numero(c, "SELECT COUNT(*) FROM tienda") > 0);
    }

    private Optional<Vigente> vigente() {
        return actual.enLectura(c -> {
            try (Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery("SELECT identificador, nombre, folio_minimo FROM tienda WHERE id = 1")) {
                if (!rs.next()) {
                    return Optional.<Vigente>empty();
                }
                return Optional.of(new Vigente(rs.getString(1), rs.getString(2), numero(c, ULTIMO_FOLIO),
                        rs.getLong(3)));
            }
        });
    }

    private static long numero(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    private static String texto(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    /** Para comparar nombres como lo hace OKZO: sin espacios de más y sin distinguir mayúsculas. */
    private static String clave(String nombre) {
        return nombre.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /** Deja la copia en un solo archivo (diario DELETE: vacía y quita el WAL) para moverla sin separar nada. */
    private static void dejarSinDiario(Path temporal) throws SQLException, IOException {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + temporal.toAbsolutePath());
             Statement s = c.createStatement()) {
            s.execute("PRAGMA journal_mode=DELETE");
        }
        Files.deleteIfExists(Path.of(temporal + "-shm"));
        CarpetaDatos.sincronizarArchivo(temporal);
    }

    private static void borrar(Path temporal) {
        for (String sufijo : List.of("", "-wal", "-shm", "-journal")) {
            try {
                Files.deleteIfExists(Path.of(temporal + sufijo));
            } catch (IOException ignorada) {
                // un temporal oculto que quede no se usa para nada; se puede borrar a mano
            }
        }
    }
}
