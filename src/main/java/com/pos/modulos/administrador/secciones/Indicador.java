package com.pos.modulos.administrador.secciones;

import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Cifra grande con su título y una línea de detalle opcional (Inicio y Reportes). */
final class Indicador extends VBox {

    private final Label valor = new Label("—");
    private final Label detalle = new Label();

    Indicador(String titulo) {
        Label t = new Label(titulo);
        t.getStyleClass().add("texto-suave");
        t.setWrapText(true);
        t.setMinHeight(Region.USE_PREF_SIZE);
        valor.getStyleClass().add("indicador-valor");
        detalle.getStyleClass().add("texto-suave");
        detalle.setWrapText(true);
        detalle.setMinHeight(Region.USE_PREF_SIZE);
        getChildren().addAll(t, valor, detalle);
        getStyleClass().addAll("tarjeta", "indicador");
        setAccessibleText(titulo);
    }

    /** @param textoDetalle null o vacío para no mostrar la línea de detalle */
    void poner(String textoValor, String textoDetalle) {
        valor.setText(textoValor);
        boolean hay = textoDetalle != null && !textoDetalle.isBlank();
        detalle.setText(hay ? textoDetalle : "");
        detalle.setVisible(hay);
        detalle.setManaged(hay);
        setAccessibleText(((Label) getChildren().get(0)).getText() + ": " + textoValor + (hay ? ". " + textoDetalle : ""));
    }
}
