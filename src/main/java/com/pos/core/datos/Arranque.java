package com.pos.core.datos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Decide, antes de abrir la base por la ruta normal, qué base usa OKZO y si puede usarla. Se llama con el candado de
 * instancia ya tomado.
 *
 * <p>Antes de cualquier regla: si una base está bloqueada, sin acceso o es de una versión más nueva, no se toca nada.
 * Después, reglas en orden (la primera que se cumple manda), según «Versión 1.0.1 · G1.1» de
 * {@code contexto/05-modulos.md}:
 * <ol>
 *   <li>Hay «en curso»: reintentar, completar o deshacer el traslado según la evidencia; si no cuadra, recuperación.</li>
 *   <li>Hay base vigente: se usa (si es legible; vacía solo si OKZO la creó así).</li>
 *   <li>Sin vigente ni rastro de la 1.0.1, con una base vieja de OKZO sin marca y legible: primer traslado.</li>
 *   <li>Sin vigente, sin vieja y sin rastro: instalación nueva.</li>
 *   <li>Todo lo demás: recuperación autenticada. Nunca se crea sola una tienda vacía.</li>
 * </ol>
 */
public final class Arranque {

    /** Qué hacer después de preparar. */
    public enum Tipo {
        /** La base está lista: abrirla por la ruta normal. */
        LISTA,
        /** Mostrar la recuperación (restaurar un respaldo o empezar de cero). */
        RECUPERACION,
        /** Otra ventana (p. ej. de una versión anterior) tiene abierta o bloqueada la base. */
        OCUPADA,
        /** El sistema no deja leer los archivos de OKZO (permisos): corregir el acceso y volver a abrir. */
        SIN_ACCESO,
        /** La base es de una versión más nueva de OKZO: no se escribe nada. */
        VERSION_NUEVA
    }

    /** Por qué se pide la recuperación (para explicarlo en pantalla). */
    public enum Motivo {
        NINGUNO,
        /** Falta la base de datos y hay rastro de que esta computadora ya usaba OKZO. */
        FALTA_BASE,
        /** La base existe pero está dañada, le faltan tablas o quedó vacía sin que OKZO la creara así. */
        DANADA,
        /** Un traslado quedó a medias de una forma que OKZO no puede resolver solo. */
        TRASLADO_INCONSISTENTE
    }

    /**
     * @param base             base a abrir (solo con {@link Tipo#LISTA})
     * @param otraBaseAnterior en la ruta vieja hay una base con datos de una versión anterior (aviso al jefe)
     */
    public record Resultado(Tipo tipo, Path base, Motivo motivo, boolean otraBaseAnterior) {

        static Resultado lista(Path base, boolean otraBaseAnterior) {
            return new Resultado(Tipo.LISTA, base, Motivo.NINGUNO, otraBaseAnterior);
        }

        static Resultado de(Tipo tipo, Motivo motivo) {
            return new Resultado(tipo, null, motivo, false);
        }
    }

    /** Clave del registro que sí se repite cada vez (cada «empezar de cero» es un evento distinto). */
    private static final String EMPEZO_DE_CERO = "Se empezó de cero";

    private final CarpetaDatos carpeta;
    private final int versionConocida;
    private final Traslado traslado;
    private final Clock reloj;

    /**
     * @param versionConocida última versión de esquema que conoce esta versión de OKZO
     */
    public Arranque(CarpetaDatos carpeta, int versionConocida, Clock reloj) {
        this.carpeta = carpeta;
        this.versionConocida = versionConocida;
        this.reloj = reloj;
        this.traslado = new Traslado(carpeta, reloj);
    }

