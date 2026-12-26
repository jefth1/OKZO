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
    /**
     * Cambios en segundo plano que no deben cortarse a la mitad (p. ej. cambiar una contraseña o desactivar a
     * alguien): mientras haya alguno, ni la X ni «Cerrar sesión» proceden. La pantalla que lo pidió muestra su
     * estado («Guardando…»). Solo se toca desde el hilo de la pantalla.
     */
    private static int sinCortar;
    static final String AVISO_SIN_CORTAR = "Se está guardando un cambio de acceso (PIN, contraseña o baja de un "
            + "usuario). Espera unos segundos y vuelve a intentar salir.";
    /** Cómo se avisa, en la pantalla actual, que no se puede salir todavía (las pruebas lo sustituyen). */
    static java.util.function.Consumer<String> avisarQueNoSePuedeSalir = Navegador::alerta;
    /** La alerta de espera abierta, si la hay: se retira sola cuando termina el último cambio en curso. */
    private static javafx.scene.control.Alert alertaDeEspera;
    /**
     * La caja y el panel quedan vivos al cambiar entre ellos (como con Apariencia): la caja conserva su ticket y el
     * panel del jefe su sección. Se descartan al cerrar sesión o al volver a entrar al panel. El panel de un cajero
     * (solo las secciones que el jefe le permite) se vuelve a armar cada vez: así refleja sus permisos de ese momento.
     */
    private static Parent cajaGuardada;
    private static Parent panelGuardado;
    /** Vista que se está cargando (la barra superior lo usa para saber si está en la caja o en el panel). */
    private static Vista enCarga;
    /** Propiedad de una raíz con lo que debe correr al volver a mostrarse (p. ej. refrescar la sección). */
    public static final String AL_VOLVER = "okzo.alVolver";
    /** Propiedad de la raíz del panel: cómo abrir una sección ({@code Consumer<Seccion>}). */
    public static final String IR_A = "okzo.irA";
    private static Vista mostrada;
    /** Mensaje que el login muestra una vez al abrirse (p. ej. «tu contraseña cambió»). */
    private static String avisoParaElLogin;

    /** Registra la acción a ejecutar antes de cerrar sesión desde el panel actual. */
    public static void alSalir(BooleanSupplier accion) {
        antesDeSalir = accion;
    }

    private Navegador() {
    }

    public static void iniciar(Stage stage) {
        ventana = stage;
        escena = new Scene(new StackPane(), 1200, 760);
        com.pos.modulos.comun.TeclaSostenida.cuidar(escena);
        stage.setScene(escena);
        stage.setTitle("OKZO · Punto de venta");
        URL icono = Navegador.class.getResource("/com/pos/imagenes/okzo.png");
        if (icono != null) {
            stage.getIcons().add(new javafx.scene.image.Image(icono.toExternalForm()));
        }
        stage.setMinWidth(1000);
        stage.setMinHeight(640);
        // Cerrar la ventana (X, Alt+F4) sigue la misma ruta que «Cerrar sesión»: la venta en pantalla queda en pausa.
        // Si no se puede guardar, la ventana no se cierra (no hay salida que descarte la venta: eso es cancelar).
        stage.setOnCloseRequest(e -> {
            if (!guardarAntesDeCerrar()) {
                e.consume();
            }
        });
    }

    /**
     * Antes de cerrar la ventana: corre la acción del panel (Caja pausa la venta). Si no se pudo, regresa al panel
     * que la registró (si había una pantalla encima, como Apariencia), donde está el aviso de qué hacer.
     *
     * @return true si la ventana puede cerrarse
     */
    static boolean guardarAntesDeCerrar() {
        if (sinCortar > 0) {
            avisarQueNoSePuedeSalir.accept(AVISO_SIN_CORTAR); // un cambio en curso: se cierra cuando termine
            return false;
        }
        boolean listo;
        try {
            listo = antesDeSalir == null || antesDeSalir.getAsBoolean();
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; la venta sigue en pantalla
            listo = false;
        }
        if (!listo) {
            irADondeEstaElAviso();
        }
        return listo;
    }

    /** Muestra una pantalla con el tema actual. */
    public static void mostrar(Vista vista) {
        escena.setRoot(cargar(vista));
        GestorTema.aplicar(escena, aparienciaActual());
        mostrada = vista;
    }

    /** La última pantalla completa que se mostró (la usa la comprobación de arranque del paquete). */
    public static Vista mostrada() {
        return mostrada;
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
        cajaGuardada = null;
        panelGuardado = null;
        mostrar(usuario.esJefe() ? Vista.PANEL_ADMINISTRADOR : Vista.PANEL_TRABAJADOR);
    }

    /**
     * Del panel a la caja (la del jefe, con su propia cuenta, o la del cajero). El panel queda en espera tal como
     * estaba; la caja se crea la primera vez y después conserva su ticket.
     */
    public static void irACaja() {
        if (escena.getRoot() != cajaGuardada) {
            panelGuardado = escena.getRoot();
        }
        if (cajaGuardada == null) {
            cajaGuardada = cargar(Vista.PANEL_TRABAJADOR); // registra su acción al salir (pausar la venta)
        }
        ponerRaiz(cajaGuardada);
    }

    /**
     * De la caja al panel (el del jefe, o el del cajero con sus secciones permitidas); la caja queda en espera con su
     * ticket.
     */
    public static void irAlPanel() {
        if (escena.getRoot() != panelGuardado) {
            cajaGuardada = escena.getRoot();
        }
        if (panelGuardado == null || !Sesion.usuario().esJefe()) {
            panelGuardado = cargar(Vista.PANEL_ADMINISTRADOR);
        }
        ponerRaiz(panelGuardado);
    }

    /** Al panel, directo a una sección. */
    @SuppressWarnings("unchecked")
    public static void irAlPanel(com.pos.modulos.administrador.Seccion seccion) {
        irAlPanel();
        if (panelGuardado.getProperties().get(IR_A) instanceof java.util.function.Consumer<?> irA) {
            ((java.util.function.Consumer<com.pos.modulos.administrador.Seccion>) irA).accept(seccion);
        }
    }

    /** Muestra una raíz que ya existía, con el tema vigente, y corre lo que tenga para cuando vuelve. */
    private static void ponerRaiz(Parent raiz) {
        escena.setRoot(raiz);
        GestorTema.aplicar(escena, aparienciaActual());
        // El jefe pudo renombrar la tienda en la otra pantalla
        if (raiz.lookup("#nombreTienda") instanceof javafx.scene.control.Label marca) {
            try {
                marca.setText(Contenedor.configuracion().nombreTienda());
            } catch (RuntimeException e) {
                e.printStackTrace(); // se queda el nombre que ya mostraba
            }
        }
        if (raiz.getProperties().get(AL_VOLVER) instanceof Runnable alVolver) {
            try {
                alVolver.run();
            } catch (RuntimeException e) {
                // La pantalla ya cambió con lo que tenía; si la actualización falla, se sigue viendo y usando
                e.printStackTrace();
            }
        }
    }

    /**
     * Si no se pudo salir porque la venta no se guardó, se lleva al usuario a donde está el aviso: lo que había
     * debajo de Apariencia y, si el jefe estaba en su panel con la caja en espera, a la caja.
     */
    private static void irADondeEstaElAviso() {
        try {
            if (panelEnEspera != null) {
                volverAlPanel();
            }
            if (cajaGuardada != null && escena.getRoot() != cajaGuardada) {
                irACaja();
            }
        } catch (RuntimeException e) {
            e.printStackTrace(); // la salida ya se rechazó: no llegar al aviso no debe cerrar la ventana
        }
    }

    /** @return la vista que se está cargando en este momento (o null) */
    public static Vista vistaEnCarga() {
        return enCarga;
    }

    /** @return true si la sesión se cerró; false si el panel lo impidió (la sesión sigue abierta) */
    public static boolean cerrarSesion() {
        return cerrarSesion(null);
    }

    /**
     * Cierra la sesión (por la misma ruta que pausa la venta) y deja un aviso para el login.
     *
     * @param aviso lo que el login dice al abrirse (o null)
     * @return true si la sesión se cerró; false si el panel lo impidió (la sesión sigue abierta)
     */
    public static boolean cerrarSesion(String aviso) {
        if (sinCortar > 0) {
            avisarQueNoSePuedeSalir.accept(AVISO_SIN_CORTAR); // un cambio en curso: se sale cuando termine
            return false;
        }
        // Con la sesión aún abierta (pausar la venta exige usuario). La acción se conserva hasta que salga
        // bien: si falla (o lanza un error), la sesión sigue abierta y un nuevo intento la repite.
        boolean listo;
        try {
            listo = antesDeSalir == null || antesDeSalir.getAsBoolean();
        } catch (RuntimeException e) {
            e.printStackTrace(); // como con la X: la venta sigue en pantalla y la sesión abierta
            listo = false;
        }
        if (!listo) {
            irADondeEstaElAviso();
            return false;
        }
        antesDeSalir = null;
        Sesion.cerrar();
        panelEnEspera = null;
        cajaGuardada = null;
        panelGuardado = null;
        focoAlVolver = null;
        ventana.setFullScreen(false); // el login nunca queda atrapado en pantalla completa
        avisoParaElLogin = aviso;
        mostrar(Vista.LOGIN);
        return true;
    }

    /**
     * Marca el inicio de un cambio que no debe cortarse (ver {@link #sinCortar}).
     *
     * @return lo que hay que correr al terminar (bien o mal); correrlo más de una vez no hace nada
     */
    public static Runnable trabajoQueNoSeCorta() {
        sinCortar++;
        boolean[] terminado = {false};
        return () -> {
            if (!terminado[0]) {
                terminado[0] = true;
                sinCortar--;
                if (sinCortar == 0 && alertaDeEspera != null) {
                    alertaDeEspera.close(); // el aviso ya caducó: no queda encima (p. ej. del login)
                    alertaDeEspera = null;
                }
            }
        };
    }

    /** Aviso sobre la ventana, sea cual sea la pantalla (puede ser otra sección distinta de la que guarda). */
    private static void alerta(String texto) {
        if (alertaDeEspera != null) {
            return; // ya está a la vista: no se apilan
        }
        javafx.scene.control.Alert alerta = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION,
                texto);
        alertaDeEspera = alerta;
        alerta.setOnHidden(e -> {
            if (alertaDeEspera == alerta) {
                alertaDeEspera = null;
            }
        });
        alerta.setHeaderText("Un momento");
        if (ventana != null && ventana.getScene() != null && ventana.getScene().getWindow() != null) {
            alerta.initOwner(ventana);
        }
        alerta.show();
    }

    /** El aviso pendiente para el login (se entrega una sola vez). */
    public static java.util.Optional<String> tomarAvisoParaElLogin() {
        String aviso = avisoParaElLogin;
        avisoParaElLogin = null;
        return java.util.Optional.ofNullable(aviso);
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
        Vista anterior = enCarga;
        enCarga = vista;
        try {
            return new FXMLLoader(recurso).load();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo cargar la vista " + vista.ruta(), e);
        } finally {
            enCarga = anterior;
        }
    }
}
