package com.pos.modulos.comun;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.core.model.Usuario;
import com.pos.core.session.Sesion;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

/** Barra superior de los paneles: tienda, sección, usuario, Apariencia y Cerrar sesión. */
public class BarraSuperiorController {

    @FXML private Label nombreTienda;
    @FXML private Label seccion;
    @FXML private Label usuario;
    @FXML private javafx.scene.layout.VBox raiz;
    @FXML private javafx.scene.layout.HBox fila;
    @FXML private javafx.scene.layout.FlowPane identidad;
    @FXML private javafx.scene.layout.FlowPane acciones;
    @FXML private javafx.scene.control.Button cambiarPantalla;
    @FXML private javafx.scene.control.Button cerrarSesion;
    /** La identidad ocupa sola su fila (las acciones bajaron): lleva fondo de superficie para el contraste. */
    private static final javafx.css.PseudoClass SOLA = javafx.css.PseudoClass.getPseudoClass("sola");
    /** Esta barra está en la caja (no en el panel del jefe). */
    private boolean enCaja;

    @FXML
    private void initialize() {
        Usuario u = Sesion.usuario();
        nombreTienda.setText(Contenedor.configuracion().nombreTienda());
        enCaja = Navegador.vistaEnCarga() != com.pos.app.Vista.PANEL_ADMINISTRADOR;
        usuario.setText(enCaja ? "Le atiende: " + u.nombre() : u.nombre() + " · " + u.rol().etiqueta());
        cerrarSesion.setVisible(!enCaja); // Caja tiene «Salir» en su fila de módulos
        cerrarSesion.setManaged(!enCaja);
        seccion.setVisible(!enCaja); // Caja lo dice en su fila de módulos: aquí se ahorra un renglón
        seccion.setManaged(!enCaja);
        actualizarCambiarPantalla();
        // La caja queda viva toda la sesión: al volver a mostrarse, el botón refleja los permisos de ese momento
        raiz.sceneProperty().addListener((o, antes, ahora) -> {
            if (ahora != null) {
                actualizarCambiarPantalla();
            }
        });
        // Se reacomoda al cambiar el ancho de la ventana, la letra o el nombre de la tienda
        raiz.widthProperty().addListener((o, a, b) -> acomodar());
        nombreTienda.widthProperty().addListener((o, a, b) -> acomodar());
        acciones.widthProperty().addListener((o, a, b) -> acomodar());
    }

    /**
     * El botón para cambiar entre Caja y el panel: en el panel siempre (para volver a Caja); en Caja, solo el jefe (un
     * cajero entra a lo que le permiten con los módulos de Caja).
     */
    private void actualizarCambiarPantalla() {
        boolean mostrar;
        String panel = "Productos";
        try {
            mostrar = !enCaja || Sesion.usuario().esJefe();
            panel = com.pos.modulos.administrador.Seccion.nombreDelPanelDeLaSesion();
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; la caja sigue funcionando
            mostrar = false;
        }
        seccion.setText(enCaja ? "Caja" : panel);
        cambiarPantalla.setText(enCaja ? panel : "F1 Ventas");
        cambiarPantalla.setVisible(mostrar);
        cambiarPantalla.setManaged(mostrar);
    }

    /**
     * Con un nombre de tienda largo (hasta 40 letras) en una ventana chica con letra grande, las acciones no caben a
     * su lado ni acomodándose en varias filas: entonces bajan a una fila propia, debajo del nombre, alineadas a la
     * derecha. La decisión no depende de dónde están, así que no oscila.
     */
    private void acomodar() {
        double disponible = raiz.getWidth() - raiz.snappedLeftInset() - raiz.snappedRightInset();
        double relleno = identidad.snappedLeftInset() + identidad.snappedRightInset();
        if (disponible <= 0) {
            return;
        }
        // El ancho preferido de un FlowPane horizontal es su prefWrapLength: se calcula con el de los textos
        double unaLinea = nombreTienda.prefWidth(-1) + (enCaja ? 0 : identidad.getHgap() + seccion.prefWidth(-1));
        double ancho = unaLinea + relleno <= disponible
                ? unaLinea
                : Math.max(nombreTienda.prefWidth(-1), enCaja ? 0 : seccion.prefWidth(-1)); // la sección baja debajo del nombre
        identidad.setPrefWrapLength(ancho);
        double ocupa = ancho + relleno;
        boolean caben = ocupa + fila.getSpacing() + acciones.minWidth(-1) <= disponible;
        acciones.setPrefWrapLength(caben ? disponible - ocupa - fila.getSpacing() : disponible);
        // Sola en su fila, la identidad llega al extremo derecho del cielo (claro en modo oscuro): lleva fondo
        identidad.pseudoClassStateChanged(SOLA, !caben);
        if (caben && acciones.getParent() != fila) {
            raiz.getChildren().remove(acciones);
            fila.getChildren().add(acciones);
        } else if (!caben && acciones.getParent() == fila) {
            fila.getChildren().remove(acciones);
            raiz.getChildren().add(acciones);
        }
    }

    @FXML
    private void cambiarPantalla() {
        if (enCaja) {
            Navegador.irAlPanel();
        } else {
            Navegador.irACaja();
        }
    }

    @FXML
    private void abrirApariencia() {
        Navegador.abrirApariencia();
    }

    @FXML
    private void cerrarSesion() {
        Navegador.cerrarSesion();
    }
}
