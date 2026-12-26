package com.pos.modulos.administrador;

import com.pos.core.session.Sesion;
import com.pos.core.tema.Opciones.Navegacion;
import com.pos.core.util.Controles;
import com.pos.app.Contenedor;
import com.pos.modulos.administrador.secciones.ConfiguracionSeccion;
import com.pos.modulos.administrador.secciones.DineroSeccion;
import com.pos.modulos.administrador.secciones.DirectorioSeccion;
import com.pos.modulos.administrador.secciones.UsuariosSeccion;
import com.pos.modulos.administrador.secciones.InicioSeccion;
import com.pos.modulos.administrador.secciones.ProductosSeccion;
import com.pos.modulos.administrador.secciones.ProveedoresSeccion;
import com.pos.modulos.administrador.secciones.ReportesSeccion;
import com.pos.modulos.administrador.secciones.CortesSeccion;
import com.pos.modulos.administrador.secciones.VistaSeccion;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.Dialogo;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Panel del jefe. La navegación sigue su preferencia de apariencia: menú lateral, pestañas o
 * tarjetas (en Inicio). Cada sección es una {@link VistaSeccion}; los diálogos se abren como capas
 * sobre el panel, igual que en Caja.
 */
public class PanelAdministradorController implements PanelJefe {

    @FXML private BorderPane raiz;
    @FXML private StackPane capas;
    @FXML private BorderPane base;

    private final ToggleGroup grupo = new ToggleGroup();
    private final Map<Seccion, ToggleButton> botones = new EnumMap<>(Seccion.class);
    private final Map<Seccion, VistaSeccion> vistas = new EnumMap<>(Seccion.class);
    private Navegacion navegacion;
    private VistaSeccion actual;
    /** Despliega las secciones que se abren de vez en cuando; null si no hay (un cajero) o si navega con tarjetas. */
    private com.pos.modulos.comun.Desglose masSecciones;
    /** Lo que ve quien tiene la sesión: el jefe todo; un cajero, las secciones que el jefe le permite. */
    private java.util.List<Seccion> permitidas;