    /**
     * Para una ruta elegida con {@code -Dokzo.db} (pruebas): sin traslado; solo se revisa que sea legible y no de una
     * versión más nueva.
     */
    public static Resultado paraRuta(Path base, int versionConocida) {
        InspectorBase.Info info = InspectorBase.inspeccionar(base);
        return switch (info.estado()) {
            case NO_EXISTE -> Resultado.lista(base, false);
            case ILEGIBLE -> Resultado.de(Tipo.RECUPERACION, Motivo.DANADA);
            case BLOQUEADA -> Resultado.de(Tipo.OCUPADA, Motivo.NINGUNO);
            case SIN_ACCESO -> Resultado.de(Tipo.SIN_ACCESO, Motivo.NINGUNO);
            case LEGIBLE -> info.version() > versionConocida
                    ? Resultado.de(Tipo.VERSION_NUEVA, Motivo.NINGUNO)
                    : info.completa() ? Resultado.lista(base, false) : Resultado.de(Tipo.RECUPERACION, Motivo.DANADA);
        };
    }

    public Resultado preparar() throws IOException, SQLException {
        CarpetaDatos.crearPrivada(carpeta.raiz());
        if (Files.isDirectory(carpeta.datos())) {
            // Un apartado interrumpido se resuelve primero: nunca separa una base de su WAL (copia completa antes de
            // borrar el original), así que es seguro antes de revisar versiones
            Traslado.completarApartado(carpeta.datos());
            instalarRestauracion();
            if (restauracionAplazada != null) {
                // La restauración sigue pendiente porque la base actual no se puede reemplazar: tampoco se abre
                return paraAplazo(restauracionAplazada.estado());
            }
        }
        try {
            Resultado r = decidir();
            if (r.tipo() == Tipo.LISTA) {
                asegurarPrivacidad(r.base());
            }
            return r;
        } catch (Traslado.OcupadaException e) {
            return Resultado.de(Tipo.OCUPADA, Motivo.NINGUNO);
        }
    }

    private Resultado decidir() throws IOException, SQLException, Traslado.OcupadaException {
        InspectorBase.Info vieja = InspectorBase.inspeccionar(carpeta.vieja());
        InspectorBase.Info vigente = InspectorBase.inspeccionar(carpeta.vigente());

        // Antes de cualquier regla (y de mover nada): bloqueo, falta de acceso o versión más nueva no permiten tocar
        // nada. La vieja solo cuenta si hace falta para decidir: con una vigente sana y sin traslado en curso, una vieja
        // bloqueada o sin acceso se deja para otro arranque.
        Resultado alto = detener(vigente);
        boolean viejaImporta = Files.exists(carpeta.enCurso()) || vigente.estado() == InspectorBase.Estado.NO_EXISTE
                || !vigente.legible() || !vigente.completa();
        if (alto == null && viejaImporta) {
            alto = detener(vieja);
        }
        if (alto != null) {
            return alto;
        }

        // Regla 1: un traslado empezó
        if (Files.exists(carpeta.enCurso())) {
            return continuarTraslado(vieja, vigente, leerEnCurso());
        }
        // Regla 2: hay base vigente
        if (vigente.estado() != InspectorBase.Estado.NO_EXISTE) {
            return usarVigente(vieja, vigente);
        }
        boolean rastro = carpeta.hayRastro();
        // Regla 3: primer traslado (también si se interrumpió antes de escribir «en curso»)
        if (!rastro && vieja.legible() && vieja.completa() && !vieja.marcada()
                && vieja.version() <= Traslado.VERSION_1_0_0) {
            Resultado altoTemporal = detener(InspectorBase.inspeccionar(carpeta.temporalTraslado()));
            if (altoTemporal != null) {
                return altoTemporal; // un temporal bloqueado, sin acceso o más nuevo no se aparta
            }
            traslado.trasladar();
            return revisarVigente();
        }
        // Regla 4: instalación nueva
        if (!rastro && vieja.estado() == InspectorBase.Estado.NO_EXISTE) {
            return instalarNueva();
        }
        // Regla 5
        return Resultado.de(Tipo.RECUPERACION,
                vieja.estado() == InspectorBase.Estado.ILEGIBLE ? Motivo.DANADA : Motivo.FALTA_BASE);
    }

