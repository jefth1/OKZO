package com.pos.modulos.login;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.app.Vista;
import com.pos.core.service.ConfiguracionService;
import com.pos.core.service.ConfiguracionService.CajeroNuevo;
import com.pos.core.service.ConfiguracionService.DatosConfiguracionInicial;
import com.pos.core.dao.ReglaAlcoholDAO.Horario;
import com.pos.core.service.ReglaAlcoholService;
import com.pos.core.service.Secretos;
import com.pos.core.service.UsuarioService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Horas;
import java.time.LocalTime;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;

/** Pantalla de configuración inicial: tienda, jefe y cajeros opcionales. */
public class ConfiguracionInicialController {

    @FXML private TextField nombreTienda;
    @FXML private Label avisoRestauracion;
    @FXML private TextField nombreJefe;
    @FXML private PasswordField contrasena;
    @FXML private PasswordField confirmacion;
    @FXML private TextField nombreCajero;
    @FXML private PasswordField pinCajero;
    @FXML private ListView<CajeroNuevo> listaCajeros;
    @FXML private ScrollPane desplazamiento;
    @FXML private Label mensajeTienda;
    @FXML private Label mensajeJefe;
    @FXML private Label mensajeCajero;
    @FXML private TextField alcoholDesde;
    @FXML private TextField alcoholHasta;
    @FXML private Label mensajeAlcohol;
    @FXML private Label etiquetaDesde;
    @FXML private Label etiquetaHasta;
    @FXML private Label mensaje;
    @FXML private Button botonIrALogin;
    @FXML private Button botonTerminar;

    private final ConfiguracionService configuracion = Contenedor.configuracion();
    /** true si el aviso de cajeros es por un nombre igual al del jefe (se quita al resolverse). */
    private boolean avisoDeNombreRepetido;

