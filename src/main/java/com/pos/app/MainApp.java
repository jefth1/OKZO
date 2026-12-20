package com.pos.app;

import com.pos.core.service.ValidacionException;
import javafx.application.Application;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

/**
 * Punto de entrada de OKZO.
 *
 * <p>Orden de arranque ({@link PuestaEnMarcha}): una sola instancia → qué base usar (traslado, versión, recuperación)
 * → servicios → primera pantalla. Si todavía no hay un jefe registrado se abre la configuración inicial; si no, el login.
 */
public class MainApp extends Application {

    @Override
    public void start(Stage stage) {
        // Errores no previstos: el detalle técnico va a la consola; al usuario, un mensaje claro
        // sin rutas ni SQL. Las reglas de negocio (ValidacionException) sí se muestran tal cual.
        Thread.currentThread().setUncaughtExceptionHandler((hilo, error) -> {
            error.printStackTrace();
            Throwable causa = error;
            while (causa.getCause() != null && !(causa instanceof ValidacionException)) {
                causa = causa.getCause();
            }
            String texto = causa instanceof ValidacionException
                    ? causa.getMessage()
                    : "No se pudo completar la operación. Intenta de nuevo; si el problema sigue, avisa al jefe.";
            Alert alerta = new Alert(Alert.AlertType.ERROR, texto);
            alerta.setHeaderText("Algo salió mal");
            alerta.show();
        });

        java.util.Optional<java.nio.file.Path> actualizacion = archivoDeComprobacion("--comprobar-actualizacion=");
        java.util.Optional<java.nio.file.Path> comprobacion = archivoDeComprobacion("--comprobar-arranque=").or(() -> actualizacion);
        if (comprobacion.isPresent() && (System.getProperty("okzo.db") != null || java.nio.file.Files.exists(
                java.nio.file.Path.of(System.getProperty("user.home"), ".okzo")))) {
            // La prueba solo corre en una carpeta de datos vacía y sin base elegida (-Dokzo.db): nunca traslada ni
            // migra los datos de una tienda
            terminarComprobacion(comprobacion.get(), "FALLA ya hay una carpeta .okzo en " + System.getProperty("user.home")
                    + " o se eligió una base con -Dokzo.db", 3);
            return;
        }
        Navegador.iniciar(stage);
        PuestaEnMarcha.iniciar(stage);
        if (actualizacion.isPresent()) {
            comprobarActualizacion(actualizacion.get());
        } else if (comprobacion.isPresent()) {
            comprobarArranque(comprobacion.get());
        } else {
            Actualizaciones.vigilar(getHostServices()::showDocument);
        }
    }

    /** El archivo donde va el resultado, si se pidió esa prueba del paquete ({@code <prefijo><archivo>}). */
    private java.util.Optional<java.nio.file.Path> archivoDeComprobacion(String prefijo) {
        return getParameters().getRaw().stream().filter(a -> a.startsWith(prefijo)).findFirst()
                .map(a -> java.nio.file.Path.of(a.substring(prefijo.length())));
    }

    /**
     * {@code --comprobar-arranque=<archivo>}: la prueba del paquete en el flujo de GitHub. Abre OKZO como siempre (con
     * su Java incluido, sus módulos y una carpeta de datos nueva), espera 2 segundos, escribe en el archivo qué
     * pantalla quedó («OK CONFIGURACION_INICIAL» en una computadora nueva) y cierra. Si el arranque falla, el archivo
     * no dice OK.
     */
    private static void comprobarArranque(java.nio.file.Path archivo) {
        javafx.animation.PauseTransition espera = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(2));
        espera.setOnFinished(e -> {
            Vista vista = Navegador.mostrada();
            boolean bien = vista == Vista.CONFIGURACION_INICIAL;
            terminarComprobacion(archivo, (bien ? "OK " : "FALLA ") + vista, bien ? 0 : 2);
        });
        espera.play();
    }

    /**
     * {@code --comprobar-actualizacion=<archivo>}: busca, descarga y deja instalándose la versión que ofrezca
     * {@code -Dokzo.actualizaciones} (un servidor de esta misma computadora), escribe «OK versión» y cierra. Que después
     * se instaló y se volvió a abrir lo dice {@code actualizaciones.log}.
     */
    private static void comprobarActualizacion(java.nio.file.Path archivo) {
        com.pos.modulos.comun.SegundoPlano.ejecutar(() -> {
            try {
                return Actualizaciones.comprobar();
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }, version -> terminarComprobacion(archivo, "OK " + version, 0), e -> {
            e.printStackTrace();
            terminarComprobacion(archivo, "FALLA " + e.getMessage(), 2);
        });
    }

    /**
     * Escribe el resultado en un archivo NUEVO (nunca sobrescribe: si por error se indicara una base o un respaldo,
     * queda intacto) y cierra. Si el archivo ya existe o no se puede escribir, lo dice en la consola y sale con 4.
     */
    private static void terminarComprobacion(java.nio.file.Path archivo, String resultado, int codigo) {
        System.out.println("Comprobación del paquete: " + resultado);
        try {
            java.nio.file.Files.writeString(archivo, resultado + System.lineSeparator(),
                    java.nio.file.StandardOpenOption.CREATE_NEW, java.nio.file.StandardOpenOption.WRITE);
        } catch (java.io.IOException ex) {
            System.err.println("No se pudo crear el archivo de resultado (debe ser nuevo): " + archivo);
            System.exit(4);
        }
        if (codigo == 0) {
            javafx.application.Platform.exit(); // como al cerrar la ventana: si algo dejara vivo el proceso, se nota aquí
        } else {
            System.exit(codigo);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
