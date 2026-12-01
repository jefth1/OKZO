package com.pos.modulos.trabajador.dialogos;

import com.pos.core.service.VentaService;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/** Nota opcional al pausar una venta (F6), para reconocerla al reanudar ("Señora del 5"). */
public class NotaDialogo extends Dialogo<String> {

    private final TextField nota = new TextField();

    public NotaDialogo(String notaActual) {
        super("Pausar venta");
        Label ayuda = new Label("Escribe algo para reconocerla después (opcional).");
        ayuda.getStyleClass().add("texto-suave");
        nota.setPromptText("Por ejemplo: Señora del 5");
        nota.setText(notaActual == null ? "" : notaActual);
        nota.selectAll();
        nota.setOnAction(e -> confirmar());
        cuerpo.getChildren().addAll(ayuda, nota);
        botonCancelar();
        boton("Pausar  Enter", true, this::confirmar);
    }

    private void confirmar() {
        if (nota.getText().trim().length() > VentaService.MAX_NOTA) {
            error("La nota no puede pasar de " + VentaService.MAX_NOTA + " caracteres.");
            return;
        }
        aceptar(nota.getText().trim());
    }

    @Override
    protected Node enfoqueInicial() {
        return nota;
    }
}