    /** Resultado que detiene el arranque sin tocar nada, o null si la base no lo impide. */
    private Resultado detener(InspectorBase.Info info) {
        return switch (info.estado()) {
            case BLOQUEADA -> Resultado.de(Tipo.OCUPADA, Motivo.NINGUNO);
            case SIN_ACCESO -> Resultado.de(Tipo.SIN_ACCESO, Motivo.NINGUNO);
            case LEGIBLE -> info.version() > versionConocida ? Resultado.de(Tipo.VERSION_NUEVA, Motivo.NINGUNO) : null;
            default -> null;
        };
    }

    private Resultado continuarTraslado(InspectorBase.Info vieja, InspectorBase.Info vigente, String id)
            throws IOException, SQLException, Traslado.OcupadaException {
        // Sin identificador legible o con una vieja que no es de la 1.0.0 no hay evidencia: no se toca nada
        if (id == null || !vieja.legible() || vieja.version() > Traslado.VERSION_1_0_0
                || (!vieja.marcada() && !vieja.completa())) {
            return Resultado.de(Tipo.RECUPERACION, Motivo.TRASLADO_INCONSISTENTE);
        }
        boolean vigenteDelTraslado = vigente.legible() && vigente.completa() && id.equals(vigente.idOrigen());
        // El temporal (si quedó) se revisa igual que las bases antes de apartarlo: bloqueado, sin acceso o más nuevo
        // detiene sin tocar nada; una copia completa de otro traslado es evidencia que no cuadra
        InspectorBase.Info temporal = InspectorBase.inspeccionar(carpeta.temporalTraslado());
        Resultado alto = detener(temporal);
        if (alto != null) {
            return alto;
        }
        if (temporal.legible() && temporal.idOrigen() != null && !id.equals(temporal.idOrigen())) {
            return Resultado.de(Tipo.RECUPERACION, Motivo.TRASLADO_INCONSISTENTE);
        }
        if (!vieja.marcada()) {
            // Interrumpido antes de la marca: la vieja es la verdad (el temporal, si quedó, se aparta al repetir)
            if (vigente.estado() == InspectorBase.Estado.NO_EXISTE || vigenteDelTraslado) {
                if (vigenteDelTraslado) {
                    traslado.apartar(carpeta.vigente(), "okzo-traslado-incompleto");
                }
                traslado.trasladar();
                return revisarVigente();
            }
        } else {
            if (vigenteDelTraslado && id.equals(vieja.idTraslado())) {
                traslado.terminar(); // interrumpido justo después de la marca
                return revisarVigente();
            }
            if (vigente.estado() == InspectorBase.Estado.NO_EXISTE && vieja.trasladadaConDatos()
                    && id.equals(vieja.idTraslado())) {
                traslado.deshacerMarca();
                traslado.trasladar();
                return revisarVigente();
            }
        }
        return Resultado.de(Tipo.RECUPERACION, Motivo.TRASLADO_INCONSISTENTE);
    }

    private Resultado usarVigente(InspectorBase.Info vieja, InspectorBase.Info vigente)
            throws IOException, SQLException {
        // Vacía solo vale si OKZO la creó así (instalación nueva o empezar de cero): una base truncada no
        if (!vigente.legible() || !vigente.completa() || (vigente.vacia() && !Files.exists(carpeta.baseNueva()))) {
            return Resultado.de(Tipo.RECUPERACION, Motivo.DANADA);
        }
        boolean otraBase = false;
        switch (vieja.estado()) {
            case NO_EXISTE -> traslado.crearMarcaNueva();
            case LEGIBLE -> {
                if (!vieja.marcada()) {
                    otraBase = cuidarBaseSinMarca(vieja);
                }
            }
            default -> {
                // Ilegible: no es una base que una 1.0.0 pueda usar; se deja como está
            }
        }
        traslado.marcarInstalada();
        return Resultado.lista(carpeta.vigente(), otraBase);
    }

