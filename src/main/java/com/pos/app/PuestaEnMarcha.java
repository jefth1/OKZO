package com.pos.app;

import com.pos.core.datos.Arranque;
import com.pos.core.datos.CandadoInstancia;
import com.pos.core.datos.CarpetaDatos;
import com.pos.core.datos.Restauracion;
import com.pos.core.datos.Traslado;
import com.pos.core.db.ConexionBD;
import com.pos.core.db.Migraciones;
import com.pos.core.service.RespaldoService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import javafx.stage.Stage;

/**
 * Orden de arranque de OKZO: candado de una sola instancia → decidir qué base usar ({@link Arranque}) → abrirla
 * (migraciones y servicios) → primera pantalla. Si la base no se puede usar, se explica (aviso de arranque) o se abre
 * la recuperación.
 */
public final class PuestaEnMarcha {

    /** Se conserva mientras OKZO está abierto: el sistema lo suelta al cerrar el proceso. */
    private static CandadoInstancia candado;
    private static Arranque arranque;
    private static Arranque.Motivo motivoRecuperacion = Arranque.Motivo.NINGUNO;
    private static String avisoTitulo = "";
    private static String avisoTexto = "";
    /** Restauración resuelta al arrancar (instalada o fallida), o null. */
    private static Restauracion.Instalacion restauracionInstalada;
    /** Una restauración sigue pendiente porque la base actual no se pudo reemplazar (se dice en el aviso). */
    private static boolean restauracionAplazada;

    private PuestaEnMarcha() {
    }

    /** Arranca OKZO en la ventana ya creada. */
    public static void iniciar(Stage stage) {
        String personalizada = System.getProperty("okzo.db");
        CarpetaDatos carpeta = CarpetaDatos.predeterminada();
        Path rutaCandado = personalizada != null ? Path.of(personalizada + ".lock") : carpeta.candado();
        Arranque.Resultado resultado = null;
        try {
            candado = CandadoInstancia.tomar(rutaCandado);
            if (candado == null) {
                avisar("OKZO ya está abierto",
                        "Ya hay una ventana de OKZO abierta en esta computadora. Búscala en la barra de tareas y "
                                + "sigue trabajando ahí.");
            } else {
                Actualizaciones.alArrancar();
                int version = Migraciones.versionMasReciente();
                if (personalizada != null) {
                    Path base = Path.of(personalizada).toAbsolutePath();
                    Restauracion.Instalacion r = instalarRestauracionJuntoA(base, version);
                    resultado = r != null && r.aplazada() ? Arranque.paraAplazo(r.estado())
                            : Arranque.paraRuta(base, version);
                } else {
                    arranque = new Arranque(carpeta, version, Clock.systemDefaultZone());
                    resultado = arranque.preparar();
                    arranque.restauracionInstalada().ifPresent(r -> restauracionInstalada = r);
                    restauracionAplazada = arranque.hayRestauracionAplazada();
                }
            }
        } catch (IOException | SQLException e) {
            e.printStackTrace(); // el detalle técnico (con rutas) solo a la consola
            avisar("No se pudieron preparar los datos de OKZO",
                    "Revisa que la computadora tenga espacio libre en el disco y vuelve a abrir OKZO. No se borró "
                            + "nada. Si sigue pasando, pide ayuda a quien instaló OKZO.");
        }
        if (resultado != null) {
            switch (resultado.tipo()) {
                case LISTA -> abrir(resultado);
                case RECUPERACION -> {
                    motivoRecuperacion = resultado.motivo();
                    Navegador.mostrar(Vista.RECUPERACION);
                }
                case OCUPADA -> avisar("Hay otra ventana de OKZO usando los datos",
                        "Una versión anterior de OKZO (u otra ventana) tiene abiertos los datos de la tienda. Ciérrala, "
                                + "deja de usar la versión anterior y vuelve a abrir OKZO. No se cambió nada.");
                case SIN_ACCESO -> avisar("OKZO no tiene permiso para leer sus datos",
                        "La computadora no deja a OKZO leer los datos de la tienda. Entra con la misma cuenta de "
                                + "siempre o pide ayuda a quien instaló OKZO para revisar los permisos. No se borró nada.");
                case VERSION_NUEVA -> avisar("Estos datos son de una versión más nueva de OKZO",
                        "Los datos de la tienda los guardó una versión más nueva de OKZO. Instala esa versión (o una "
                                + "más reciente) para seguir. Esta versión no tocó nada.");
            }
        }
        stage.setMaximized(true);
        stage.show();
    }

    /** Ruta de {@code -Dokzo.db} (pruebas): la restauración pendiente y su registro van junto a la base. */
    private static Restauracion.Instalacion instalarRestauracionJuntoA(Path base, int version) throws IOException {
        Path carpetaBase = base.getParent();
        if (!Files.isDirectory(carpetaBase)) {
            return null;
        }
        Traslado.completarApartado(carpetaBase);
        Restauracion.Instalacion r = Restauracion.instalarSiHay(base, carpetaBase.resolve("restauraciones.log"),
                version, () -> { }).orElse(null);
        if (r != null && r.aplazada()) {
            restauracionAplazada = true;
        } else {
            restauracionInstalada = r;
        }
        return r;
    }

    /**
     * Restauración resuelta en este arranque, si hubo; se entrega una sola vez (aviso del login o de la recuperación).
     */
    public static java.util.Optional<Restauracion.Instalacion> tomarRestauracionInstalada() {
        Restauracion.Instalacion r = restauracionInstalada;
        restauracionInstalada = null;
        return java.util.Optional.ofNullable(r);
    }

