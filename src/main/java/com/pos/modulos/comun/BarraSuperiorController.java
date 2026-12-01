package com.pos.modulos.comun;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.app.Vista;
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
        Navegador.mostrar(Vista.ASISTENTE_APARIENCIA);
    }

    @FXML
    private void cerrarSesion() {
        Navegador.cerrarSesion();
    }
}
