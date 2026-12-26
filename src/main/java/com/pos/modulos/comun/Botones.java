package com.pos.modulos.comun;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;

/** Botones con su tecla: a la vista queda la acción y la tecla sale al pasar el ratón. */
public final class Botones {

    /** "Guardar  Enter": la acción y, separada por dos espacios, su tecla. */
    private static final Pattern CON_TECLA = Pattern.compile("(.+?) {2}(\\S.*)");

    private Botones() {
    }

    /** @param texto "Nuevo producto  Ctrl+N"; también vale para un {@code setText} posterior */
    public static Button conTecla(String texto) {
        Button b = new Button();
        b.textProperty().addListener((o, antes, ahora) -> {
            Matcher m = CON_TECLA.matcher(ahora == null ? "" : ahora);
            if (m.matches()) {
                b.setTooltip(new Tooltip("Tecla: " + m.group(2)));
                b.setText(m.group(1));
            }
        });
        b.setText(texto);
        return b;
    }
}
