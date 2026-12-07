package com.pos.app;

/** Pantallas de la aplicación y su archivo FXML. */
public enum Vista {

    CONFIGURACION_INICIAL("login/configuracion-inicial.fxml"),
    RECUPERACION("login/recuperacion.fxml"),
    AVISO_ARRANQUE("login/aviso-arranque.fxml"),
    RESTAURAR_RESPALDO("login/restaurar-respaldo.fxml"),
    LOGIN("login/login.fxml"),
    ASISTENTE_APARIENCIA("login/asistente-apariencia.fxml"),
    PANEL_TRABAJADOR("trabajador/panel-trabajador.fxml"),
    PANEL_ADMINISTRADOR("administrador/panel-administrador.fxml");

    private static final String CARPETA = "/com/pos/vistas/";
    private final String archivo;

    Vista(String archivo) {
        this.archivo = archivo;
    }

    /** Ruta del recurso FXML dentro del classpath. */
    public String ruta() {
        return CARPETA + archivo;
    }
}
