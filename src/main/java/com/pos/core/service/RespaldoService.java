package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.datos.CarpetaDatos;
import com.pos.core.datos.InspectorBase;
import com.pos.core.db.ConexionBD;
import com.pos.core.db.Migraciones;
import com.pos.core.model.Evento;
import com.pos.core.model.Usuario;
import com.pos.core.session.Sesion;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SequencedSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.sqlite.SQLiteConfig;

/**
 * Respaldos de la base (G1.4). Cada copia se hace con {@code VACUUM INTO} a un temporal en la carpeta destino (creado
 * vacío y privado antes de escribir), se verifica ({@code integrity_check}, todas las tablas de su versión y la versión
 * esperada) y solo entonces se publica con su nombre final, <b>sin sobrescribir nunca otro archivo</b>. Si algo falla
 * (incluida la sincronización final), no queda nada con el nombre final y no cuenta para la rotación.
 *
 * <ul>
 *   <li><b>Automáticos</b> en la carpeta de respaldos: antes de aplicar migraciones pendientes
 *       ({@link #antesDeActualizar}) y después de cada corte ({@link #trasCorte}). De los de corte se conservan los
 *       {@value #AUTOMATICOS_QUE_SE_CONSERVAN} más recientes (la rotación corre solo tras publicar uno correcto); los
 *       de antes de actualizar no rotan.</li>
 *   <li><b>Manual</b> (solo jefe, {@link #respaldarAhora}): a la carpeta de respaldos o a la que elija (memoria USB).
 *       Si el destino no guarda archivos privados, antes de escribir se pide confirmar. Se publica solo si la sesión
 *       que lo pidió sigue abierta.</li>
 * </ul>
 */
public class RespaldoService {

    public static final int AUTOMATICOS_QUE_SE_CONSERVAN = 30;

    /** Por qué se hizo la copia (va en el nombre del archivo). */
    public enum Tipo {
        ANTES_DE_ACTUALIZAR("antes-de-actualizar", true),
        CORTE("corte", true),
        MANUAL("manual", false),
        /** La base que se iba a reemplazar al restaurar otra: no rota (es la única copia de esos datos). */
        ANTES_DE_RESTAURAR("antes-de-restaurar", false);

        private final String sufijo;
        private final boolean automatico;

        Tipo(String sufijo, boolean automatico) {
            this.sufijo = sufijo;
            this.automatico = automatico;
        }

        public boolean automatico() {
            return automatico;
        }

        static Optional<Tipo> deSufijo(String sufijo) {
            for (Tipo t : values()) {
                if (t.sufijo.equals(sufijo)) {
                    return Optional.of(t);
                }
            }
            return Optional.empty();
        }
    }

    /**
     * Un respaldo publicado.
     *
     * @param hastaRegistro el registro de bitácora más reciente que contiene la copia (0 si no se sabe): así se sabe
     *                      qué cortes cubre
     */
    public record Respaldo(Path archivo, LocalDateTime fecha, Tipo tipo, long hastaRegistro) {
    }

    /**
     * Resultado de un respaldo guardado.
     *
     * @param constanciaCompleta false si el archivo quedó guardado pero no se pudo anotar en la bitácora: no cuenta
     *                           como confirmado (ni para el corte ni para la rotación)
     */
    public record Guardado(Respaldo respaldo, boolean constanciaCompleta) {
    }

    /**
     * El último respaldo correcto (confirmado en la bitácora).
     *
     * @param donde descripción corta para el jefe, p. ej. «manual, en /media/usb»
     */
    public record Ultimo(LocalDateTime fecha, String donde) {
    }

    /** No se pudo crear o verificar la copia. El mensaje se puede mostrar tal cual. */
    public static class RespaldoFallidoException extends RuntimeException {
        public RespaldoFallidoException(String mensaje, Throwable causa) {
            super(mensaje, causa);
        }
    }

    /** El destino elegido no guarda archivos privados (p. ej. memoria USB): hay que confirmar antes de escribir. */
    public static class DestinoNoPrivadoException extends RuntimeException {
        public DestinoNoPrivadoException() {
            super("Esa carpeta no protege el archivo: cualquiera con acceso a ella (o a la memoria USB) podría copiarlo.");
        }
    }

    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final DateTimeFormatter FECHA_BITACORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** {@code okzo-respaldo-<fecha>[-n]-<tipo>.db} */
    private static final Pattern NOMBRE = Pattern.compile(
            "okzo-respaldo-(\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2})(?:-(\\d+))?-([a-z-]+)\\.db");
    private static final String PREFIJO_TEMPORAL = ".okzo-respaldo-";
    /** Un temporal así de viejo es de un intento que se cortó (OKZO se cerró o se fue la luz): se limpia al rotar. */
    private static final Duration TEMPORAL_ABANDONADO = Duration.ofDays(1);
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");
    private static final String EN_OKZO = "en la carpeta de respaldos de OKZO";
    private static final String PREFIJO_MANUAL = "Respaldo manual en ";
    private static final String PREFIJO_CORTE = "Automático tras el corte: ";
    private static final String PREFIJO_ANTES = "Automático antes de actualizar: ";
    private static final String PREFIJO_RESTAURAR = "Antes de restaurar otro respaldo: ";
    /** Al final del detalle de bitácora de un respaldo confirmado: el archivo y hasta qué registro llega la copia. */
    private static final Pattern HASTA = Pattern.compile(": ([^:]+) \\(incluye hasta el registro (\\d+)\\)$");

