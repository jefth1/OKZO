package com.pos.modulos.login;

import com.pos.app.Actualizaciones;
import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.app.PuestaEnMarcha;
import com.pos.core.model.Usuario;
import com.pos.core.service.AparienciaService;
import com.pos.core.service.AuthService;
import com.pos.core.service.Secretos;
import com.pos.core.service.ValidacionException;
import com.pos.core.session.Sesion;
import com.pos.core.tema.Apariencia;
import com.pos.core.tema.EscenaOcaso;
import com.pos.core.util.Controles;
import com.pos.core.util.Fechas;
import com.pos.modulos.comun.BloqNum;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Login: el trabajador toca su tarjeta y escribe su PIN (o el jefe su contraseña).
 * El PIN se envía solo al completar los 4 dígitos, para agilizar el cambio de turno.
 */
public class LoginController {

    @FXML private EscenaOcaso escena;
    @FXML private Label nombreTienda;
    @FXML private Label saludo;
    @FXML private Label fecha;
    @FXML private FlowPane usuarios;
    @FXML private VBox zonaPin;
    @FXML private Label etiquetaPin;
    @FXML private PasswordField campoPin;
    @FXML private HBox puntosPin;
    @FXML private GridPane teclado;
    @FXML private VBox zonaContrasena;
    @FXML private PasswordField campoContrasena;
    @FXML private Label mensaje;
    @FXML private Label avisoRestauracion;
    @FXML private Label avisoVersion;
    /** Guardado en un campo: la lista de Actualizaciones solo lo recuerda mientras exista esta pantalla. */
    private final javafx.beans.value.ChangeListener<com.pos.core.actualizacion.VersionDisponible> alHaberVersion =
            (o, antes, ahora) -> mostrarVersionNueva(ahora);

    private final AuthService auth = Contenedor.auth();
    private final AparienciaService apariencias = Contenedor.apariencia();
    private final ToggleGroup grupoUsuarios = new ToggleGroup();
    private Usuario seleccionado;

    @FXML
    private void initialize() {
        // El login siempre usa la apariencia de la tienda (Invierno)
        escena.setEstacion(Apariencia.PREDETERMINADA.estacion());
        escena.setModo(Apariencia.PREDETERMINADA.modo());
        nombreTienda.setText(Contenedor.configuracion().nombreTienda());
        saludo.setText(Fechas.saludo(LocalTime.now(com.pos.app.Contenedor.reloj())));
        fecha.setText(Fechas.fechaLarga(LocalDate.now(com.pos.app.Contenedor.reloj())));

        prepararPin();
        campoContrasena.setOnAction(e -> entrar());
        construirTeclado();
        cargarUsuarios();
        // Una restauración se resolvió al arrancar: se dice al abrir (una sola vez), aparte de los errores de acceso
        // Y el aviso de la pantalla anterior (p. ej. «tu contraseña cambió»). Los dos se toman siempre (son de
        // una vez); la etiqueta, compartida, muestra ambos si coincidieran
        List<String> avisos = new ArrayList<>();
        PuestaEnMarcha.tomarRestauracionInstalada().map(PuestaEnMarcha::avisoDeRestauracion).ifPresent(avisos::add);
        Navegador.tomarAvisoParaElLogin().ifPresent(avisos::add);
        Actualizaciones.tomarAviso().ifPresent(avisos::add);
        if (!avisos.isEmpty()) {
            avisoRestauracion.setText(String.join("\n\n", avisos));
            avisoRestauracion.setVisible(true);
            avisoRestauracion.setManaged(true);
        }
        // Sin buscar el ratón: con las flechas se elige quién entra y enseguida se escribe el PIN o la contraseña
        Platform.runLater(() -> Controles.enfocar(escena, seleccionado == null && !usuarios.getChildren().isEmpty()
                ? usuarios.getChildren().get(0) : campoSecreto()));
        Actualizaciones.disponible().addListener(new javafx.beans.value.WeakChangeListener<>(alHaberVersion));
        mostrarVersionNueva(Actualizaciones.disponible().get());
    }

    private void mostrarVersionNueva(com.pos.core.actualizacion.VersionDisponible v) {
        avisoVersion.setText(v == null ? "" : "Hay una versión nueva de OKZO (" + v.version() + "). El jefe la instala "
                + "desde Inicio.");
        avisoVersion.setVisible(v != null);
        avisoVersion.setManaged(v != null);
    }

