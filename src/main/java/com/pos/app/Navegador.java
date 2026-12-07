package com.pos.app;

import com.pos.core.model.Usuario;
import com.pos.core.session.Sesion;
import com.pos.core.tema.Apariencia;
import com.pos.core.tema.GestorTema;
import java.io.IOException;
import java.net.URL;
import java.util.function.BooleanSupplier;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Cambia de pantalla dentro de una sola ventana y les aplica el tema que corresponde:
 * el de la tienda antes de iniciar sesión, el del usuario después.
 */
public final class Navegador {

    private static Stage ventana;
    private static Scene escena;
    /** Panel que quedó atrás al abrir "Apariencia"; se restaura al salir del asistente. */
    private static Parent panelEnEspera;
    /** Control que recibe el foco al volver al panel en espera. */
    private static Node focoAlVolver;
    /**
     * Lo que el panel actual necesita hacer antes de cerrar sesión (p. ej. Caja pausa la venta en curso).
     * Devuelve false si no se pudo y la sesión debe quedarse abierta.
     */
    private static BooleanSupplier antesDeSalir;

    /** Registra la acción a ejecutar antes de cerrar sesión desde el panel actual. */
    public static void alSalir(BooleanSupplier accion) {
        antesDeSalir = accion;
    }

    private Navegador() {
    }

    public static void iniciar(Stage stage) {
        ventana = stage;
        escena = new Scene(new StackPane(), 1200, 760);
        stage.setScene(escena);
        stage.setTitle("OKZO · Punto de venta");
        URL icono = Navegador.class.getResource("/com/pos/imagenes/okzo.png");
        if (icono != null) {
            stage.getIcons().add(new javafx.scene.image.Image(icono.toExternalForm()));
        }
        stage.setMinWidth(1000);
        stage.setMinHeight(640);
    }

    /** Muestra una pantalla con el tema actual. */
    public static void mostrar(Vista vista) {
        escena.setRoot(cargar(vista));
        GestorTema.aplicar(escena, aparienciaActual());
    }

    /**
     * Después de un login correcto: si es la primera vez del usuario abre el asistente
     * de apariencia; si no, aplica su apariencia y abre su panel.
     */
    public static void entrarTrasLogin() {
        if (Sesion.requiereAsistente()) {
            mostrar(Vista.ASISTENTE_APARIENCIA);
        } else {
            entrarAlPanel();
        }
    }

    /** Abre el panel según el rol (Caja o Jefe) con la apariencia del usuario. */
    public static void entrarAlPanel() {
        Usuario usuario = Sesion.usuario();
        GestorTema.aplicarPantalla(ventana, Sesion.apariencia().pantalla());
        antesDeSalir = null; // el panel nuevo registra la suya al cargarse
        mostrar(usuario.esJefe() ? Vista.PANEL_ADMINISTRADOR : Vista.PANEL_TRABAJADOR);
    }

    /** @return true si la sesión se cerró; false si el panel lo impidió (la sesión sigue abierta) */
    public static boolean cerrarSesion() {
        // Con la sesión aún abierta (pausar la venta exige usuario). La acción se conserva hasta que salga
        // bien: si falla (o lanza un error), la sesión sigue abierta y un nuevo intento la repite.
        if (antesDeSalir != null && !antesDeSalir.getAsBoolean()) {
            return false;
        }
        antesDeSalir = null;
        Sesion.cerrar();
        panelEnEspera = null;
        focoAlVolver = null;
        ventana.setFullScreen(false); // el login nunca queda atrapado en pantalla completa
        mostrar(Vista.LOGIN);
        return true;
    }

    /**
     * Abre el asistente de apariencia desde un panel. El panel no se destruye: queda en espera
     * para volver a él tal como estaba (p. ej. con una venta en curso en Caja).
     */
    public static void abrirApariencia() {
        abrirSobrePanel(Vista.ASISTENTE_APARIENCIA, null);
    }

    /**
     * Abre una pantalla completa desde un panel sin destruirlo: queda en espera para {@link #volverAlPanel()}.
     *
     * @param foco control que recibe el foco al volver (o null)
     */
    public static void abrirSobrePanel(Vista vista, Node foco) {
        panelEnEspera = escena.getRoot();
        focoAlVolver = foco;
        mostrar(vista);
    }

    /** Regresa al panel en espera tal como estaba (o abre el panel si no hay uno). */
    public static void volverAlPanel() {
        Node foco = focoAlVolver;
        focoAlVolver = null;
        volverDeApariencia();
        if (foco != null) {
            Platform.runLater(foco::requestFocus);
        }
    }

    /**
     * Sale del asistente (guardando o cancelando). Si se abrió desde un panel, regresa a ese
     * mismo panel con la apariencia vigente de la sesión; si era la primera vez, abre el panel.
     */
    public static void volverDeApariencia() {
        if (panelEnEspera == null) {
            entrarAlPanel();
            return;
        }
        Parent panel = panelEnEspera;
        panelEnEspera = null;
        GestorTema.aplicarPantalla(ventana, Sesion.apariencia().pantalla());
        escena.setRoot(panel);
        GestorTema.aplicar(escena, aparienciaActual());
    }

    /** Vista previa en vivo del asistente: re-tiñe la pantalla actual sin recargarla. */
    public static void previsualizar(Apariencia apariencia) {
        GestorTema.aplicar(escena, apariencia);
    }

    private static Apariencia aparienciaActual() {
        return Sesion.activa() ? Sesion.apariencia() : Apariencia.PREDETERMINADA;
    }

    /** Carga un FXML. Público para que las pruebas verifiquen que todas las vistas cargan. */
    public static Parent cargar(Vista vista) {
        URL recurso = Navegador.class.getResource(vista.ruta());
        if (recurso == null) {
            throw new IllegalStateException("No existe la vista " + vista.ruta());
        }
        try {
            return new FXMLLoader(recurso).load();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo cargar la vista " + vista.ruta(), e);
        }
    }
}
