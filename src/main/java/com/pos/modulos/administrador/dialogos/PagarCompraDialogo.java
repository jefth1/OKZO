package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Finanzas.Compra;
import com.pos.core.model.Finanzas.Pago;
import com.pos.core.session.Sesion;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/** Pagar una compra que quedó a deber: solo falta decir de dónde sale el dinero. */
public class PagarCompraDialogo extends Dialogo<Compra> {

    private final Compra compra;
    private final Button deLaCaja;
    private final Button conOtro;

    public PagarCompraDialogo(Compra compra) {
        super("Pagar a " + compra.proveedor());
        this.compra = compra;
        Label monto = new Label(Dinero.formato(compra.totalCentavos()));
        monto.getStyleClass().add("cifra-grande");
        boolean abierta = Contenedor.turnos().abierto().isPresent();
        Label ayuda = new Label(abierta ? "¿De dónde sale el dinero? Lo que sale de la caja cuenta en el corte."
                : "La caja está cerrada: solo se puede anotar como pagado con otro dinero.");
        ayuda.getStyleClass().add("texto-suave");
        ayuda.setWrapText(true);
        cuerpo.getChildren().addAll(monto, ayuda);
        botonCancelar();
        conOtro = boton(Pago.FUERA.etiqueta() + "  F6", false, () -> pagar(Pago.FUERA)); // las teclas de «¿Cómo se pagó?»
        deLaCaja = boton(Pago.CAJA.etiqueta() + "  F5", true, () -> pagar(Pago.CAJA));
        deLaCaja.setDisable(!abierta);
        conOtro.setVisible(Sesion.usuario().esJefe());
        conOtro.setManaged(conOtro.isVisible());
    }

    private void pagar(Pago pago) {
        Compra[] pagada = new Compra[1];
        intentar(() -> pagada[0] = Contenedor.compras().pagar(compra.id(), pago));
        if (pagada[0] != null) {
            aceptar(pagada[0]);
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return deLaCaja.isDisabled() ? conOtro : deLaCaja;
    }
}
