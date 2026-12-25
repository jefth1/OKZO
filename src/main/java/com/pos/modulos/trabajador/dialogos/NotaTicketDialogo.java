package com.pos.modulos.trabajador.dialogos;

import com.pos.core.service.VentaService;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

/** Nota que se imprime al final del ticket (F4 al cobrar): a dónde se lleva, un recado… Vacía la quita. */
public class NotaTicketDialogo extends Dialogo<String> {

    private final TextField nota = new TextField();

    public NotaTicketDialogo(String actual) {
        super("Nota del ticket");
        Label ayuda = new Label("Se imprime al final del ticket.");
        ayuda.getStyleClass().add("texto-suave");
        nota.setPromptText("Por ejemplo: Llevar a Hidalgo 12, tocar el timbre");
        nota.setTextFormatter(new TextFormatter<String>(c ->
                c.getControlNewText().length() <= VentaService.MAX_NOTA_TICKET ? c : null));
        nota.setText(actual);
        nota.setOnAction(e -> aceptar(nota.getText().trim()));
        cuerpo.getChildren().addAll(ayuda, nota);
        botonCancelar();
        boton("Guardar  Enter", true, () -> aceptar(nota.getText().trim()));
    }

    @Override
    protected Node enfoqueInicial() {
        return nota;
    }
}
