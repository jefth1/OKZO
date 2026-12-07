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
    private final Button corregir;
    /** El foco empieza en «Corregir»: un Enter por costumbre no acepta (ver {@link #conFocoEnCorregir}). */
    private boolean focoEnCorregir;
    private final String textoConfirmar;
    private boolean aceptado;
    private Runnable alCorregir;

    public ConfirmacionDialogo(String titulo, String explicacion, String textoConfirmar) {
        super(titulo);
        this.textoConfirmar = textoConfirmar;
        Label texto = new Label(explicacion);
        texto.setWrapText(true);
        cuerpo.getChildren().add(texto);
        corregir = boton("Corregir  Esc", false, this::cerrar);
        corregir.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
                cerrar();
            }
        });
        confirmar = boton(textoConfirmar + "  Enter", true, this::confirmar);
        // Un botón enfocado de JavaFX no se activa con Enter por sí solo: aquí sí debe confirmar
        confirmar.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
                confirmar();
            }
        });
    }

    /**
     * Para lo que casi nunca es correcto (p. ej. un cambio de más de $500): el foco empieza en «Corregir», así que
     * un Enter por costumbre vuelve atrás. Para aceptar hay que ir a propósito al otro botón.
     */
    public ConfirmacionDialogo conFocoEnCorregir() {
        focoEnCorregir = true;
        // Los botones dicen lo que hace Enter: «Corregir» pasa a ser el principal y aceptar se elige a propósito
        corregir.setText("Corregir  Enter");
        corregir.getStyleClass().add("primario");
        confirmar.setText(textoConfirmar);
        confirmar.getStyleClass().remove("primario");
        return this;
    }

    private void confirmar() {
        aceptado = true; // antes de aceptar: al cerrarse ya se sabe que no fue «Corregir»
        aceptar(true);
    }

    /** Lo que corre si se cierra sin aceptar («Corregir», Enter sobre él o Esc). */
    public ConfirmacionDialogo alCorregir(Runnable accion) {
        this.alCorregir = accion;
        return this;
    }

    @Override
    protected void alCerrarPropio() {
        if (!aceptado && alCorregir != null) {
            alCorregir.run();
        }
    }

    @Override
    protected Node enfoqueInicial() {
        // Enter sobre el botón enfocado hace lo que dice; nunca por accidente desde un campo
        return focoEnCorregir ? corregir : confirmar;
    }
}
