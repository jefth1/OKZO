package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Finanzas.Concepto;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Tablas;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;

/** Entradas y salidas de dinero del turno abierto; una mal capturada se anula con la autorización del jefe. */
public class MovimientosTurnoDialogo extends Dialogo<Void> {

    private final TableView<MovimientoDinero> tabla = Tablas.nueva("En este turno no ha entrado ni salido dinero, aparte de "
            + "las ventas y devoluciones.");
    private final Label resumen = new Label();
    private final Button anular;

    public MovimientosTurnoDialogo() {
        super("Entradas y salidas de este turno");
        tarjeta.getStyleClass().add("dialogo-ancho");
        tabla.getStyleClass().add("tabla-importacion");
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Hora", m -> Fechas.hora(m.fecha()), false), 4));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Motivo",
                (MovimientoDinero m) -> m.concepto().etiqueta() + (m.anulado() ? " (anulado)" : ""), false), 11));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Detalle", MovimientoDinero::descripcion, false), 11));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Monto", MovimientosTurnoDialogo::conSigno, true), 8));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Quién", MovimientoDinero::usuario, false), 7));
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarBoton());
        cuerpo.getChildren().addAll(tabla, resumen);
        boton("Volver  Esc", false, this::cerrar);
        anular = boton("Anular el elegido  Del", false, this::anular);
        cargar();
    }

    /** "+$200.00" o "−$350.00". */
    public static String conSigno(MovimientoDinero m) {
        return (m.conSigno() < 0 ? "−" : "+") + Dinero.formato(m.montoCentavos());
    }

    private void cargar() {
        List<MovimientoDinero> lista = Contenedor.dinero().delTurno();
        tabla.getItems().setAll(lista);
        long entro = lista.stream().filter(m -> !m.anulado() && m.conSigno() > 0).mapToLong(MovimientoDinero::conSigno).sum();
        long salio = lista.stream().filter(m -> !m.anulado() && m.conSigno() < 0).mapToLong(MovimientoDinero::montoCentavos).sum();
        resumen.setText("Entraron " + Dinero.formato(entro) + " · Salieron " + Dinero.formato(salio));
        actualizarBoton();
    }

    private void actualizarBoton() {
        MovimientoDinero m = tabla.getSelectionModel().getSelectedItem();
        anular.setDisable(m == null || m.anulado());
    }

    @Override
    protected void alAbrir() {
        tabla.getSelectionModel().selectFirst(); // con las flechas se elige y con Supr se anula
    }

    private void anular() {
        MovimientoDinero m = tabla.getSelectionModel().getSelectedItem();
        new AutorizacionDialogo(Autorizacion.Operacion.ANULAR_DINERO, queSeAnula(m)).mostrar(capas(), a -> intentar(() -> {
            anular(m, a);
            cargar();
        }));
    }

    /** Qué va a pasar, para quien autoriza. También lo usa Dinero, en el panel del jefe. */
    public static String queSeAnula(MovimientoDinero m) {
        return "Anular " + (m.conSigno() < 0 ? "la salida" : "la entrada") + " de " + Dinero.formato(m.montoCentavos())
                + " (" + m.concepto().etiqueta().toLowerCase() + (m.descripcion().isBlank() ? "" : ": " + m.descripcion())
                + ")." + (m.compraId() == null ? "" : " Si se pagó al registrar la compra, la compra también se anula y sus "
                + "productos salen del inventario; si era algo que se debía, vuelve a quedar por pagar.")
                + (m.concepto() == Concepto.ABONO ? " El cliente vuelve a deber ese dinero." : "");
    }

    /** Un pago a proveedor se anula junto con su compra; un abono de fiado, junto con lo que bajó de la deuda. */
    public static void anular(MovimientoDinero m, Autorizacion autorizacion) {
        if (m.compraId() != null) {
            Contenedor.compras().anularPago(m.compraId(), autorizacion);
        } else if (m.concepto() == Concepto.ABONO) {
            Contenedor.fiado().anularAbono(m.id(), autorizacion);
        } else {
            Contenedor.dinero().anular(m.id(), autorizacion);
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return tabla;
    }
}