    private final ConexionBD bd;
    private final Path carpeta;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;
    /** Respaldos tras el corte en curso (la Caja que entre mientras tanto muestra «Guardando…»). */
    private final java.util.concurrent.atomic.AtomicInteger respaldandoTrasCorte =
            new java.util.concurrent.atomic.AtomicInteger();
    /**
     * Hasta qué registro llega el último respaldo tras el corte que quedó guardado pero sin anotar (0 si no hay): la
     * Caja explica que el archivo sí está y que falló la constancia. Solo matiza el texto: tras reiniciar se pierde y
     * la Caja vuelve al aviso general, cuya acción (reintentar: copiar y anotar) es la misma.
     */
    private volatile long guardadoSinConstanciaHasta;
    /**
     * Cómo terminó el último respaldo tras el corte de esta ejecución (null si no hubo). Está en memoria, sin leer la
     * base: cualquier Caja (también la del siguiente cajero) lo usa si al terminar no puede leer la bitácora.
     */
    private volatile FinTrasCorte ultimoTrasCorte;
    /** Lo avisa al terminar un respaldo tras el corte (bien o mal): la Caja en pantalla se pone al día. */
    private volatile Runnable alTerminarTrasCorte = () -> { };

    /**
     * @param carpeta carpeta de respaldos (automáticos y manuales sin carpeta elegida); se crea privada al usarla
     */
    public RespaldoService(ConexionBD bd, Path carpeta, Permisos permisos, BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.carpeta = carpeta;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    // ---------- Automáticos ----------

    /**
     * Antes de abrir la base por la ruta normal (que migra): si su esquema es más viejo que el de esta versión, guarda
     * una copia en la carpeta de respaldos. Se lee con una conexión de solo lectura: no cambia nada de la base.
     *
     * @return la copia, o vacío si no había nada que actualizar (no existe, vacía o ya al día)
     * @throws RespaldoFallidoException si hacía falta la copia y no se pudo, o si la base no se pudo revisar: no se
     *                                  debe migrar
     */
    public static Optional<Respaldo> antesDeActualizar(Path base, Path carpeta, Clock reloj) {
        InspectorBase.Info info = InspectorBase.inspeccionar(base);
        if (info.estado() == InspectorBase.Estado.NO_EXISTE) {
            return Optional.empty();
        }
        if (!info.legible()) {
            // Bloqueada, sin acceso o ilegible justo ahora: sin poder copiarla no se migra
            throw new RespaldoFallidoException("No se pudo revisar la base antes de actualizarla.", null);
        }
        if (info.version() <= 0 || info.version() >= Migraciones.versionMasReciente()) {
            return Optional.empty(); // vacía (instalación nueva), al día o más nueva (el arranque ya la detuvo)
        }
        String url = "jdbc:sqlite:" + base.toAbsolutePath();
        SQLiteConfig soloLectura = new SQLiteConfig();
        soloLectura.setReadOnly(true);
        soloLectura.setBusyTimeout(5000);
        Set<String> conConstancia = new java.util.HashSet<>(); // se llena al leer la base, antes de publicar
        Respaldo r = crear(carpeta, true, true, Tipo.ANTES_DE_ACTUALIZAR, reloj, info.version(), destino -> {
            try (Connection c = DriverManager.getConnection(url, soloLectura.toProperties())) {
                conConstancia.addAll(confirmadosEn(c));
                vaciarEn(c, destino);
            }
        }, PUBLICAR_SIEMPRE, conConstancia);
        return Optional.of(r); // se confirma (y se rota) con anotarAntesDeActualizar, ya migrada la base
    }

    /**
     * Respaldo automático después de un corte. No pide permisos de jefe (lo dispara el cierre del turno) y queda en
     * bitácora.
     *
     * @return el respaldo y si quedó confirmado en la bitácora
     * @throws RespaldoFallidoException si no se pudo (el corte ya quedó cerrado: la pantalla ofrece reintentar)
     */
    public Guardado trasCorte() {
        respaldandoTrasCorte.incrementAndGet();
        // Copiar, anotar y fijar el resultado van juntos y en orden: el último resultado es siempre el de la copia más
        // reciente (que contiene a las anteriores); un respaldo viejo no puede terminar después de uno nuevo
        try {
            synchronized (this) {
                return trasCorteEnOrden();
            }
        } finally {
            // Fuera del candado: el aviso a la Caja nunca se ejecuta con el monitor tomado
            respaldandoTrasCorte.decrementAndGet();
            alTerminarTrasCorte.run();
        }
    }

    private Guardado trasCorteEnOrden() {
        Respaldo r;
        try {
            r = respaldarDesdeLaBase(carpeta, true, true, Tipo.CORTE, PUBLICAR_SIEMPRE);
        } catch (RuntimeException e) {
            ultimoTrasCorte = FinTrasCorte.FALLIDO;
            throw e;
        }
        // Primero se confirma y luego se rota: la rotación solo cuenta respaldos confirmados
        boolean anotado = anotar(null, Evento.RESPALDO, PREFIJO_CORTE + r.archivo().getFileName() + incluye(r));
        guardadoSinConstanciaHasta = anotado ? 0 : r.hastaRegistro();
        ultimoTrasCorte = anotado ? FinTrasCorte.CONFIRMADO : FinTrasCorte.SIN_CONSTANCIA;
        rotar();
        return new Guardado(r, anotado);
    }

    /**
     * Anota en bitácora el respaldo previo a actualizar (se hizo antes de migrar, cuando aún no se podía escribir en
     * la base). Así cuenta como respaldo confirmado de los cortes que contiene.
     */
    public void anotarAntesDeActualizar(Respaldo r) {
        anotar(null, Evento.RESPALDO, PREFIJO_ANTES + r.archivo().getFileName() + incluye(r));
        rotar();
    }

    /**
     * Copia de la base actual antes de reemplazarla por un respaldo (solo jefe; lo pide la restauración). No rota.
     *
     * @throws RespaldoFallidoException si no se pudo: la restauración no sigue
     */
    public Respaldo antesDeRestaurar() {
        Respaldo r = respaldarDesdeLaBase(carpeta, true, true, Tipo.ANTES_DE_RESTAURAR, paso -> {
            permisos.exigirJefe();
            paso.hacer();
            return true;
        });
        anotar(null, Evento.RESPALDO, PREFIJO_RESTAURAR + r.archivo().getFileName() + incluye(r));
        return r;
    }

    /** Respaldos publicados en esa carpeta, del más nuevo al más viejo (para elegir cuál restaurar). */
    public static List<Respaldo> disponibles(Path carpeta) {
        return listar(carpeta);
    }

    private static String incluye(Respaldo r) {
        return " (incluye hasta el registro " + r.hastaRegistro() + ")";
    }

    /**
     * ¿El último corte se quedó sin respaldo? Sale de la bitácora (no de la pantalla), así lo ve también el siguiente
     * cajero o quien abra OKZO después. Un corte está respaldado solo si algún respaldo <b>confirmado</b> (anotado
     * en bitácora al terminar, por fuerza después del corte) <b>contiene</b> su registro: su copia llega hasta un
     * registro igual o posterior. Cuenta el mayor de todos: una confirmación tardía de una copia más vieja no reabre
     * el aviso.
     */
    public boolean corteSinRespaldo() {
        Optional<BitacoraDAO.Registro> corte = bitacora.ultimo(Evento.CORTE_CAJA);
        if (corte.isEmpty()) {
            return false;
        }
        long cubre = 0;
        for (BitacoraDAO.Registro respaldo : bitacora.desde(Evento.RESPALDO, corte.get().id())) {
            Matcher m = HASTA.matcher(respaldo.detalle());
            if (m.find()) {
                cubre = Math.max(cubre, Long.parseLong(m.group(2)));
            }
        }
        return cubre < corte.get().id();
    }

    /**
     * El último corte sigue sin respaldo confirmado, pero su copia sí quedó guardada: lo que falló fue anotarla en la
     * bitácora (puede ser pasajero: reintentar vuelve a copiar y anotar; si sigue, hay que avisar al jefe).
     */
    public boolean corteGuardadoSinConstancia() {
        long hasta = guardadoSinConstanciaHasta;
        return hasta > 0 && corteSinRespaldo()
                && bitacora.ultimo(Evento.CORTE_CAJA).map(c -> hasta >= c.id()).orElse(false);
    }

    /** Cómo terminó un respaldo tras el corte. */
    public enum FinTrasCorte { CONFIRMADO, SIN_CONSTANCIA, FALLIDO }

    /** Cómo terminó el último respaldo tras el corte de esta ejecución (vacío si no hubo); no lee la base. */
    public Optional<FinTrasCorte> ultimoTrasCorte() {
        return Optional.ofNullable(ultimoTrasCorte);
    }

    /** Hay un respaldo tras el corte en curso. */
    public boolean respaldandoTrasCorte() {
        return respaldandoTrasCorte.get() > 0;
    }

    /**
     * Quién se entera cuando termina un respaldo tras el corte (lo llama el hilo del respaldo). Solo hay una Caja en
     * pantalla: la última que se registra reemplaza a la anterior.
     */
    public void alTerminarTrasCorte(Runnable aviso) {
        alTerminarTrasCorte = aviso == null ? () -> { } : aviso;
    }

    // ---------- Manual ----------

    /**
     * «Respaldar ahora» (solo jefe). El inicio se anota antes de copiar (si no se puede anotar, no se copia); el
     * archivo se publica solo si la sesión que lo pidió sigue abierta y sigue siendo de un jefe.
     *
     * @param destino             carpeta elegida, o null para la carpeta de respaldos
     * @param aceptaSinProteccion el jefe ya confirmó que el destino no protege el archivo
     * @throws DestinoNoPrivadoException si el destino no guarda archivos privados y no se confirmó (no se escribió nada)
     * @throws ValidacionException       si la sesión se cerró antes de publicar (no se guardó nada)
     */
    public Guardado respaldarAhora(Path destino, boolean aceptaSinProteccion) {
        Path donde = (destino == null ? carpeta : destino).toAbsolutePath();
        String sesion = Permisos.sesionDelTrabajo();
        int jefe = bd.enTransaccion(c -> {
            Usuario u = permisos.exigirJefe();
            bitacora.registrar(u.id(), Evento.RESPALDO_INTENTO, "Iniciado: respaldo manual en " + donde);
            return u.id();
        });
        boolean[] cancelado = {false};
        Publicacion conSesion = paso -> {
            // Sigue siendo un jefe vigente (activo, misma versión de sesión) y ninguna revocación se confirma hasta
            // publicar; su sesión sigue abierta en el instante de escribir (el candado de la sesión, que espera
            // «Cerrar sesión», envuelve solo la escritura)
            boolean[] cerrada = {false};
            boolean vigente = permisos.siElJefeSigueVigente(() -> cerrada[0] = !Sesion.siSigueVigente(sesion, paso));
            if (!vigente || cerrada[0]) {
                cancelado[0] = true;
                return false;
            }
            return true;
        };
        Respaldo r;
        try {
            r = respaldarDesdeLaBase(donde, destino == null, destino == null || aceptaSinProteccion, Tipo.MANUAL,
                    conSesion);
        } catch (DestinoNoPrivadoException e) {
            anotar(jefe, Evento.RESPALDO_INTENTO, "Sin guardar (falta confirmar la carpeta): respaldo manual en " + donde);
            throw e;
        } catch (RuntimeException e) {
            anotar(jefe, Evento.RESPALDO_INTENTO, (cancelado[0]
                    ? "Cancelado (la sesión se cerró o dejó de valer antes de guardar)"
                    : "Fallido") + ": respaldo manual en " + donde);
            if (cancelado[0]) {
                throw new ValidacionException("La sesión se cerró o dejó de valer antes de guardar el respaldo: "
                        + "no se guardó nada.");
            }
            throw e;
        }
        boolean anotado = anotar(jefe, Evento.RESPALDO, PREFIJO_MANUAL + donde + ": " + r.archivo().getFileName()
                + incluye(r));
        return new Guardado(r, anotado);
    }

    /**
     * El último respaldo correcto: el último confirmado en la bitácora. Un archivo de la carpeta sin confirmar (su
     * publicación o su constancia fallaron) no cuenta.
     */
    public Optional<Ultimo> ultimo() {
        return bitacora.ultimo(Evento.RESPALDO).flatMap(reg -> {
            try {
                return Optional.of(new Ultimo(LocalDateTime.parse(reg.fecha(), FECHA_BITACORA), describir(reg.detalle())));
            } catch (DateTimeParseException e) {
                return Optional.empty();
            }
        });
    }

    /** De lo anotado en bitácora, una descripción corta: tipo y carpeta (sin el nombre del archivo). */
    private String describir(String detalle) {
        if (detalle.startsWith(PREFIJO_MANUAL) && detalle.lastIndexOf(": ") > PREFIJO_MANUAL.length()) {
            String donde = detalle.substring(PREFIJO_MANUAL.length(), detalle.lastIndexOf(": "));
            return "manual, " + (Path.of(donde).equals(carpeta.toAbsolutePath()) ? EN_OKZO : "en " + donde);
        }
        if (detalle.startsWith(PREFIJO_CORTE)) {
            return "automático tras el corte, " + EN_OKZO;
        }
        if (detalle.startsWith(PREFIJO_ANTES)) {
            return "automático antes de actualizar, " + EN_OKZO;
        }
        if (detalle.startsWith(PREFIJO_RESTAURAR)) {
            return "antes de restaurar otro respaldo, " + EN_OKZO;
        }
        return EN_OKZO;
    }

    /** Dónde quedó un respaldo, dicho para el jefe. */
    public String dondeQuedo(Respaldo r) {
        Path dir = r.archivo().toAbsolutePath().getParent();
        return dir.equals(carpeta.toAbsolutePath()) ? EN_OKZO : "en " + dir + " (" + r.archivo().getFileName() + ")";
    }

    /** Carpeta de respaldos de OKZO (para mostrarla). */
    public Path carpeta() {
        return carpeta;
    }

    // ---------- Copia, verificación y publicación ----------

    private synchronized Respaldo respaldarDesdeLaBase(Path donde, boolean propia, boolean aceptaSinProteccion,
                                                       Tipo tipo, Publicacion publicacion) {
        int version = Migraciones.versionMasReciente();
        Set<String> conConstancia = new java.util.HashSet<>();
        return crear(donde, propia, aceptaSinProteccion, tipo, reloj, version,
                destino -> bd.usar(c -> {
                    conConstancia.addAll(confirmadosEn(c));
                    vaciarEn(c, destino);
                    return null;
                }), publicacion, conConstancia);
    }

    /** Copia la base al temporal (vacío). */
    @FunctionalInterface
    interface Copia {
        void hacia(Path temporal) throws SQLException;
    }

    /**
     * Envuelve el paso de publicar (p. ej. con la sesión vigente).
     *
     * @return false si no se publicó (la sesión ya no está)
     */
    @FunctionalInterface
    interface Publicacion {
        boolean publicar(Sesion.Paso paso) throws IOException;
    }

    static final Publicacion PUBLICAR_SIEMPRE = paso -> {
        paso.hacer();
        return true;
    };

    private static void vaciarEn(Connection c, Path destino) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("VACUUM INTO ?")) {
            ps.setString(1, destino.toAbsolutePath().toString());
            ps.execute();
        }
    }

    /**
     * Crea el temporal privado, copia, verifica y publica. Ante cualquier fallo borra el temporal; si la sincronización
     * final falla, también quita lo publicado (no se cuenta como correcto lo que se reportó como fallido).
     *
     * @param propia              es la carpeta de respaldos de OKZO: se crea (privada y sincronizada) si falta
     * @param aceptaSinProteccion si es false y el destino no deja el archivo privado, se detiene antes de copiar
     */
    static Respaldo crear(Path donde, boolean propia, boolean aceptaSinProteccion, Tipo tipo, Clock reloj,
                          int version, Copia copia, Publicacion publicacion) {
        return crear(donde, propia, aceptaSinProteccion, tipo, reloj, version, copia, publicacion, Set.of());
    }

    /**
     * @param conConstancia nombres que ya tienen constancia en bitácora (aunque el archivo ya no exista): no se
     *                      reutilizan, para que una copia nueva nunca herede la constancia de otra (p. ej. si el reloj
     *                      volvió atrás a una fecha ya rotada). Se lee al copiar, antes de publicar.
     */
    static Respaldo crear(Path donde, boolean propia, boolean aceptaSinProteccion, Tipo tipo, Clock reloj,
                          int version, Copia copia, Publicacion publicacion, Set<String> conConstancia) {
        Path temporal = null;
        Path publicado = null;
        try {
            if (propia) {
                crearCarpetaPropia(donde);
            } else if (!Files.isDirectory(donde)) {
                throw new RespaldoFallidoException("La carpeta elegida ya no existe. Elige otra.", null);
            }
            temporal = donde.resolve(PREFIJO_TEMPORAL + UUID.randomUUID() + ".tmp");
            crearTemporalPrivado(temporal);
            if (!WINDOWS && !admiteEnlaces(temporal)) {
                // Se sabe antes de copiar y antes de pedir confirmar la privacidad: no se podrá publicar sin riesgo
                throw new RespaldoFallidoException(SIN_PUBLICACION_SEGURA, null);
            }
            if (!aceptaSinProteccion && !quedaPrivado(temporal)) {
                Files.deleteIfExists(temporal);
                temporal = null;
                throw new DestinoNoPrivadoException();
            }
            copia.hacia(temporal);
            CarpetaDatos.privado(temporal); // SQLite pudo recrear el archivo
            InspectorBase.Info info = InspectorBase.inspeccionarCompleta(temporal);
            if (!info.legible() || !info.completa() || info.version() != version) {
                throw new RespaldoFallidoException("La copia no pasó la verificación; no se guardó.", null);
            }
            long hasta = ultimoRegistro(temporal);
            CarpetaDatos.sincronizarArchivo(temporal);
            LocalDateTime fecha = LocalDateTime.now(reloj).withNano(0);
            Path[] resultado = {null};
            Path origen = temporal;
            if (!publicacion.publicar(() -> resultado[0] = publicar(origen, donde, fecha, tipo, conConstancia))) {
                throw new RespaldoFallidoException("Se cerró la sesión antes de guardar el respaldo.", null);
            }
            publicado = resultado[0];
            borrarSinFallar(temporal); // tras un enlace duro queda el temporal: ya no hace falta (no es un fallo)
            temporal = null;
            CarpetaDatos.sincronizarCarpeta(donde);
            Respaldo hecho = new Respaldo(publicado, fecha, tipo, hasta);
            publicado = null; // ya confirmado en disco
            return hecho;
        } catch (SQLException | com.pos.core.db.DatosException e) {
            throw new RespaldoFallidoException(
                    "No se pudo copiar la base. Revisa que haya espacio libre en el disco o en la memoria.", e);
        } catch (IOException e) {
            throw new RespaldoFallidoException(
                    "No se pudo escribir el respaldo. Revisa que la carpeta exista, que haya espacio y que se pueda escribir en ella.", e);
        } finally {
            borrarSinFallar(temporal);
            borrarSinFallar(publicado);
        }
    }

    /** El registro de bitácora más reciente dentro de la copia (0 si no tiene bitácora). */
    private static long ultimoRegistro(Path copia) throws SQLException {
        SQLiteConfig soloLectura = new SQLiteConfig();
        soloLectura.setReadOnly(true);
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + copia.toAbsolutePath(), soloLectura.toProperties());
             var st = c.createStatement()) {
            try (var rs = st.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'bitacora'")) {
                if (!rs.next()) {
                    return 0;
                }
            }
            try (var rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM bitacora")) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    /**
     * ¿La carpeta admite enlaces duros? Se prueba enlazando el temporal (aún vacío) a otro nombre oculto, que se borra
     * enseguida (si quedara, la rotación lo limpia por ser un temporal).
     *
     * @throws IOException si falló por otra causa (sin permiso, la carpeta ya no está): se reporta tal cual
     */
    private static boolean admiteEnlaces(Path temporal) throws IOException {
        Path prueba = temporal.resolveSibling(PREFIJO_TEMPORAL + UUID.randomUUID() + ".tmp");
        try {
            Files.createLink(prueba, temporal);
        } catch (UnsupportedOperationException e) {
            return false;
        } catch (IOException e) {
            if (sinEnlaces(e)) {
                return false;
            }
            throw e;
        }
        borrarSinFallar(prueba);
        return true;
    }

    /**
     * El enlace falló porque el sistema de archivos no los admite (memoria FAT: «operación no permitida»), no por
     * falta de permiso, porque falte la carpeta o porque el nombre ya exista. La carpeta ya dejó crear el temporal, así
     * que un fallo genérico del sistema de archivos al enlazar es la falta de enlaces.
     */
    private static boolean sinEnlaces(IOException e) {
        return e instanceof java.nio.file.FileSystemException
                && !(e instanceof java.nio.file.AccessDeniedException)
                && !(e instanceof java.nio.file.NoSuchFileException)
                && !(e instanceof FileAlreadyExistsException);
    }

    private static void borrarSinFallar(Path archivo) {
        if (archivo == null) {
            return;
        }
        try {
            Files.deleteIfExists(archivo);
        } catch (IOException ignorada) {
            // Un temporal oculto lo limpia la siguiente rotación; un publicado sin confirmar se vuelve a respaldar
        }
    }

    /** La carpeta de respaldos de OKZO: privada y, si se acaba de crear, con su nombre ya guardado en disco. */
    private static void crearCarpetaPropia(Path donde) throws IOException {
        boolean nueva = !Files.isDirectory(donde);
        CarpetaDatos.crearPrivada(donde);
        if (nueva && donde.toAbsolutePath().getParent() != null) {
            CarpetaDatos.sincronizarCarpeta(donde.toAbsolutePath().getParent());
        }
    }

    /** Archivo vacío creado en exclusiva, ya privado (600) donde el sistema lo permite, antes de escribir datos. */
    private static void crearTemporalPrivado(Path temporal) throws IOException {
        if (Files.getFileAttributeView(temporal.getParent(), PosixFileAttributeView.class) != null) {
            try {
                Files.createFile(temporal, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
                return;
            } catch (UnsupportedOperationException e) {
                // sin permisos POSIX al crear: se crea normal y se revisa después
            }
        }
        Files.createFile(temporal);
    }

    /**
     * ¿El archivo quedó solo para el usuario? En Linux se leen sus permisos reales (una memoria FAT los ignora aunque
     * Java ofrezca la vista POSIX). En Windows se leen sus permisos de acceso (ACL): solo es privado si nadie más que
     * su dueño, el sistema y los administradores puede leerlo. Si no se puede comprobar, no es privado.
     */
    static boolean quedaPrivado(Path archivo) {
        try {
            PosixFileAttributeView vista = Files.getFileAttributeView(archivo, PosixFileAttributeView.class,
                    LinkOption.NOFOLLOW_LINKS);
            if (vista != null && !WINDOWS) {
                Set<PosixFilePermission> permisos = vista.readAttributes().permissions();
                return permisos.equals(PosixFilePermissions.fromString("rw-------"));
            }
            AclFileAttributeView acl = Files.getFileAttributeView(archivo, AclFileAttributeView.class,
                    LinkOption.NOFOLLOW_LINKS);
            return acl != null && soloElDueno(acl.getOwner(), acl.getAcl());
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            return false; // sin poder comprobarlo, se pide confirmar (lo prudente)
        }
    }

    /** Ninguna entrada que permita leer es de alguien distinto al dueño, el sistema o los administradores. */
    static boolean soloElDueno(UserPrincipal dueno, List<AclEntry> entradas) {
        for (AclEntry e : entradas) {
            if (e.type() != AclEntryType.ALLOW || !e.permissions().contains(AclEntryPermission.READ_DATA)) {
                continue;
            }
            String quien = e.principal().getName();
            boolean permitido = e.principal().equals(dueno)
                    || quien.equalsIgnoreCase("NT AUTHORITY\\SYSTEM")
                    || quien.equalsIgnoreCase("BUILTIN\\Administrators")
                    || quien.equalsIgnoreCase("BUILTIN\\Administradores");
            if (!permitido) {
                return false;
            }
        }
        return true;
    }

    /**
     * Publica sin sobrescribir nunca un archivo que ya estaba, solo con operaciones que el sistema garantiza:
     * <ol>
     *   <li>un enlace duro al temporal (atómico; falla si el nombre existe);</li>
     *   <li>en Windows, donde no hay enlaces duros (memoria FAT): mover sin reemplazar, que Windows hace de un solo paso
     *       y falla si el nombre existe;</li>
     *   <li>en otro sistema sin enlaces duros no hay forma garantizada: no se guarda ahí
     *       ({@link RespaldoFallidoException} que explica y sugiere la carpeta de OKZO).</li>
     * </ol>
     */
    private static Path publicar(Path temporal, Path donde, LocalDateTime fecha, Tipo tipo, Set<String> conConstancia)
            throws IOException {
        String base = "okzo-respaldo-" + fecha.format(FECHA);
        for (int i = 1; i < 1000; i++) {
            Path destino = donde.resolve(base + (i == 1 ? "" : "-" + i) + "-" + tipo.sufijo + ".db");
            if (conConstancia.contains(destino.getFileName().toString())) {
                continue; // ese nombre ya se usó (su archivo pudo rotarse): no se reutiliza
            }
            try {
                Files.createLink(destino, temporal);
                return destino;
            } catch (FileAlreadyExistsException ocupado) {
                continue;
            } catch (UnsupportedOperationException | IOException e) {
                if (e instanceof IOException io && !sinEnlaces(io)) {
                    throw io; // otra causa (sin permiso, disco lleno): mensaje general de escritura
                }
                if (!WINDOWS) {
                    throw new RespaldoFallidoException(SIN_PUBLICACION_SEGURA, e);
                }
            }
            try {
                Files.move(temporal, destino); // Windows: MoveFileEx sin reemplazo (falla si el nombre existe)
                return destino;
            } catch (FileAlreadyExistsException ocupado) {
                continue;
            }
        }
        throw new IOException("Demasiados respaldos con la misma fecha en " + donde);
    }

    static final String SIN_PUBLICACION_SEGURA = "Esa carpeta (o memoria) no permite guardar el respaldo sin riesgo de "
            + "reemplazar otro archivo. Usa «Respaldar ahora» (carpeta de OKZO) y después copia el archivo a la memoria.";

    // ---------- Rotación y lista ----------

    /** Respaldos publicados en la carpeta (no vacíos), del más nuevo al más viejo. */
    static List<Respaldo> listar(Path carpeta) {
        if (!Files.isDirectory(carpeta)) {
            return List.of();
        }
        List<Respaldo> lista = new ArrayList<>();
        List<Integer> orden = new ArrayList<>();
        try (Stream<Path> archivos = Files.list(carpeta)) {
            for (Path p : (Iterable<Path>) archivos::iterator) {
                Matcher m = NOMBRE.matcher(p.getFileName().toString());
                if (!m.matches() || !Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) || Files.size(p) == 0) {
                    continue; // un archivo vacío no es un respaldo
                }
                Optional<Tipo> tipo = Tipo.deSufijo(m.group(3));
                if (tipo.isEmpty()) {
                    continue;
                }
                try {
                    lista.add(new Respaldo(p, LocalDateTime.parse(m.group(1), FECHA), tipo.get(), 0));
                    orden.add(m.group(2) == null ? 1 : Integer.parseInt(m.group(2)));
                } catch (DateTimeParseException | NumberFormatException e) {
                    // nombre parecido pero no de OKZO: se ignora
                }
            }
        } catch (IOException e) {
            return List.of();
        }
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < lista.size(); i++) {
            indices.add(i);
        }
        indices.sort(Comparator.<Integer, LocalDateTime>comparing(i -> lista.get(i).fecha())
                .thenComparing(orden::get).reversed());
        return indices.stream().map(lista::get).toList();
    }

    /**
     * Nombres de archivo con constancia de respaldo terminado en la bitácora de esa base, en el orden en que se hicieron
     * (vacío si no tiene bitácora).
     */
    private static SequencedSet<String> confirmadosEn(Connection c) throws SQLException {
        SequencedSet<String> nombres = new LinkedHashSet<>();
        try (var st = c.createStatement()) {
            try (var rs = st.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'bitacora'")) {
                if (!rs.next()) {
                    return nombres;
                }
            }
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT detalle FROM bitacora WHERE evento = ? ORDER BY id")) {
            ps.setString(1, Evento.RESPALDO.name());
            try (var rs = ps.executeQuery()) {
                while (rs.next()) {
                    Matcher m = HASTA.matcher(rs.getString(1));
                    if (m.find()) {
                        nombres.add(m.group(1));
                    }
                }
            }
        }
        return nombres;
    }

    /** Rota la carpeta de respaldos contando solo los respaldos confirmados en la bitácora. */
    private void rotar() {
        SequencedSet<String> confirmados;
        try {
            confirmados = bd.usar(RespaldoService::confirmadosEn);
        } catch (RuntimeException e) {
            e.printStackTrace();
            return; // sin saber cuáles están confirmados no se borra nada
        }
        rotar(carpeta, reloj, confirmados);
    }

    /**
     * Deja solo los {@value #AUTOMATICOS_QUE_SE_CONSERVAN} respaldos de corte confirmados más recientes. El orden es el
     * de la bitácora y no la fecha del nombre: si el reloj de la computadora se atrasa, el respaldo recién hecho parecería
     * el más viejo y sería el primero en borrarse. Los manuales no se tocan, y tampoco los de antes de actualizar: son la
     * única copia que una versión anterior de OKZO puede abrir (así se vuelve a ella, ver el README) y hay uno por
     * actualización. Un respaldo de corte sin confirmar (su publicación o su constancia fallaron) ni cuenta ni se borra:
     * no desplaza a uno confirmado. Limpia también los temporales ocultos de intentos cortados hace más de un día.
     *
     * @param confirmados nombres de archivo anotados en bitácora como respaldo terminado, en orden
     */
    static void rotar(Path carpeta, Clock reloj, SequencedSet<String> confirmados) {
        Map<String, Path> deCorte = listar(carpeta).stream().filter(r -> r.tipo() == Tipo.CORTE)
                .collect(Collectors.toMap(r -> r.archivo().getFileName().toString(), Respaldo::archivo));
        confirmados.reversed().stream().map(deCorte::get).filter(Objects::nonNull).skip(AUTOMATICOS_QUE_SE_CONSERVAN)
                .forEach(RespaldoService::borrarSinFallar);
        Instant limite = Instant.now(reloj).minus(TEMPORAL_ABANDONADO);
        try (Stream<Path> archivos = Files.list(carpeta)) {
            for (Path p : (Iterable<Path>) archivos::iterator) {
                String nombre = p.getFileName().toString();
                boolean temporal = nombre.startsWith(PREFIJO_TEMPORAL) && nombre.endsWith(".tmp");
                if (temporal && Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
                    FileTime cambio = Files.getLastModifiedTime(p, LinkOption.NOFOLLOW_LINKS);
                    if (cambio.toInstant().isBefore(limite)) {
                        borrarSinFallar(p);
                    }
                }
            }
        } catch (IOException e) {
            // se intenta en la siguiente rotación
        }
    }

    /** @return false si no se pudo anotar (el respaldo ya está en disco: un fallo al anotarlo no lo invalida) */
    private boolean anotar(Integer usuarioId, Evento evento, String detalle) {
        try {
            bitacora.registrar(usuarioId, evento, detalle);
            return true;
        } catch (RuntimeException e) {
            e.printStackTrace();
            return false;
        }
    }
}
