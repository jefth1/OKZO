package com.pos.modulos.login;

import com.pos.app.PuestaEnMarcha;
import com.pos.core.datos.Arranque;
import com.pos.core.util.Controles;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/**
 * Recuperación al arrancar: explica por qué OKZO no puede usar la base y ofrece restaurar un respaldo, empezar de cero
 * (confirmado escribiendo «EMPEZAR DE CERO») o salir. Nunca se crea sola una tienda vacía.
 */
public class RecuperacionController {

    /** Texto exacto que confirma empezar de cero. */
    static final String CONFIRMACION = "EMPEZAR DE CERO";

    @FXML private Label titulo;
    @FXML private Label explicacion;
    @FXML private Label avisoRestauracion;
    @FXML private Label carpeta;
    @FXML private TextField confirmacion;
    @FXML private Label mensaje;
    @FXML private Button botonEmpezar;

    @FXML
    private void initialize() {
        Arranque.Motivo motivo = PuestaEnMarcha.motivoRecuperacion();
        titulo.setText(switch (motivo) {
            case DANADA -> "Los datos de la tienda están dañados";
            case TRASLADO_INCONSISTENTE -> "La actualización de OKZO quedó a medias";
            default -> "No se encontraron los datos de la tienda";
        });
        explicacion.setText(switch (motivo) {
            case DANADA -> "OKZO no puede leer el archivo con los datos de la tienda. No se borró nada.";
            case TRASLADO_INCONSISTENTE -> "Al pasar los datos a la versión nueva algo se interrumpió y OKZO no puede "
                    + "decidir solo qué archivo es el bueno. No se borró nada.";
            default -> "Esta computadora ya usaba OKZO, pero falta el archivo con los datos de la tienda. OKZO no crea "
                    + "una tienda vacía por su cuenta.";
        });
        carpeta.setText("Los archivos de OKZO están en " + PuestaEnMarcha.carpetaDatos() + ".");
        // Una restauración que no pasó la verificación al arrancar (la base sigue sin poder usarse)
        PuestaEnMarcha.tomarRestauracionInstalada().ifPresent(r -> {
            avisoRestauracion.setText(PuestaEnMarcha.avisoDeRestauracion(r));
            avisoRestauracion.setVisible(true);
            avisoRestauracion.setManaged(true);
        });
        confirmacion.setOnAction(e -> empezarDeCero());
        confirmacion.textProperty().addListener((o, a, n) -> Controles.mostrarMensaje(mensaje, null));
    }

    @FXML
    private void empezarDeCero() {
        if (!CONFIRMACION.equals(confirmacion.getText().strip())) {
            Controles.mostrarMensaje(mensaje, "Escribe EMPEZAR DE CERO, en mayúsculas, para confirmar.");
            confirmacion.requestFocus();
            return;
        }
        botonEmpezar.setDisable(true);
        try {
            PuestaEnMarcha.empezarDeCero();
        } catch (Exception e) {
            e.printStackTrace();
            botonEmpezar.setDisable(false);
            Controles.mostrarMensaje(mensaje, "No se pudo preparar la tienda vacía. Revisa que haya espacio en el "
                    + "disco e inténtalo otra vez.");
        }
    }

    @FXML
    private void restaurarRespaldo() {
        RestaurarRespaldoController.abrir(RestaurarRespaldoController.Entrada.RECUPERACION);
    }

    @FXML
    private void salir() {
        Platform.exit();
    }
}
