package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.core.model.Caja.Turno;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/** Apertura de caja: fondo inicial en efectivo. Sin turno abierto no se puede vender. */
public class AperturaDialogo extends Dialogo<Turno> {

    private final TextField fondo = new TextField();

    public AperturaDialogo() {
        super("Abrir caja");
        Label ayuda = new Label("Cuenta el efectivo con el que empiezas el turno (fondo de cambio).");
        ayuda.getStyleClass().add("texto-suave");
        ayuda.setWrapText(true);
        fondo.setPromptText("Fondo inicial, por ejemplo 500");
        fondo.setOnAction(e -> abrir());
        cuerpo.getChildren().addAll(ayuda, fondo);
        // Única salida además de abrir la caja (la barra superior queda bloqueada mientras tanto)
        boton("Cerrar sesión", false, () -> {
            cerrar();
            Navegador.cerrarSesion();
        });
        boton("Abrir caja  Enter", true, this::abrir);
    }

    private void abrir() {
        intentar(() -> {
            long centavos;
            try {
                centavos = fondo.getText().isBlank() ? 0 : Dinero.aCentavos(fondo.getText());
            } catch (IllegalArgumentException e) {
                error("Escribe el fondo en pesos, por ejemplo 500 o 500.50.");
                return;
            }
            aceptar(Contenedor.turnos().abrir(centavos));
        });
    }

    /** Sin turno no se puede vender: este diálogo no se descarta con Esc (para salir: Cerrar sesión). */
    @Override
    protected boolean cerrablePorEsc() {
        return false;
    }

    @Override
    protected Node enfoqueInicial() {
        return fondo;
    }
}
