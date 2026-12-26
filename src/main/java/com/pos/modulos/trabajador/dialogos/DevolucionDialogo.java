package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.LineaVendida;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.service.DevolucionService.Reembolso;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Impresion;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/**
 * Devolución (desde Ventas del día): se busca la venta por folio, se indica qué se devuelve de cada producto y el
 * jefe autoriza. Entrega el aviso con lo que se le da al cliente (o lo que baja de lo que debe).
 */
public class DevolucionDialogo extends Dialogo<String> {

    private final TextField folio = new TextField();
    private final GridPane lineas = new GridPane();
    private final Map<LineaVendida, TextField> cantidades = new LinkedHashMap<>();
    private VentaDetalle venta;
    /** Cantidad señalada para corregir: ahí vuelve el foco (p. ej. al cerrar la autorización). */
    private TextField aRevisar;
    /**
     * Renglones pedidos (cantidad positiva) que otra ventana ya devolvió por completo: id de línea → nombre.
     * Mientras haya alguno, Devolver pide confirmar que se continúa sin ellos: nunca se excluyen en silencio.
     */
    private final Map<Long, String> excluidos = new LinkedHashMap<>();
    /** Exclusiones ya confirmadas para este folio: no se vuelven a preguntar. */
    private final Set<Long> confirmados = new HashSet<>();

    /** @param inicial folio con el que se abre ya buscado, o null para escribirlo */
    public DevolucionDialogo(Long inicial) {
        super("Devolución");
        tarjeta.getStyleClass().add("dialogo-ancho");
        folio.setPromptText("Folio de la venta");
        folio.setOnAction(e -> buscar());
        // Cambiar el folio invalida la venta mostrada: nunca se devuelve de una venta distinta a la escrita
        folio.textProperty().addListener((o, a, n) -> olvidarVenta());
        HBox fila = new HBox(folio);
        fila.getStyleClass().add("fila");
        HBox.setHgrow(folio, Priority.ALWAYS);
        fila.getChildren().add(nuevoBoton("Buscar  Enter", this::buscar));
        lineas.getStyleClass().add("rejilla-opciones");
        cuerpo.getChildren().addAll(fila, lineas);
        botonCancelar();
        boton("Devolver  Enter", true, this::devolver);
        if (inicial != null) {
            folio.setText(Long.toString(inicial));
            buscar();
        }
    }

    private static Button nuevoBoton(String texto, Runnable accion) {
        Button b = BotonTecla.de(texto);
        b.setOnAction(e -> accion.run());
        return b;
    }

