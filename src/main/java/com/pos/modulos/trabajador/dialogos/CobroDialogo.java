package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.EstadoCobro;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.VentaCobrada;
import com.pos.core.service.Ticket;
import com.pos.core.service.ValidacionException;
import com.pos.core.service.VentaService;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;

/**
 * Cobro (F12) con pagos combinados. Las cifras (restante y cambio) salen de
 * {@link VentaService#calcularCobro}: las mismas reglas que aplica el servicio al cobrar.
 *
 * <p>Enter con el monto vacío = pagar lo que falta con el método elegido (efectivo exacto en un paso).
 */
public class CobroDialogo extends Dialogo<VentaCobrada> {

    private final Ticket ticket;
    private final long total;
    private final List<Pago> pagos = new ArrayList<>();
    private final ToggleGroup metodos = new ToggleGroup();
    private final TextField monto = new TextField();
    private final TextField referencia = new TextField();
    private final ListView<Pago> lista = new ListView<>();
    private final Label restante = new Label();
    private final Label cambio = new Label();
    private final Button finalizar;

    public CobroDialogo(Ticket ticket) {
        super("Cobrar");
        this.ticket = ticket;
        this.total = ticket.totalCentavos();
        tarjeta.getStyleClass().add("dialogo-ancho");

        Label totalEtiqueta = new Label(Dinero.formato(total));
        totalEtiqueta.getStyleClass().add("cifra-grande");

        FlowPane fila = new FlowPane();
        fila.getStyleClass().add("opciones");
        for (MetodoPago m : MetodoPago.values()) {
            ToggleButton b = new ToggleButton(m.etiqueta());
            b.getStyleClass().add("chip");
            b.setUserData(m);
            b.setToggleGroup(metodos);
            b.setFocusTraversable(false);
            fila.getChildren().add(b);
        }
        Controles.evitarDeseleccion(metodos);
        metodos.selectToggle(metodos.getToggles().get(0));
        metodos.selectedToggleProperty().addListener((o, a, n) -> prepararReferencia());

        monto.setPromptText("Monto (vacío = lo que falta)");
        monto.setOnAction(e -> agregarPago());
        referencia.setOnAction(e -> agregarPago());
        prepararReferencia();

        lista.getStyleClass().add("lista-corta");
        lista.setPlaceholder(new Label("Sin pagos todavía"));
        lista.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(Pago p, boolean vacio) {
                super.updateItem(p, vacio);
                setText(vacio || p == null ? null : p.metodo().etiqueta() + "   " + Dinero.formato(p.montoCentavos())
                        + (p.referencia().isEmpty() ? "" : "   (" + p.referencia() + ")"));
            }
        });

        GridPane cifras = new GridPane();
        cifras.getStyleClass().add("rejilla-opciones");
        cifras.addRow(0, new Label("Falta"), restante);
        cifras.addRow(1, new Label("Cambio"), cambio);
        restante.getStyleClass().add("cifra");
        cambio.getStyleClass().addAll("cifra", "cambio");

        Label imprimir = new Label("Imprimir ticket: disponible cuando se conecte una impresora.");
        imprimir.getStyleClass().add("texto-suave");

        cuerpo.getChildren().addAll(new Label("Total a cobrar"), totalEtiqueta, fila, monto, referencia, lista,
                cifras, imprimir);
        boton("Quitar último pago", false, this::quitarUltimo);
        botonCancelar();
        finalizar = boton("Finalizar venta", true, this::finalizar);
        actualizar();
    }

    private MetodoPago metodo() {
        return (MetodoPago) metodos.getSelectedToggle().getUserData();
    }

    /** La referencia solo aplica a tarjeta (4 dígitos) y transferencia (folio). */
    private void prepararReferencia() {
        MetodoPago m = metodo();
        referencia.clear();
        referencia.setVisible(m != MetodoPago.EFECTIVO);
        referencia.setManaged(m != MetodoPago.EFECTIVO);
        referencia.setPromptText(m == MetodoPago.TARJETA
                ? "Últimos 4 dígitos de la tarjeta (opcional)" : "Folio de la transferencia (opcional)");
        monto.requestFocus();
    }

    private void agregarPago() {
        try {
            limpiarError();
            EstadoCobro actual = VentaService.calcularCobro(total, pagos);
            if (actual.completo()) {
                finalizar();
                return;
            }
            long centavos = monto.getText().isBlank()
                    ? actual.restanteCentavos()
                    : Dinero.aCentavos(monto.getText());
            List<Pago> nuevos = new ArrayList<>(pagos);
            nuevos.add(new Pago(metodo(), centavos, referencia.getText()));
            VentaService.calcularCobro(total, nuevos); // valida con las reglas del servicio antes de aceptarlo
            pagos.add(nuevos.get(nuevos.size() - 1));
            monto.clear();
            referencia.clear();
            actualizar();
        } catch (IllegalArgumentException e) {
            error("Escribe el monto en pesos, por ejemplo 200 o 150.50.");
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
        monto.requestFocus();
    }

    private void quitarUltimo() {
        if (!pagos.isEmpty()) {
            pagos.remove(pagos.size() - 1);
            actualizar();
        }
        monto.requestFocus();
    }

    private void actualizar() {
        lista.getItems().setAll(pagos);
        EstadoCobro estado = VentaService.calcularCobro(total, pagos);
        restante.setText(Dinero.formato(estado.restanteCentavos()));
        cambio.setText(Dinero.formato(estado.cambioCentavos()));
        finalizar.setDisable(!estado.completo());
        finalizar.setText(estado.completo() ? "Finalizar venta  Enter" : "Finalizar venta");
    }

    private void finalizar() {
        intentar(() -> aceptar(Contenedor.ventas().cobrar(ticket, List.copyOf(pagos))));
    }

    @Override
    protected Node enfoqueInicial() {
        return monto;
    }
}
