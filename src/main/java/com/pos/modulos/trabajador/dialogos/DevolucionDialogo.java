package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.service.ValidacionException;
import com.pos.core.model.Caja.LineaVendida;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.ConfirmacionDialogo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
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
public class DevolucionDialogo extends Dialogo<String> {

    private final TextField folio = new TextField();
    private final GridPane lineas = new GridPane();
    private final Map<LineaVendida, TextField> cantidades = new LinkedHashMap<>();
    private VentaDetalle venta;
    /** Cantidad señalada para corregir: ahí vuelve el foco (p. ej. al cerrar la autorización). */
    private TextField aRevisar;
    /**
     * Productos pedidos que otra ventana ya devolvió por completo. Mientras haya alguno, Devolver pide
     * confirmar que se continúa sin ellos: nunca se excluyen en silencio.
     */
    private final List<String> excluidos = new ArrayList<>();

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
        aRevisar = null;
        excluidos.clear();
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
        aRevisar = null;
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
        if (!excluidos.isEmpty()) {
            confirmarExclusion();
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
        long importe;
        try {
            limpiarError();
            // El jefe ve qué autoriza: productos, cantidades e importe (mismo cálculo que el servicio)
            importe = Contenedor.devoluciones().calcularReembolso(folioVenta, elegidas);
        } catch (ValidacionException e) {
            recargar(e.getMessage()); // p. ej. otra ventana devolvió parte: se muestran cifras al día
            return;
        }
        {
            StringBuilder resumen = new StringBuilder("Devolución del folio " + folioVenta + ":");
            for (LineaVendida l : venta.lineas()) {
                Long cantidad = elegidas.get(l.lineaId());
                if (cantidad != null) {
                    resumen.append("\n•  ").append(l.nombre()).append(": ").append(l.unidad().formato(cantidad));
                }
            }
            resumen.append("\nSe entregan ").append(Dinero.formato(importe)).append(" en efectivo.");
            new AutorizacionDialogo(Operacion.DEVOLUCION, resumen.toString())
                    .mostrar(capas(), autorizacion -> {
                        try {
                            limpiarError();
                            aceptar(avisoReembolso(folioVenta,
                                    Contenedor.devoluciones().devolver(folioVenta, elegidas, importe, autorizacion)));
                        } catch (ValidacionException ex) {
                            // Importe o disponible cambiaron mientras el jefe revisaba: cifras al día y a corregir
                            recargar(ex.getMessage());
                        }
                    });
        }
    }

    /**
     * Vuelve a leer la venta (lo ya devuelto pudo cambiar en otra ventana) conservando lo capturado, y
     * señala la primera cantidad que ya no cabe.
     */
    private void recargar(String motivo) {
        Map<Long, String> escritas = new HashMap<>();
        cantidades.forEach((linea, campo) -> escritas.put(linea.lineaId(), campo.getText()));
        try {
            venta = Contenedor.devoluciones().buscar(venta.folio());
        } catch (ValidacionException e) {
            error(e.getMessage());
            return;
        }
        mostrarLineas();
        TextField aCorregir = null;
        for (Map.Entry<LineaVendida, TextField> e : cantidades.entrySet()) {
            String texto = escritas.get(e.getKey().lineaId());
            if (texto == null || texto.isBlank()) {
                continue;
            }
            e.getValue().setText(texto);
            if (e.getValue().isDisabled()) {
                // Otra ventana lo devolvió por completo: lo pedido sigue a la vista, marcado, y no se devolverá
                e.getValue().getStyleClass().add("campo-a-revisar");
                e.getValue().setTooltip(new javafx.scene.control.Tooltip("Ya devuelto por completo"));
                excluidos.add(e.getKey().nombre());
                continue;
            }
            try {
                if (aCorregir == null && e.getKey().unidad().leer(texto.trim()) > e.getKey().cantidadDisponible()) {
                    aCorregir = e.getValue();
                }
            } catch (IllegalArgumentException ex) {
                // formato inválido: lo señala la validación normal al volver a presionar Devolver
            }
        }
        if (aCorregir != null) {
            senalar(aCorregir, motivo); // la exclusión (si la hay) se confirma al volver a presionar Devolver
        } else if (!excluidos.isEmpty()) {
            error(motivo);
            confirmarExclusion(); // visible y con el foco: el cajero decide antes de volver a pedir al jefe
        } else {
            error(motivo);
        }
    }

    /** El cajero confirma que la devolución sigue sin los productos que otra ventana ya devolvió. */
    private void confirmarExclusion() {
        String productos = String.join(", ", excluidos);
        new ConfirmacionDialogo("Productos ya devueltos",
                "Otra ventana ya devolvió por completo: " + productos + ". No se pueden incluir. "
                        + "Revisa lo que queda en la lista; si continúas, se pedirá la autorización solo por lo demás.",
                "Continuar sin ellos")
                .mostrar(capas(), ok -> {
                    excluidos.clear();
                    devolver();
                });
    }

    private void senalar(TextField campo, String texto) {
        aRevisar = campo;
        error(texto);
        campo.requestFocus();
        campo.selectAll();
    }

    /** Sin venta, el folio; con venta cargada, la primera cantidad editable (p. ej. tras cerrar la autorización). */
    @Override
    protected Node enfoqueInicial() {
        if (aRevisar != null && !aRevisar.isDisabled() && cantidades.containsValue(aRevisar)) {
            return aRevisar;
        }
        return cantidades.values().stream().filter(c -> !c.isDisabled()).findFirst()
                .<Node>map(c -> c).orElse(folio);
    }

    /** Texto para avisar al cajero cuánto entregar, identificando la devolución. */
    public static String avisoReembolso(long folio, long centavos) {
        return "Devolución del folio " + folio + ": entrega " + Dinero.formato(centavos) + " en efectivo al cliente.";
    }
}
