package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.LineaVendida;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/**
 * Devolución (F9): se busca la venta por folio, se indica qué se devuelve de cada producto y el
 * jefe autoriza. Devuelve el importe reembolsado en efectivo.
 */
public class DevolucionDialogo extends Dialogo<Long> {

    private final TextField folio = new TextField();
    private final GridPane lineas = new GridPane();
    private final Map<LineaVendida, TextField> cantidades = new LinkedHashMap<>();
    private VentaDetalle venta;

    public DevolucionDialogo() {
        super("Devolución");
        tarjeta.getStyleClass().add("dialogo-ancho");
        folio.setPromptText("Folio de la venta");
        folio.setOnAction(e -> buscar());
        // Cambiar el folio invalida la venta mostrada: nunca se devuelve de una venta distinta a la escrita
        folio.textProperty().addListener((o, a, n) -> olvidarVenta());
        HBox fila = new HBox(folio);
        fila.getStyleClass().add("fila");
        HBox.setHgrow(folio, Priority.ALWAYS);
        fila.getChildren().add(nuevoBoton("Buscar", this::buscar));
        lineas.getStyleClass().add("rejilla-opciones");
        cuerpo.getChildren().addAll(fila, lineas);
        botonCancelar();
        boton("Devolver", true, this::devolver);
    }

    private static Button nuevoBoton(String texto, Runnable accion) {
        Button b = new Button(texto);
        b.setOnAction(e -> accion.run());
        return b;
    }

    private void olvidarVenta() {
        venta = null;
        lineas.getChildren().clear();
        cantidades.clear();
    }

    private void buscar() {
        olvidarVenta();
        intentar(() -> {
            long numero;
            try {
                numero = Long.parseLong(folio.getText().trim());
            } catch (NumberFormatException e) {
                error("Escribe el folio con números, como aparece en Ventas del día.");
                return;
            }
            venta = Contenedor.devoluciones().buscar(numero);
            mostrarLineas();
        });
    }

    private void mostrarLineas() {
        lineas.getChildren().clear();
        cantidades.clear();
        lineas.addRow(0, new Label("Producto"), new Label("Vendido"), new Label("Ya devuelto"), new Label("Devolver"));
        int fila = 1;
        for (LineaVendida l : venta.lineas()) {
            TextField campo = new TextField();
            campo.setPrefColumnCount(7);
            campo.setDisable(l.cantidadDisponible() == 0);
            campo.setPromptText(l.cantidadDisponible() == 0 ? "—" : "0");
            campo.setOnAction(e -> devolver());
            cantidades.put(l, campo);
            lineas.addRow(fila++, new Label(l.nombre()), new Label(l.unidad().formato(l.cantidad())),
                    new Label(l.unidad().formato(l.cantidadDevuelta())), campo);
        }
        cantidades.values().stream().filter(c -> !c.isDisabled()).findFirst().ifPresent(TextField::requestFocus);
    }

    private void devolver() {
        if (venta == null) {
            error("Primero busca la venta por su folio.");
            return;
        }
        Map<Long, Long> elegidas = new LinkedHashMap<>();
        for (Map.Entry<LineaVendida, TextField> e : cantidades.entrySet()) {
            String texto = e.getValue().getText().trim();
            if (texto.isEmpty() || e.getValue().isDisabled()) {
                continue;
            }
            LineaVendida linea = e.getKey();
            long cantidad;
            try {
                cantidad = linea.unidad().leer(texto);
            } catch (IllegalArgumentException ex) {
                senalar(e.getValue(), "Revisa la cantidad de " + linea.nombre()
                        + ": piezas enteras o kilos con punto (0.350).");
                return;
            }
            // Se detecta aquí (no después de molestar al jefe): no se devuelve más de lo disponible
            if (cantidad > linea.cantidadDisponible()) {
                senalar(e.getValue(), "De " + linea.nombre() + " solo se pueden devolver "
                        + linea.unidad().formato(linea.cantidadDisponible()) + ".");
                return;
            }
            if (cantidad > 0) {
                elegidas.put(linea.lineaId(), cantidad);
            }
        }
        if (elegidas.isEmpty()) {
            error("Escribe cuánto se devuelve de al menos un producto.");
            return;
        }
        long folioVenta = venta.folio();
        new AutorizacionDialogo(Operacion.DEVOLUCION, "Devolución de productos del folio " + folioVenta)
                .mostrar(capas(), autorizacion -> intentar(() ->
                        aceptar(Contenedor.devoluciones().devolver(folioVenta, elegidas, autorizacion))));
    }

    private void senalar(TextField campo, String texto) {
        error(texto);
        campo.requestFocus();
        campo.selectAll();
    }

    /** Sin venta, el folio; con venta cargada, la primera cantidad editable (p. ej. tras cerrar la autorización). */
    @Override
    protected Node enfoqueInicial() {
        return cantidades.values().stream().filter(c -> !c.isDisabled()).findFirst()
                .<Node>map(c -> c).orElse(folio);
    }

    /** Texto para avisar al cajero cuánto entregar. */
    public static String avisoReembolso(long centavos) {
        return "Entrega " + Dinero.formato(centavos) + " en efectivo al cliente.";
    }
}