    private void olvidarVenta() {
        venta = null;
        aRevisar = null;
        excluidos.clear();
        confirmados.clear();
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
        // Lo que queda ya es válido: ahora sí se pregunta por lo que otra ventana devolvió por completo
        if (!excluidos.isEmpty()) {
            confirmarExclusion();
            return;
        }
        if (elegidas.isEmpty()) {
            error("Escribe cuánto se devuelve de al menos un producto.");
            return;
        }
        aRevisar = null; // todo validado: si el jefe cancela, el foco vuelve a la primera cantidad
        long folioVenta = venta.folio();
        Reembolso importe;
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
            resumen.append("\n").append(queSeEntrega(importe));
            new AutorizacionDialogo(Operacion.DEVOLUCION, resumen.toString())
                    .mostrar(capas(), autorizacion -> {
                        try {
                            limpiarError();
                            Reembolso hecho = Contenedor.devoluciones().devolver(folioVenta, elegidas, importe, autorizacion);
                            if (hecho.efectivoCentavos() > 0) {
                                Impresion.abrirCajon();
                            }
                            aceptar(avisoReembolso(folioVenta, hecho));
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
        excluidos.clear();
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
        LineaVendida lineaCorregir = null;
        for (Map.Entry<LineaVendida, TextField> e : cantidades.entrySet()) {
            String texto = escritas.get(e.getKey().lineaId());
            if (texto == null || texto.isBlank()) {
                continue;
            }
            if (e.getValue().isDisabled()) {
                // Otra ventana lo devolvió por completo. Solo cuenta si el cajero lo pidió (cantidad positiva)
                // y no confirmó ya continuar sin él: queda a la vista, marcado, y se pedirá confirmar.
                long id = e.getKey().lineaId();
                if (pedidoPositivo(e.getKey(), texto) && !confirmados.contains(id)) {
                    e.getValue().setText(texto);
                    e.getValue().getStyleClass().add("campo-a-revisar");
                    e.getValue().setTooltip(new javafx.scene.control.Tooltip("Ya devuelto por completo"));
                    excluidos.put(id, e.getKey().nombre());
                }
                continue;
            }
            e.getValue().setText(texto);
            try {
                if (aCorregir == null && e.getKey().unidad().leer(texto.trim()) > e.getKey().cantidadDisponible()) {
                    aCorregir = e.getValue();
                    lineaCorregir = e.getKey();
                }
            } catch (IllegalArgumentException ex) {
                // formato inválido: lo señala la validación normal al volver a presionar Devolver
            }
        }
        if (aCorregir != null) {
            // El aviso nombra el renglón enfocado (el motivo del servicio puede ser de otro renglón).
            // La exclusión, si la hay, se confirma al volver a presionar Devolver.
            senalar(aCorregir, "Otra ventana devolvió parte de esta venta. De " + lineaCorregir.nombre()
                    + " ahora solo se pueden devolver "
                    + lineaCorregir.unidad().formato(lineaCorregir.cantidadDisponible()) + ".");
        } else if (!excluidos.isEmpty()) {
            error(motivo);
            confirmarExclusion(); // visible y con el foco: el cajero decide antes de volver a pedir al jefe
        } else {
            error(motivo);
        }
    }

    /**
     * El cajero decide qué hacer con los productos que otra ventana ya devolvió: si aún pidió otros,
     * continuar sin ellos; si no queda nada de lo pedido, cerrar la devolución (o volver a la lista).
     */
    private void confirmarExclusion() {
        String productos = String.join(", ", excluidos.values());
        if (!quedaAlgoPedido()) {
            new ConfirmacionDialogo("Ya no queda nada que devolver",
                    "Otra ventana ya devolvió por completo: " + productos + ". De lo que pediste no queda nada "
                            + "por devolver. Cierra la devolución, o corrige para elegir otro producto.",
                    "Cerrar devolución")
                    .mostrar(capas(), ok -> cerrar());
            return;
        }
        new ConfirmacionDialogo("Productos ya devueltos",
                "Otra ventana ya devolvió por completo: " + productos + ". No se pueden incluir. "
                        + "Si continúas, se pedirá la autorización solo por lo demás que escribiste.",
                "Continuar sin ellos")
                .mostrar(capas(), ok -> {
                    // Confirmado para este folio: esos renglones salen de la solicitud y no se vuelve a preguntar
                    confirmados.addAll(excluidos.keySet());
                    cantidades.forEach((linea, campo) -> {
                        if (excluidos.containsKey(linea.lineaId())) {
                            campo.clear();
                            campo.getStyleClass().remove("campo-a-revisar");
                        }
                    });
                    excluidos.clear();
                    devolver();
                });
    }

    /** ¿Queda alguna cantidad escrita en un renglón que aún se puede devolver? (Un formato inválido cuenta.) */
    private boolean quedaAlgoPedido() {
        return cantidades.entrySet().stream().anyMatch(e -> !e.getValue().isDisabled()
                && !e.getValue().getText().isBlank() && pedidoPositivo(e.getKey(), e.getValue().getText()));
    }

    private static boolean pedidoPositivo(LineaVendida linea, String texto) {
        try {
            return linea.unidad().leer(texto.trim()) > 0;
        } catch (IllegalArgumentException e) {
            return true; // no se entiende: se trata como pedido (la validación normal lo señalará)
        }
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

    /** Lo que se autoriza: el efectivo que sale y, si fue fiado, lo que baja de su cuenta. */
    private static String queSeEntrega(Reembolso r) {
        String efectivo = "Se entregan " + Dinero.formato(r.efectivoCentavos()) + " en efectivo.";
        if (r.aFiadoCentavos() == 0) {
            return efectivo;
        }
        return "Se le fió a " + r.cliente() + ": debe " + Dinero.formato(r.aFiadoCentavos()) + " menos. "
                + (r.efectivoCentavos() == 0 ? "No se entrega efectivo." : efectivo);
    }

    /** Texto para avisar al cajero cuánto entregar, identificando la devolución. */
    public static String avisoReembolso(long folio, Reembolso r) {
        String efectivo = "entrega " + Dinero.formato(r.efectivoCentavos()) + " en efectivo al cliente.";
        return "Devolución del folio " + folio + ": " + (r.aFiadoCentavos() == 0 ? efectivo
                : r.cliente() + " debe " + Dinero.formato(r.aFiadoCentavos()) + " menos"
                        + (r.efectivoCentavos() == 0 ? ". No entregues efectivo." : "; " + efectivo));
    }
}
