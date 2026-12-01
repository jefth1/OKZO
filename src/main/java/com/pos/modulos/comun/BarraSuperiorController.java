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

    @FXML
    private void initialize() {
        Usuario u = Sesion.usuario();
        nombreTienda.setText(Contenedor.configuracion().nombreTienda());
        seccion.setText(u.esJefe() ? "Panel del jefe" : "Caja");
        usuario.setText(u.nombre() + " · " + u.rol().etiqueta());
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
