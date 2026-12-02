package com.pos.modulos.comun;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import javafx.application.Platform;
import javafx.scene.control.DatePicker;
import javafx.util.StringConverter;

/**
 * Campo de fecha {@code dd/mm/aaaa} que se escribe o se elige en el calendario.
 *
 * <ul>
 *   <li>Lectura <b>estricta</b>: "30/02/2027" no existe (no se convierte en el 28).</li>
 *   <li>Al perder el foco, el DatePicker de JavaFX vacía lo que no puede convertir; aquí la captura
 *       inválida se devuelve al campo y se avisa con {@link #alRechazar}, para no perderla.</li>
 * </ul>
 */
public class CampoFecha extends DatePicker {

    public static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    /** Texto que no era una fecha real y el DatePicker pudo haber vaciado. */
    private String rechazada;
    private Runnable alRechazar = () -> { };

    public CampoFecha() {
        setPromptText("dd/mm/aaaa");
        setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate d) {
                return d == null ? "" : d.format(FORMATO);
            }

            @Override
            public LocalDate fromString(String texto) {
                LocalDate d = leer(texto);
                rechazada = d == null && texto != null && !texto.isBlank() ? texto.trim() : null;
                return d;
            }
        });
        // Si el jefe vacía el campo a mano, ya no hay fecha rechazada que devolver. (Cuando lo vacía el
        // DatePicker al perder el foco, el control ya no tiene el foco y se conserva.)
        getEditor().textProperty().addListener((o, antes, ahora) -> {
            if ((ahora == null || ahora.isBlank()) && isFocused()) {
                rechazada = null;
            }
        });
        focusedProperty().addListener((o, antes, ahora) -> {
            if (!ahora) {
                Platform.runLater(this::devolverRechazada); // después de que el DatePicker vacíe el campo
            }
        });
    }

    /** Qué hacer cuando, al salir del campo, la fecha escrita no existe (p. ej. mostrar un aviso). */
    public void alRechazar(Runnable accion) {
        this.alRechazar = accion == null ? () -> { } : accion;
    }

    /** null si está vacía o no es una fecha real. */
    public static LocalDate leer(String texto) {
        try {
            return texto == null || texto.isBlank() ? null : LocalDate.parse(texto.trim(), FORMATO);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Lo escrito: el texto del campo o, si el DatePicker vació una fecha imposible, esa captura (que regresa al campo). */
    public String escrito() {
        String texto = getEditor().getText();
        if ((texto == null || texto.isBlank()) && getValue() == null && rechazada != null) {
            getEditor().setText(rechazada);
            return rechazada;
        }
        return texto == null ? "" : texto;
    }

    /** La fecha escrita (aunque el calendario aún no la haya tomado), o null si está vacía o no existe. */
    public LocalDate fecha() {
        return leer(escrito());
    }

    /** Pone el foco en el texto y lo selecciona, para corregirlo. */
    public void corregir() {
        getEditor().requestFocus();
        getEditor().selectAll();
    }

    /** Vacía el campo (sin fecha rechazada pendiente). */
    public void limpiar() {
        rechazada = null;
        setValue(null);
        getEditor().clear();
    }

    private void devolverRechazada() {
        if (rechazada != null && getValue() == null && getEditor().getText().isBlank()) {
            getEditor().setText(rechazada);
            alRechazar.run();
        }
    }
}