    /** Texto para avisar cómo terminó una restauración (instalada o no). */
    public static String avisoDeRestauracion(Restauracion.Instalacion r) {
        if (!r.instalada()) {
            return r.carpeta() == null
                    ? "No se pudo instalar el respaldo: la copia que esperaba ya no estaba. Elige el respaldo otra vez."
                    : "No se pudo instalar el respaldo. OKZO guardó la copia que falló como «"
                            + r.carpeta().getFileName() + "». Elige otro respaldo.";
        }
        return r.carpeta() == null ? "Se restauró el respaldo. Entra para revisar."
                : "Se restauró el respaldo. Los datos que había se guardaron aparte en la carpeta «"
                        + r.carpeta().getFileName() + "». Entra para revisar.";
    }

    /** Ruta de la base vigente (la restauración se prepara junto a ella y ahí se instala). */
    public static Path rutaBase() {
        String personalizada = System.getProperty("okzo.db");
        return personalizada != null ? Path.of(personalizada).toAbsolutePath() : CarpetaDatos.predeterminada().vigente();
    }

    /** Por qué se mostró la recuperación. */
    public static Arranque.Motivo motivoRecuperacion() {
        return motivoRecuperacion;
    }

    public static String avisoTitulo() {
        return avisoTitulo;
    }

    public static String avisoTexto() {
        return avisoTexto;
    }

    /** Carpeta de respaldos: {@code ~/.okzo/respaldos}, o junto a la base con {@code -Dokzo.db}. */
    public static Path carpetaRespaldos() {
        String personalizada = System.getProperty("okzo.db");
        return personalizada != null ? Path.of(personalizada).toAbsolutePath().getParent().resolve("respaldos")
                : CarpetaDatos.predeterminada().respaldos();
    }

    /** Carpeta donde están los archivos (para mostrarla en la recuperación, que es para encontrarlos). */
    public static Path carpetaDatos() {
        String personalizada = System.getProperty("okzo.db");
        return personalizada != null ? Path.of(personalizada).toAbsolutePath().getParent()
                : CarpetaDatos.predeterminada().raiz();
    }

    /**
     * «Empezar de cero» (ya confirmado): aparta la base que no se pudo usar y abre una tienda vacía (asistente inicial).
     */
    public static void empezarDeCero() throws IOException, SQLException {
        Arranque.Resultado resultado;
        if (arranque != null) {
            resultado = arranque.empezarDeCero();
        } else {
            // Ruta de -Dokzo.db (pruebas): se aparta el archivo y se usa la misma ruta vacía
            Path base = Path.of(System.getProperty("okzo.db")).toAbsolutePath();
            if (Files.exists(base)) {
                new Traslado(new CarpetaDatos(base.getParent()), Clock.systemDefaultZone()).apartar(base, "okzo-apartada");
            }
            resultado = Arranque.paraRuta(base, Migraciones.versionMasReciente());
        }
        abrir(resultado);
    }

    private static void abrir(Arranque.Resultado resultado) {
        Path respaldos = carpetaRespaldos();
        java.util.Optional<RespaldoService.Respaldo> previo;
        try {
            // Antes de migrar (la ruta normal activa WAL y aplica migraciones): copia verificada de la base vieja
            previo = RespaldoService.antesDeActualizar(resultado.base(), respaldos, Clock.systemDefaultZone());
        } catch (RespaldoService.RespaldoFallidoException e) {
            e.printStackTrace();
            avisar("No se pudo respaldar antes de actualizar",
                    "Antes de actualizar los datos de la tienda, OKZO guarda una copia, y esta vez no pudo. No se cambió "
                            + "nada. Revisa que haya espacio libre en el disco y vuelve a abrir OKZO. Si sigue pasando, "
                            + "pide ayuda a quien instaló OKZO.");
            return;
        }
        Contenedor.inicializar(new ConexionBD(resultado.base()), respaldos);
        // Ya migrada, la base puede anotar la copia previa: cuenta como respaldo confirmado de los cortes que contiene
        previo.ifPresent(r -> Contenedor.respaldos().anotarAntesDeActualizar(r));
        if (arranque != null) {
            try {
                arranque.baseAbierta(); // ya tiene su esquema: desde aquí, vacía significaría dañada
            } catch (IOException e) {
                e.printStackTrace(); // sin consecuencia para hoy: se reintenta en el siguiente arranque
            }
        }
        Contenedor.anotarOtraBaseAnterior(resultado.otraBaseAnterior());
        boolean primeraVez = Contenedor.configuracion().requiereConfiguracionInicial();
        Navegador.mostrar(primeraVez ? Vista.CONFIGURACION_INICIAL : Vista.LOGIN);
    }

    /** Muestra el aviso de arranque (pantalla con el tema de la tienda y una sola acción: salir). */
    static void avisar(String titulo, String texto) {
        anotarAviso(titulo, restauracionAplazada ? texto + " El respaldo que elegiste para restaurar sigue esperando: "
                + "se instalará al abrir OKZO cuando esto se resuelva." : texto);
        Navegador.mostrar(Vista.AVISO_ARRANQUE);
    }

    /** Texto que mostrará la pantalla de aviso (separado para las capturas de prueba). */
    static void anotarAviso(String titulo, String texto) {
        avisoTitulo = titulo;
        avisoTexto = texto;
    }
}
