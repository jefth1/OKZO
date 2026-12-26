package com.pos.modulos.trabajador.dialogos;

import com.pos.core.model.Caja.LineaVendida;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.comun.Dialogo;
import javafx.geometry.HPos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;

/** Detalle de solo lectura de una venta cobrada: productos (y lo devuelto), pagos y cambio. */
public class DetalleVentaDialogo extends Dialogo<Void> {

    private final Button cerrar;

    public DetalleVentaDialogo(VentaDetalle venta) {
        super("Folio " + venta.folio() + " · " + Fechas.hora(venta.cobradaEn()));
        tarjeta.getStyleClass().add("dialogo-ancho");

        GridPane productos = rejilla();
        productos.addRow(0, new Label("Producto"), new Label("Cantidad"), new Label("Importe"));
        int fila = 1;
        for (LineaVendida l : venta.lineas()) {
            String cantidad = l.unidad().formato(l.cantidad())
                    + (l.cantidadDevuelta() > 0 ? "  (devuelto " + l.unidad().formato(l.cantidadDevuelta()) + ")" : "");
            productos.addRow(fila++, new Label(l.nombre()), new Label(cantidad), cifra(l.importeCentavos()));
        }

        GridPane pagos = rejilla();
        fila = 0;
        for (Pago p : venta.pagos()) {
            pagos.addRow(fila++, new Label(p.metodo().etiqueta()
                    + (p.referencia().isEmpty() ? "" : "  (" + p.referencia() + ")")), new Label(""), cifra(p.montoCentavos()));
        }
        pagos.addRow(fila++, new Label("Cambio entregado"), new Label(""), cifra(venta.cambioCentavos()));
        Label total = cifra(venta.totalCentavos());
        total.getStyleClass().add("cifra-grande");
        pagos.addRow(fila, new Label("Total"), new Label(""), total);

        cuerpo.getChildren().addAll(productos, pagos);
        cerrar = boton("Cerrar  Esc", true, this::cerrar);
        cerrar.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                cerrar();
            }
        });
    }

    /** Tres columnas; la última (importes) alineada a la derecha. */
    private static GridPane rejilla() {
        GridPane g = new GridPane();
        g.getStyleClass().add("rejilla-opciones");
        ColumnConstraints derecha = new ColumnConstraints();
        derecha.setHalignment(HPos.RIGHT);
        g.getColumnConstraints().addAll(new ColumnConstraints(), new ColumnConstraints(), derecha);
        return g;
    }

    private static Label cifra(long centavos) {
        Label l = new Label(Dinero.formato(centavos));
        l.getStyleClass().add("cifra");
        return l;
    }

    @Override
    protected Node enfoqueInicial() {
        return cerrar;
    }
}