    /**
     * Base sin marca en la ruta vieja con una vigente ya en uso (la creó una copia vieja de OKZO después): sin jefe se
     * marca; con datos no se toca, se anota y se avisa al jefe.
     *
     * @return true si tiene datos (aviso al jefe)
     */
    private boolean cuidarBaseSinMarca(InspectorBase.Info vieja) throws IOException, SQLException {
        if (vieja.version() > Traslado.VERSION_1_0_0) {
            return false; // no es de la 1.0.0: una versión anterior no la usaría; no se toca
        }
        if (!vieja.tieneJefe()) {
            try {
                if (traslado.marcarSinCopia()) {
                    return false;
                }
                // Con el bloqueo ya tenía jefe: se terminó de configurar entre la revisión y el bloqueo
            } catch (Traslado.OcupadaException e) {
                return false; // la tiene abierta otra ventana: se reintenta en el siguiente arranque
            }
        }
        anotarUnaVez("Hay otra base de una versión anterior en " + carpeta.vieja(),
                "modificada " + Files.getLastModifiedTime(carpeta.vieja()) + "; no se tocó");
        return true;
    }

    private Resultado instalarNueva() throws IOException, SQLException {
        prepararBaseVacia();
        CarpetaDatos.sincronizarCarpeta(carpeta.raiz());
        traslado.crearMarcaNueva();
        traslado.marcarInstalada();
        return Resultado.lista(carpeta.vigente(), false);
    }

    /**
     * «Empezar de cero» desde la recuperación (ya confirmado escribiendo «EMPEZAR DE CERO»): aparta la base vigente si
     * la hay (nunca se borra) y prepara una vacía.
     */
    public Resultado empezarDeCero() throws IOException, SQLException {
        if (Files.isDirectory(carpeta.datos())) {
            Traslado.completarApartado(carpeta.datos());
        }
        if (Files.exists(carpeta.vigente())) {
            traslado.apartar(carpeta.vigente(), "okzo-apartada");
        }
        if (Files.exists(carpeta.enCurso())) {
            Files.move(carpeta.enCurso(), carpeta.datos().resolve("traslado-en-curso.apartado"),
                    StandardCopyOption.REPLACE_EXISTING);
        }
        anotarUnaVez(EMPEZO_DE_CERO, "");
        InspectorBase.Info vieja = InspectorBase.inspeccionar(carpeta.vieja());
        prepararBaseVacia();
        boolean otraBase = false;
        if (vieja.estado() == InspectorBase.Estado.NO_EXISTE) {
            traslado.crearMarcaNueva();
        } else if (vieja.legible() && !vieja.marcada()) {
            otraBase = cuidarBaseSinMarca(vieja);
        }
        traslado.marcarInstalada();
        asegurarPrivacidad(carpeta.vigente());
        return Resultado.lista(carpeta.vigente(), otraBase);
    }

    /** Cómo terminó la restauración pendiente en el último {@link #preparar} (instalada o fallida), si hubo. */
    private Restauracion.Instalacion restauracionInstalada;
    /** Restauración aplazada en el último {@link #preparar} (la base actual no se pudo reemplazar), si hubo. */
    private Restauracion.Instalacion restauracionAplazada;

    public Optional<Restauracion.Instalacion> restauracionInstalada() {
        return Optional.ofNullable(restauracionInstalada);
    }

    public boolean hayRestauracionAplazada() {
        return restauracionAplazada != null;
    }

    /** El aviso de arranque que corresponde a una restauración aplazada (la base no se abre). */
    public static Resultado paraAplazo(Restauracion.Estado estado) {
        return switch (estado) {
            case SIN_ACCESO -> Resultado.de(Tipo.SIN_ACCESO, Motivo.NINGUNO);
            case VERSION_NUEVA -> Resultado.de(Tipo.VERSION_NUEVA, Motivo.NINGUNO);
            default -> Resultado.de(Tipo.OCUPADA, Motivo.NINGUNO);
        };
    }