    @FXML
    private void initialize() {
        boolean jefe = Sesion.usuario().esJefe();
        permitidas = Seccion.permitidas(jefe, Contenedor.permisos().deLaSesion());
        navegacion = Sesion.apariencia() == null ? Navegacion.MENU_LATERAL : Sesion.apariencia().navegacion();
        if (!jefe && navegacion == Navegacion.TARJETAS) {
            navegacion = Navegacion.MENU_LATERAL; // las tarjetas viven en Inicio, que es del jefe
        }
        if (navegacion != Navegacion.TARJETAS) {
            construirNavegacion();
        }
        // Atajos de la sección visible, solo si no hay un diálogo encima
        raiz.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (capas.getChildren().size() != 1) {
                return;
            }
            Seccion otra = seccionDe(e);
            if (e.getCode() == KeyCode.F1) { // a ventas, que conserva su ticket
                e.consume();
                com.pos.app.Navegador.irACaja();
            } else if (otra != null) {
                e.consume();
                irA(otra);
            } else if (actual != null && (e.getCode() == KeyCode.F9 && actual.alternarVerMas() || actual.atajo(e))) {
                e.consume();
            }
        });
        if (!permitidas.isEmpty()) {
            irA(permitidas.get(0)); // el jefe empieza en Inicio; un cajero, en su primera sección
        } else {
            javafx.scene.control.Label sinSecciones = new javafx.scene.control.Label("El jefe ya no te permite ver "
                    + "productos ni proveedores. Vuelve a Caja con F1.");
            sinSecciones.setWrapText(true);
            sinSecciones.getStyleClass().add("mensaje-error");
            base.setCenter(sinSecciones);
        }
        raiz.getProperties().put(com.pos.app.Navegador.IR_A, (Consumer<Seccion>) this::irA);
        // Al volver de la caja: lo que se vendió o cambió mientras tanto se ve en la sección actual
        raiz.getProperties().put(com.pos.app.Navegador.AL_VOLVER, (Runnable) () -> {
            if (actual != null) {
                actual.alVolver();
                Platform.runLater(() -> Controles.enfocar(raiz, actual.enfoqueInicial()));
            }
        });
    }

    /** Las mismas teclas que en Caja (F3 y F4 abren Productos). */
    private static Seccion seccionDe(KeyEvent e) {
        if (e.isShortcutDown() && !e.isAltDown()) {
            return e.getCode() == KeyCode.D ? Seccion.PROVEEDORES : e.getCode() == KeyCode.G ? Seccion.CONFIGURACION : null;
        }
        return switch (e.getCode()) {
            case F2 -> Seccion.CLIENTES;
            case F3, F4 -> Seccion.PRODUCTOS;
            default -> null;
        };
    }

    private void construirNavegacion() {
        Pane contenedor = navegacion == Navegacion.MENU_LATERAL ? new VBox() : new HBox();
        contenedor.getStyleClass().add(navegacion == Navegacion.MENU_LATERAL ? "nav-lateral" : "nav-pestanas");
        java.util.List<Node> deVezEnCuando = new java.util.ArrayList<>();
        for (Seccion s : permitidas) {
            ToggleButton b = new ToggleButton(s.titulo());
            b.getStyleClass().add("nav-item");
            b.setToggleGroup(grupo);
            if (!s.tecla().isEmpty()) {
                BotonTecla.ponerEn(b, s.tecla());
            }
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> irA(s));
            botones.put(s, b);
            if (s.deVezEnCuando()) {
                deVezEnCuando.add(b);
            } else {
                contenedor.getChildren().add(b);
            }
        }
        if (!deVezEnCuando.isEmpty()) {
            masSecciones = new com.pos.modulos.comun.Desglose("MENU", "Más", "Menos");
            masSecciones.setMaxWidth(Double.MAX_VALUE);
            contenedor.getChildren().add(masSecciones);
            contenedor.getChildren().addAll(deVezEnCuando);
            masSecciones.nodos(deVezEnCuando.toArray(Node[]::new));
        }
        Controles.evitarDeseleccion(grupo);
        // Desplazable: con letra grande en un monitor chico, ninguna sección queda fuera de alcance
        ScrollPane desplazable = new ScrollPane(contenedor);
        desplazable.getStyleClass().addAll("nav-desplazable", navegacion == Navegacion.MENU_LATERAL
                ? "nav-desplazable-lateral" : "nav-desplazable-pestanas");
        if (navegacion == Navegacion.MENU_LATERAL) {
            desplazable.setFitToWidth(true);
            desplazable.setFitToHeight(true);
            desplazable.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            base.setLeft(desplazable);
        } else {
            desplazable.setFitToHeight(true);
            desplazable.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            base.setTop(desplazable);
        }
    }

    @Override
    public void irA(Seccion seccion) {
        irA(seccion, v -> { });
    }

    @Override
    public void irA(Seccion seccion, Consumer<VistaSeccion> preparar) {
        if (!permitidas.contains(seccion)) {
            return; // una sección del jefe (p. ej. «Configuración» desde un aviso) no se abre en el panel del cajero
        }
        VistaSeccion vista = vistas.computeIfAbsent(seccion, this::crear);
        preparar.accept(vista);
        actual = vista;
        // Desplazable: con letra grande en un monitor chico la sección se desplaza en vez de aplastar sus
        // listas (fitToHeight deja que las tablas crezcan cuando sí hay espacio)
        ScrollPane desplazable = new ScrollPane(vista);
        desplazable.setFitToWidth(true);
        desplazable.setFitToHeight(true);
        desplazable.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        desplazable.getStyleClass().add("seccion-desplazable");
        base.setCenter(desplazable);
        ToggleButton boton = botones.get(seccion);
        if (boton != null) {
            if (masSecciones != null && seccion.deVezEnCuando()) {
                masSecciones.abrirPorAhora(); // dónde está siempre se ve en el menú
            }
            boton.setSelected(true);
        }
        vista.alMostrar();
        Platform.runLater(() -> Controles.enfocar(raiz, vista.enfoqueInicial()));
    }

    private VistaSeccion crear(Seccion seccion) {
        return switch (seccion) {
            case INICIO -> new InicioSeccion(this);
            case PRODUCTOS -> new ProductosSeccion(this);
            case USUARIOS -> new UsuariosSeccion(this);
            case PROVEEDORES -> new ProveedoresSeccion(this);
            case DINERO -> new DineroSeccion(this);
            case CLIENTES -> new DirectorioSeccion(this, seccion, Contenedor.clientes(), "cliente", "clientes");
            case CONFIGURACION -> new ConfiguracionSeccion(this);
            case REPORTES -> new ReportesSeccion(this);
            case CORTES -> new CortesSeccion(this);
        };
    }

    @Override
    public <T> void mostrar(Dialogo<T> dialogo, Consumer<T> alAceptar) {
        // Con un diálogo abierto, la barra superior tampoco recibe foco ni clics (igual que en Caja)
        raiz.getTop().setDisable(true);
        VistaSeccion seccion = actual;
        dialogo.alCerrar(() -> {
            if (capas.getChildren().size() == 1) {
                raiz.getTop().setDisable(false);
                // El foco vuelve a la sección (la lista, si tiene algo elegido)
                Platform.runLater(() -> seccion.enfoqueTrasDialogo().requestFocus());
            }
        }).mostrar(capas, alAceptar);
    }

    @Override
    public boolean conTarjetas() {
        return navegacion == Navegacion.TARJETAS;
    }
}
