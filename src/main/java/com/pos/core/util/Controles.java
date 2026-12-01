package com.pos.core.util;

import javafx.scene.control.TextFormatter;
import javafx.scene.control.ToggleGroup;

/** Ayudas reutilizables para controles JavaFX. */
public final class Controles {

    private Controles() {
    }

    /** Formateador que solo acepta dígitos, hasta {@code maximo} caracteres (para PIN). */
    public static TextFormatter<String> soloDigitos(int maximo) {
        String patron = "\\d{0," + maximo + "}";
        return new TextFormatter<>(cambio -> cambio.getControlNewText().matches(patron) ? cambio : null);
    }

    /** Impide que un grupo de opciones quede sin ninguna elegida al volver a hacer clic en la actual. */
    public static void evitarDeseleccion(ToggleGroup grupo) {
        grupo.selectedToggleProperty().addListener((obs, anterior, nueva) -> {
            if (nueva == null && anterior != null) {
                anterior.setSelected(true);
            }
        });
    }
}