    @FXML
    private void initialize() {
        nombreTienda.setText(ConfiguracionService.NOMBRE_TIENDA_PREDETERMINADO);
        // Horario sugerido: el jefe lo confirma (o lo corrige) antes de terminar
        alcoholDesde.setText(ReglaAlcoholService.SUGERIDO.inicio().toString());
        alcoholHasta.setText(ReglaAlcoholService.SUGERIDO.fin().toString());
        alcoholDesde.setOnAction(e -> alcoholHasta.requestFocus()); // Enter avanza, no termina la configuración
        etiquetaDesde.setLabelFor(alcoholDesde); // el lector de pantalla dice qué hora es cada campo
        etiquetaHasta.setLabelFor(alcoholHasta);
        // Un respaldo elegido aquí que no se pudo instalar al arrancar: se dice junto a «Restaurar un respaldo…»
        com.pos.app.PuestaEnMarcha.tomarRestauracionInstalada().ifPresent(r -> {
            avisoRestauracion.setText(com.pos.app.PuestaEnMarcha.avisoDeRestauracion(r));
            avisoRestauracion.setVisible(true);
            avisoRestauracion.setManaged(true);
        });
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

        Platform.runLater(() -> Controles.enfocar(desplazamiento, nombreJefe));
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
            mostrarErrorCajero(null);
            nombreCajero.requestFocus();
        } catch (ValidacionException e) {
            mostrarErrorCajero(e.getMessage());
        }
    }

    /** El error del alta de cajero se muestra justo debajo de su fila (null = ocultarlo). */
    private void mostrarErrorCajero(String texto) {
        Controles.mostrarMensaje(mensajeCajero, texto);
        avisoDeNombreRepetido = false;
    }

    /** Cajero de la lista que se llama igual que el jefe (sin distinguir mayúsculas), o null. */
    private CajeroNuevo cajeroConNombreDelJefe() {
        String jefe = nombreJefe.getText() == null ? "" : nombreJefe.getText().trim().replaceAll("\\s+", " ");
        return listaCajeros.getItems().stream()
                .filter(c -> c.nombre().equalsIgnoreCase(jefe))
                .findFirst().orElse(null);
    }

    /** Muestra el error en su tarjeta, lleva la vista hasta el campo y le da el foco. */
    private void senalar(Label etiqueta, String texto, Control campo) {
        Controles.mostrarMensaje(etiqueta, texto);
        campo.requestFocus();
        Platform.runLater(() -> Controles.desplazarHasta(desplazamiento, campo));
    }

    /**
     * Valida cada tarjeta antes de enviar, para señalar el error junto a sus campos.
     * El servicio vuelve a validar todo (esta es solo una ayuda para el usuario).
     */
    private boolean validarTarjetas() {
        for (Label etiqueta : new Label[]{mensajeTienda, mensajeJefe, mensajeCajero, mensajeAlcohol, mensaje}) {
            Controles.mostrarMensaje(etiqueta, null);
        }
        avisoDeNombreRepetido = false; // se vuelve a activar solo si el aviso de abajo es de nombre repetido
        try {
            UsuarioService.validarNombre(nombreTienda.getText());
        } catch (ValidacionException e) {
            senalar(mensajeTienda, e.getMessage(), nombreTienda);
            return false;
        }
        try {
            UsuarioService.validarNombre(nombreJefe.getText());
        } catch (ValidacionException e) {
            senalar(mensajeJefe, e.getMessage(), nombreJefe);
            return false;
        }
        try {
            Secretos.validarContrasena(contrasena.getText(), confirmacion.getText());
        } catch (ValidacionException e) {
            senalar(mensajeJefe, e.getMessage(), contrasena);
            return false;
        }
        // Un cajero escrito pero no agregado se perdería sin aviso
        if (!nombreCajero.getText().isBlank() || !pinCajero.getText().isEmpty()) {
            senalar(mensajeCajero, "Tienes un cajero sin agregar: presiona «Agregar» o borra sus datos.", nombreCajero);
            return false;
        }
        // El jefe y un cajero no pueden llamarse igual (se elegirían por nombre en el login)
        CajeroNuevo repetido = cajeroConNombreDelJefe();
        if (repetido != null) {
            listaCajeros.getSelectionModel().select(repetido);
            senalar(mensajeCajero, "El cajero «" + repetido.nombre() + "» se llama igual que el jefe: "
                    + "quítalo o cambia uno de los dos nombres.", listaCajeros);
            avisoDeNombreRepetido = true;
            return false;
        }
        try {
            horarioEscrito();
        } catch (ValidacionException e) {
            senalar(mensajeAlcohol, e.getMessage(), Horas.leer(alcoholDesde.getText()) == null ? alcoholDesde : alcoholHasta);
            return false;
        }
        return true;
    }

    /** El horario de alcohol tal como está escrito, ya validado. */
    private Horario horarioEscrito() {
        LocalTime desde = Horas.leer(alcoholDesde.getText());
        if (desde == null) {
            throw new ValidacionException("Revisa la hora de inicio: escríbela como 10:00 o 22:30.");
        }
        LocalTime hasta = Horas.leer(alcoholHasta.getText());
        if (hasta == null) {
            throw new ValidacionException("Revisa la hora de fin: escríbela como 10:00 o 22:30.");
        }
        if (desde.equals(hasta)) {
            // Aquí todavía no hay panel del jefe: el mensaje general habla de ley seca, que se agrega después
            throw new ValidacionException("La hora de inicio y la de fin deben ser distintas. Los días sin venta de "
                    + "alcohol (ley seca) se agregan después, en Configuración.");
        }
        return ReglaAlcoholService.validarHorario(desde, hasta);
    }

    @FXML
    private void quitarCajero() {
        CajeroNuevo elegido = listaCajeros.getSelectionModel().getSelectedItem();
        if (elegido != null) {
            listaCajeros.getItems().remove(elegido);
            // Solo se quita el aviso de nombre repetido, y solo si ya no queda ningún repetido;
            // el aviso de "cajero sin agregar" sigue mientras esos datos sigan escritos
            if (avisoDeNombreRepetido && cajeroConNombreDelJefe() == null) {
                mostrarErrorCajero(null);
            }
        }
    }

    /** La tienda ya está configurada: corregir datos no sirve, la única salida es el login. */
    private void ofrecerIrAlLogin() {
        Controles.mostrarMensaje(mensaje, "La tienda ya quedó configurada. Entra desde el inicio de sesión.");
        botonIrALogin.setVisible(true);
        botonIrALogin.setManaged(true);
        botonTerminar.setVisible(false); // ya no hay nada que terminar: una sola acción primaria
        botonTerminar.setManaged(false);
        botonIrALogin.requestFocus();
        Platform.runLater(() -> Controles.desplazarHasta(desplazamiento, mensaje));
    }

    @FXML
    private void restaurarRespaldo() {
        RestaurarRespaldoController.abrir(RestaurarRespaldoController.Entrada.INICIAL);
    }

    @FXML
    private void irALogin() {
        Navegador.mostrar(Vista.LOGIN);
    }

    @FXML
    private void terminar() {
        // Primero: si otra ventana ya configuró la tienda, no tiene caso pedir datos
        if (!configuracion.requiereConfiguracionInicial()) {
            ofrecerIrAlLogin();
            return;
        }
        if (!validarTarjetas()) {
            return;
        }
        try {
            configuracion.completar(new DatosConfiguracionInicial(
                    nombreTienda.getText(),
                    nombreJefe.getText(),
                    contrasena.getText(),
                    confirmacion.getText(),
                    listaCajeros.getItems(),
                    horarioEscrito()));
            Navegador.mostrar(Vista.LOGIN);
        } catch (ValidacionException e) {
            if (!configuracion.requiereConfiguracionInicial()) {
                ofrecerIrAlLogin(); // la tienda se configuró en otra ventana mientras se llenaba esta
                return;
            }
            // Otros rechazos del servicio: el aviso general está al pie y se lleva la vista hasta él
            Controles.mostrarMensaje(mensaje, e.getMessage());
            Platform.runLater(() -> Controles.desplazarHasta(desplazamiento, mensaje));
        }
    }
}