    /** Campo de PIN invisible (recibe el teclado) + cuatro puntos que muestran el avance. */
    private void prepararPin() {
        for (int i = 0; i < Secretos.LONGITUD_PIN; i++) {
            Region punto = new Region();
            punto.getStyleClass().add("punto-pin");
            puntosPin.getChildren().add(punto);
        }
        campoPin.setTextFormatter(Controles.soloDigitos(Secretos.LONGITUD_PIN));
        campoPin.textProperty().addListener((obs, antes, ahora) -> {
            for (int i = 0; i < puntosPin.getChildren().size(); i++) {
                puntosPin.getChildren().get(i).getStyleClass().remove("lleno");
                if (i < ahora.length()) {
                    puntosPin.getChildren().get(i).getStyleClass().add("lleno");
                }
            }
            if (!ahora.isEmpty() && BloqNum.AVISO.equals(mensaje.getText())) {
                mensaje.setText(""); // ya lo prendió
            }
            if (ahora.length() == Secretos.LONGITUD_PIN) {
                Platform.runLater(this::entrar); // fuera del listener, para poder limpiar el campo
            }
        });
        BloqNum bloqNum = new BloqNum();
        campoPin.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            // En el PIN no hay cursor que mover. Una flecha suelta pudo ser para cambiar de persona, y Supr para borrar
            boolean flecha = e.getCode().isArrowKey();
            if (bloqNum.noEscribio(e, !flecha && e.getCode() != KeyCode.DELETE, flecha)) {
                e.consume();
                mensaje.setText(BloqNum.AVISO);
            }
        });
        campoContrasena.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (bloqNum.noEscribio(e, campoContrasena)) {
                e.consume();
                mensaje.setText(BloqNum.AVISO);
            }
        });
        // El anillo de los puntos indica que el teclado escribe en el PIN
        campoPin.focusedProperty().addListener((obs, antes, enfocado) -> {
            puntosPin.getStyleClass().remove("enfocado");
            if (enfocado) {
                puntosPin.getStyleClass().add("enfocado");
            }
        });
        puntosPin.setOnMouseClicked(e -> campoPin.requestFocus());
    }

    private void cargarUsuarios() {
        Controles.evitarDeseleccion(grupoUsuarios);
        // Se escucha la selección (no el clic) para que las flechas del teclado también cuenten
        grupoUsuarios.selectedToggleProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                seleccionar((Usuario) ahora.getUserData());
            }
        });

        List<Usuario> lista = Contenedor.usuarios().listarActivos();
        for (Usuario u : lista) {
            ToggleButton tarjeta = new ToggleButton(u.nombre() + "\n" + u.rol().etiqueta());
            tarjeta.setGraphic(avatar(u));
            tarjeta.setUserData(u);
            tarjeta.getStyleClass().add("tarjeta-usuario");
            tarjeta.setToggleGroup(grupoUsuarios);
            usuarios.getChildren().add(tarjeta);
        }
        mostrarZonas(false, false);
        // Con un solo usuario no tiene caso hacerle elegir
        if (lista.size() == 1) {
            ((ToggleButton) usuarios.getChildren().get(0)).setSelected(true);
        }
    }

    private static StackPane avatar(Usuario u) {
        StackPane circulo = new StackPane(new Label(u.iniciales()));
        circulo.getStyleClass().add("avatar");
        if (u.esJefe()) {
            circulo.getStyleClass().add("avatar-jefe");
        }
        return circulo;
    }

    /** Teclado numérico 3×4: 1-9, Borrar, 0, Entrar. No roba el foco al campo de PIN. */
    private void construirTeclado() {
        // Todas las teclas miden lo mismo (ancho fijo en .tecla-pin), así las columnas quedan parejas
        String[] teclas = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "Borrar", "0", "Entrar"};
        for (int i = 0; i < teclas.length; i++) {
            String tecla = teclas[i];
            Button b = new Button(tecla);
            b.getStyleClass().add("tecla-pin");
            b.setFocusTraversable(false);
            switch (tecla) {
                case "Borrar" -> b.setOnAction(e -> borrarDigito());
                case "Entrar" -> {
                    b.getStyleClass().add("primario");
                    // Sin los 4 dígitos no hay nada que enviar (y no se gasta un intento)
                    b.disableProperty().bind(campoPin.textProperty().length().lessThan(Secretos.LONGITUD_PIN));
                    b.setOnAction(e -> entrar());
                }
                default -> b.setOnAction(e -> campoPin.appendText(tecla));
            }
            teclado.add(b, i % 3, i / 3);
        }
    }

    private void borrarDigito() {
        String pin = campoPin.getText();
        if (!pin.isEmpty()) {
            campoPin.setText(pin.substring(0, pin.length() - 1));
        }
    }

    private void seleccionar(Usuario u) {
        seleccionado = u;
        mensaje.setText("");
        campoPin.clear();
        campoContrasena.clear();
        mostrarZonas(!u.esJefe(), u.esJefe());
        if (!u.esJefe()) {
            etiquetaPin.setText("PIN de " + u.nombre());
        }
        campoSecreto().requestFocus();
    }

    /** Donde escribe quien está elegido: el jefe su contraseña, un cajero su PIN. */
    private PasswordField campoSecreto() {
        return seleccionado != null && seleccionado.esJefe() ? campoContrasena : campoPin;
    }

    private void mostrarZonas(boolean pin, boolean contrasena) {
        zonaPin.setVisible(pin);
        zonaPin.setManaged(pin);
        zonaContrasena.setVisible(contrasena);
        zonaContrasena.setManaged(contrasena);
    }

    @FXML
    private void entrar() {
        if (seleccionado == null) {
            mensaje.setText("Primero elige quién atiende.");
            return;
        }
        String secreto = campoSecreto().getText();
        try {
            AuthService.Acceso acceso = auth.entrar(seleccionado.id(), secreto);
            Usuario usuario = acceso.usuario();
            Sesion.iniciar(usuario, apariencias.obtener(usuario.id()).orElse(null), acceso.versionSesion());
            Navegador.entrarTrasLogin();
        } catch (ValidacionException e) {
            mensaje.setText(e.getMessage());
            campoPin.clear();
            campoContrasena.clear();
            campoSecreto().requestFocus();
        }
    }
}
