package com.pos.modulos.login;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.app.Vista;
import com.pos.core.service.ConfiguracionService;
import com.pos.core.service.ConfiguracionService.CajeroNuevo;
import com.pos.core.service.ConfiguracionService.DatosConfiguracionInicial;
import com.pos.core.service.Secretos;
import com.pos.core.service.UsuarioService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/** Pantalla de configuración inicial: tienda, jefe y cajeros opcionales. */
public class ConfiguracionInicialController {

    @FXML private TextField nombreTienda;
    @FXML private TextField nombreJefe;
    @FXML private PasswordField contrasena;
    @FXML private PasswordField confirmacion;
    @FXML private TextField nombreCajero;
    @FXML private PasswordField pinCajero;
    @FXML private ListView<CajeroNuevo> listaCajeros;
    @FXML private Label mensaje;

    private final ConfiguracionService configuracion = Contenedor.configuracion();

    @FXML
    private void initialize() {
        nombreTienda.setText(ConfiguracionService.NOMBRE_TIENDA_PREDETERMINADO);
        pinCajero.setTextFormatter(Controles.soloDigitos(Secretos.LONGITUD_PIN));

        // Enter en el nombre pasa al PIN; Enter en el PIN agrega al cajero
        nombreCajero.setOnAction(e -> pinCajero.requestFocus());
        pinCajero.setOnAction(e -> agregarCajero());

        // El PIN nunca se muestra en la lista
        listaCajeros.setPlaceholder(new Label("Sin cajeros por ahora"));
        listaCajeros.setCellFactory(lista -> new ListCell<>() {
            @Override
            protected void updateItem(CajeroNuevo cajero, boolean vacio) {
                super.updateItem(cajero, vacio);
                setText(vacio || cajero == null ? null : cajero.nombre() + "   ·   PIN ••••");
            }
        });

        Platform.runLater(nombreJefe::requestFocus);
    }

    @FXML
    private void agregarCajero() {
        try {
            String nombre = UsuarioService.validarNombre(nombreCajero.getText());
            Secretos.validarPin(pinCajero.getText());
            boolean repetido = listaCajeros.getItems().stream()
                    .anyMatch(c -> c.nombre().equalsIgnoreCase(nombre));
            if (repetido) {
                throw new ValidacionException("\"" + nombre + "\" ya está en la lista.");
            }
            listaCajeros.getItems().add(new CajeroNuevo(nombre, pinCajero.getText()));
            nombreCajero.clear();
            pinCajero.clear();
            mensaje.setText("");
            nombreCajero.requestFocus();
        } catch (ValidacionException e) {
            mensaje.setText(e.getMessage());
        }
    }

    @FXML
    private void quitarCajero() {
        CajeroNuevo elegido = listaCajeros.getSelectionModel().getSelectedItem();
        if (elegido != null) {
            listaCajeros.getItems().remove(elegido);
        }
    }

    @FXML
    private void terminar() {
        try {
            configuracion.completar(new DatosConfiguracionInicial(
                    nombreTienda.getText(),
                    nombreJefe.getText(),
                    contrasena.getText(),
                    confirmacion.getText(),
                    listaCajeros.getItems()));
            Navegador.mostrar(Vista.LOGIN);
        } catch (ValidacionException e) {
            mensaje.setText(e.getMessage());
        }
    }
}
