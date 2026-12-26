package com.pos.modulos.administrador.secciones;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Apartado de Configuración: a la vista queda su nombre y cómo está; al tocarlo se despliega para cambiarlo. Así la pantalla
 * es una lista corta y no un formulario largo.
 */
final class Apartado extends VBox {

    private final ToggleButton titulo;
    private final Label estado = new Label();

    Apartado(String nombre, Node... contenido) {
        Label texto = new Label(nombre);
        texto.getStyleClass().add("subtitulo");
        texto.setMinWidth(Region.USE_PREF_SIZE);
        estado.getStyleClass().add("texto-suave");
        estado.setMinWidth(0);
        estado.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(estado, Priority.ALWAYS);
        Region flecha = new Region();
        flecha.getStyleClass().add("flecha-desglose");
        HBox renglon = new HBox(texto, estado, flecha);
        renglon.getStyleClass().add("renglon-apartado");
        renglon.setMouseTransparent(true);
        titulo = new ToggleButton();
        titulo.setGraphic(renglon);
        titulo.getStyleClass().add("titulo-apartado");
        titulo.setMaxWidth(Double.MAX_VALUE);
        titulo.setAccessibleText(nombre);
        renglon.prefWidthProperty().bind(titulo.widthProperty().subtract(2));
        // En una caja aparte: lo de adentro (mensajes, avisos) se muestra u oculta por su cuenta
        VBox cuerpo = new VBox(contenido);
        cuerpo.getStyleClass().add("grupo");
        cuerpo.visibleProperty().bind(titulo.selectedProperty());
        cuerpo.managedProperty().bind(titulo.selectedProperty());
        estado.visibleProperty().bind(titulo.selectedProperty().not());
        getChildren().addAll(titulo, cuerpo);
        getStyleClass().addAll("tarjeta", "tarjeta-configuracion", "apartado");
    }

    /** Cómo está, en pocas palabras ("Sin impresora", "10:00 a 22:00"). */
    void estado(String texto) {
        estado.setText(texto);
    }

    void abrir() {
        titulo.setSelected(true);
    }

    ToggleButton titulo() {
        return titulo;
    }
}
