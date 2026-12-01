package com.pos.modulos.comun;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;

/**
 * Confirmación explícita de una acción con consecuencias (p. ej. cerrar el turno). Muestra qué va a
 * pasar; "Confirmar" (Enter, con el foco ya en él) acepta y "Corregir" (Esc) vuelve atrás sin hacer nada.
 */
public class ConfirmacionDialogo extends Dialogo<Boolean> {

    private final Button confirmar;

    public ConfirmacionDialogo(String titulo, String explicacion, String textoConfirmar) {
        super(titulo);
        Label texto = new Label(explicacion);
        texto.setWrapText(true);
        cuerpo.getChildren().add(texto);
        boton("Corregir  Esc", false, this::cerrar);
        confirmar = boton(textoConfirmar + "  Enter", true, () -> aceptar(true));
        // Un botón enfocado de JavaFX no se activa con Enter por sí solo: aquí sí debe confirmar
        confirmar.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
                aceptar(true);
            }
        });
    }

    @Override
    protected Node enfoqueInicial() {
        return confirmar; // Enter sobre el botón enfocado confirma; nunca por accidente desde un campo
    }
}
