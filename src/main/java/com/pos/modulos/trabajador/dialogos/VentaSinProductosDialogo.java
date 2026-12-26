package com.pos.modulos.trabajador.dialogos;

import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/**
 * Venta reanudada en la que ningún producto se puede cobrar ya (el jefe los desactivó o les cambió la unidad mientras
 * estaba en pausa). Quitarlos la dejaría vacía, así que se elige: dejarla en pausa (true) o cancelarla (false, con
 * autorización). «Volver» (Esc) la deja en pantalla sin hacer nada.
 */
public class VentaSinProductosDialogo extends Dialogo<Boolean> {

    private final Button pausar;
    private Runnable alVolver = () -> {
    };
    private boolean elegido;

    /** @param nombres los productos que ya no se venden, para que el cajero sepa cuáles son */
    public VentaSinProductosDialogo(String nombres) {
        super("Ningún producto se puede cobrar");
        tarjeta.getStyleClass().add("dialogo-ancho"); // tres botones completos
        Label que = new Label("Ninguno de los productos de esta venta está ya a la venta: " + nombres + ".");
        que.setWrapText(true);
        Label ayuda = new Label("Puedes dejarla en pausa (para revisarla con el jefe) o cancelarla con su autorización.");
        ayuda.getStyleClass().add("texto-suave");
        ayuda.setWrapText(true);
        cuerpo.getChildren().addAll(que, ayuda);
        boton("Volver  Esc", false, this::cerrar);
        boton("Cancelar la venta  Ctrl+Del", false, () -> elegir(false));
        // Lo que no se puede deshacer no queda en Enter: el foco empieza en dejarla en pausa
        pausar = boton("Dejar en pausa  Enter", true, () -> elegir(true));
        pausar.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                e.consume();
                elegir(true);
            }
        });
    }

    /** Qué hacer si se cierra sin elegir (Volver o Esc): la pantalla deja un aviso de por qué no se puede cobrar. */
    public VentaSinProductosDialogo alVolver(Runnable accion) {
        alVolver = accion;
        return this;
    }

    private void elegir(boolean pausarla) {
        elegido = true;
        aceptar(pausarla);
    }

    @Override
    protected void alCerrarPropio() {
        if (!elegido) {
            alVolver.run();
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return pausar;
    }
}
