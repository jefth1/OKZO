package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.ResumenVenta;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Impresion;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/**
 * Ventas cobradas del turno: folio, hora, artículos, total y formas de pago. De aquí se ve el detalle, se vuelve a imprimir
 * y se devuelve. Entrega el aviso de la devolución.
 */
public class VentasDelDiaDialogo extends Dialogo<String> {

    private final TableView<ResumenVenta> tabla = new TableView<>();

    public VentasDelDiaDialogo() {
        super("Ventas del día y devoluciones");
        tarjeta.getStyleClass().add("dialogo-ancho");
        tabla.setPlaceholder(new Label("Todavía no hay ventas en este turno."));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.getColumns().add(columna("Folio", v -> Long.toString(v.folio()), true));
        tabla.getColumns().add(columna("Hora", v -> Fechas.hora(v.cobradaEn()), false));
        tabla.getColumns().add(columna("Artículos", ResumenVenta::articulos, false));
        tabla.getColumns().add(columna("Total", v -> Dinero.formato(v.totalCentavos()), true));
        tabla.getColumns().add(columna("Pago", ResumenVenta::metodos, false));
        tabla.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                verDetalle();
            }
        });
        tabla.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                verDetalle();
            }
        });
        cuerpo.getChildren().add(tabla);
        boton("Ver detalle  Enter", false, this::verDetalle);
        if (Impresion.hayImpresora()) {
            boton("Imprimir ticket  Ctrl+R", false, this::imprimir);
        }
        boton("Devolver…  Del", false, this::devolver);
        boton("Cerrar  Esc", true, this::cerrar);
    }

    private static TableColumn<ResumenVenta, String> columna(String titulo,
            java.util.function.Function<ResumenVenta, String> valor, boolean numero) {
        TableColumn<ResumenVenta, String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(d -> new SimpleStringProperty(valor.apply(d.getValue())));
        c.setSortable(false);
        if (numero) {
            c.getStyleClass().add("numero");
        }
        return c;
    }

    @Override
    protected void alAbrir() {
        intentar(() -> {
            tabla.getItems().setAll(Contenedor.ventas().ventasDelTurno());
            tabla.getSelectionModel().selectFirst();
        });
    }

    private void imprimir() {
        ResumenVenta v = tabla.getSelectionModel().getSelectedItem();
        if (v == null) {
            error("Elige una venta de la lista.");
            return;
        }
        limpiarError();
        Impresion.mandar(() -> Contenedor.tickets().imprimirVenta(v.folio(), true), () -> { }, this::error);
    }

    /** Con la venta elegida ya buscada; ahí mismo se puede escribir el folio de otro día. */
    private void devolver() {
        limpiarError();
        ResumenVenta v = tabla.getSelectionModel().getSelectedItem();
        new DevolucionDialogo(v == null ? null : v.folio()).mostrar(capas(), this::aceptar);
    }

    /** Detalle de solo lectura encima; al cerrarlo, el foco vuelve a la tabla con la misma venta elegida. */
    private void verDetalle() {
        ResumenVenta v = tabla.getSelectionModel().getSelectedItem();
        if (v == null) {
            error("Elige una venta de la lista.");
            return;
        }
        intentar(() -> new DetalleVentaDialogo(Contenedor.devoluciones().buscar(v.folio())).mostrar(capas(), r -> { }));
    }

    @Override
    protected Node enfoqueInicial() {
        return tabla;
    }
}
