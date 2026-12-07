package com.pos.app;

import com.pos.core.service.ValidacionException;
import javafx.application.Application;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

/**
 * Punto de entrada de OKZO.
 *
 * <p>Orden de arranque ({@link PuestaEnMarcha}): una sola instancia → qué base usar (traslado, versión, recuperación)
 * → servicios → primera pantalla. Si todavía no hay un jefe registrado se abre la configuración inicial; si no, el login.
 */
public class MainApp extends Application {

    @Override
    public void start(Stage stage) {
        // Errores no previstos: el detalle técnico va a la consola; al usuario, un mensaje claro
        // sin rutas ni SQL. Las reglas de negocio (ValidacionException) sí se muestran tal cual.
        Thread.currentThread().setUncaughtExceptionHandler((hilo, error) -> {
            error.printStackTrace();
            Throwable causa = error;
            while (causa.getCause() != null && !(causa instanceof ValidacionException)) {
                causa = causa.getCause();
            }
            String texto = causa instanceof ValidacionException
                    ? causa.getMessage()
                    : "No se pudo completar la operación. Intenta de nuevo; si el problema sigue, avisa al jefe.";
            Alert alerta = new Alert(Alert.AlertType.ERROR, texto);
            alerta.setHeaderText("Algo salió mal");
            alerta.show();
        });

        Navegador.iniciar(stage);
        PuestaEnMarcha.iniciar(stage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