    /**
     * Restauración pendiente (G1c): se instala antes de decidir. La copia restaurada pasa a ser la vigente; un traslado
     * que hubiera quedado a medias deja de importar (su marca se aparta, como al empezar de cero) y queda el rastro de
     * la 1.0.1. Ambas cosas se hacen antes de quitar la marca de la restauración: si se corta, se repiten.
     */
    private void instalarRestauracion() throws IOException {
        restauracionInstalada = null;
        restauracionAplazada = null;
        Restauracion.Instalacion r = Restauracion.instalarSiHay(carpeta.vigente(),
                carpeta.registroRestauraciones(), versionConocida, () -> {
                    if (Files.exists(carpeta.enCurso())) {
                        Files.move(carpeta.enCurso(), carpeta.datos().resolve("traslado-en-curso.apartado"),
                                StandardCopyOption.REPLACE_EXISTING);
                        CarpetaDatos.sincronizarCarpeta(carpeta.datos());
                    }
                    traslado.marcarInstalada();
                }).orElse(null);
        if (r != null && r.aplazada()) {
            restauracionAplazada = r;
        } else {
            restauracionInstalada = r;
        }
    }

    /** La base ya se abrió y tiene su esquema: deja de ser «nueva» (desde aquí, vacía significaría dañada). */
    public void baseAbierta() throws IOException {
        if (Files.deleteIfExists(carpeta.baseNueva())) {
            CarpetaDatos.sincronizarCarpeta(carpeta.datos());
        }
    }

    /** Crea la base vigente vacía y privada, anotando antes que se creó así a propósito ({@code base-nueva}). */
    private void prepararBaseVacia() throws IOException {
        CarpetaDatos.crearPrivada(carpeta.datos());
        Files.writeString(carpeta.baseNueva(), LocalDateTime.now(reloj).toString(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE,
                StandardOpenOption.SYNC);
        Traslado.crearArchivoPrivado(carpeta.vigente());
        CarpetaDatos.sincronizarCarpeta(carpeta.datos());
    }

    /** Tras un traslado: la copia publicada debe ser legible y de una versión que esta OKZO conoce. */
    private Resultado revisarVigente() {
        InspectorBase.Info info = InspectorBase.inspeccionar(carpeta.vigente());
        if (info.legible() && info.version() > versionConocida) {
            return Resultado.de(Tipo.VERSION_NUEVA, Motivo.NINGUNO);
        }
        return info.legible() && info.completa()
                ? Resultado.lista(carpeta.vigente(), false)
                : Resultado.de(Tipo.RECUPERACION, Motivo.DANADA);
    }

    private String leerEnCurso() {
        try {
            String id = Files.readString(carpeta.enCurso(), StandardCharsets.UTF_8).strip();
            return id.isEmpty() ? null : id;
        } catch (IOException e) {
            return null;
        }
    }

    /** Carpetas 700 y base (con su WAL y SHM) 600, donde el sistema lo permite. */
    private void asegurarPrivacidad(Path base) throws IOException {
        CarpetaDatos.privada(carpeta.raiz());
        Path padre = base.toAbsolutePath().getParent();
        if (padre != null && Files.isDirectory(padre)) {
            CarpetaDatos.privada(padre);
        }
        for (String extra : new String[] {"", "-wal", "-shm"}) {
            CarpetaDatos.privado(base.resolveSibling(base.getFileName() + extra));
        }
    }

    /**
     * Anota una línea en el registro de restauraciones si todavía no hay una con la misma clave (el detalle, como una
     * fecha de modificación, puede cambiar sin repetir la línea). «Se empezó de cero» se anota siempre.
     */
    private void anotarUnaVez(String clave, String detalle) throws IOException {
        Path registro = carpeta.registroRestauraciones();
        boolean repetible = EMPEZO_DE_CERO.equals(clave);
        if (!repetible && Files.exists(registro) && Files.readString(registro, StandardCharsets.UTF_8).contains(clave)) {
            return;
        }
        String linea = detalle.isEmpty() ? clave + "." : clave + " (" + detalle + ").";
        Files.writeString(registro, LocalDateTime.now(reloj) + " · " + linea + System.lineSeparator(),
                StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        CarpetaDatos.privado(registro);
    }
}
