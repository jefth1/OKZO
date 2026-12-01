package com.pos.app;

import com.pos.core.db.ConexionBD;
import javafx.application.Application;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

/**
 * Punto de entrada de OKZO.
 *
 * <p>Orden de arranque: base de datos → servicios → ventana → primera pantalla.
 * Si todavía no hay un jefe registrado se abre la configuración inicial; si no, el login.
 */
public class MainApp extends Application {

    @Override
    public void start(Stage stage) {
        // Cualquier error no previsto se muestra al usuario en lugar de dejar la caja congelada
        Thread.currentThread().setUncaughtExceptionHandler((hilo, error) -> {
            error.printStackTrace();
            Alert alerta = new Alert(Alert.AlertType.ERROR, error.getMessage());
            alerta.setHeaderText("Ocurrió un error inesperado");
            alerta.show();
        });

        Contenedor.inicializar(new ConexionBD(ConexionBD.rutaPredeterminada()));
        Navegador.iniciar(stage);

        boolean primeraVez = Contenedor.configuracion().requiereConfiguracionInicial();
        Navegador.mostrar(primeraVez ? Vista.CONFIGURACION_INICIAL : Vista.LOGIN);

        stage.setMaximized(true);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
