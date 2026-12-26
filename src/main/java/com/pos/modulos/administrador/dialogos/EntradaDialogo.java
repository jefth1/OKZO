package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Finanzas.Compra;
import com.pos.core.model.Inventario.CambioExistencia;
import com.pos.core.model.Inventario.Proveedor;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.service.InventarioService.InventarioDesactualizadoException;
import com.pos.core.service.InventarioService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.administrador.dialogos.Campos.CampoInvalido;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Elegible;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/**
 * Llegó mercancía de un producto: cantidad, costo por unidad (si viene, pasa a ser el costo del
 * producto), proveedor y nota. Costo y proveedor empiezan vacíos: son datos de ESTA compra; los del
 * catálogo se muestran como referencia y se adoptan con un botón.
 */
public class EntradaDialogo extends Dialogo<CambioExistencia> {

    private Producto producto;
    private final Label que = new Label();
    private final TextField cantidad = new TextField();
    private final TextField costo = new TextField();
    private final ComboBox<Elegible> proveedor = new ComboBox<>();
    private final TextField nota = new TextField();
    private final Label queda = new Label();
    private final Label referencia = new Label();
    /** Al proveedor ya se le anotó una compra sin productos (p. ej. se le pagó en la caja): esta entrada es parte de ella. */
    private final CheckBox deLaCompra = new CheckBox();
    private Compra compra;
    private final BotonTecla usarCatalogo = BotonTecla.de("Usar último costo y proveedor  F4");
    private final Label etiquetaCosto = new Label();
    /** Un cajero sin «Cambiar precios y costos» captura el costo de la factura, pero no ve el del catálogo. */
    private final boolean veCostos;

    public EntradaDialogo(Producto producto, List<Proveedor> proveedores, boolean veCostos) {
        super("Entrada de mercancía");
        this.veCostos = veCostos;
        usarCatalogo.poner(veCostos ? "Usar último costo y proveedor  F4" : "Usar el proveedor de siempre  F4");
        que.getStyleClass().add("subtitulo");
        que.setWrapText(true);
        costo.setPromptText("Opcional: a cuánto lo compraste");
        nota.setPromptText("Por ejemplo: factura 1234 (opcional)");
        nota.setTextFormatter(new javafx.scene.control.TextFormatter<String>(c ->
                c.getControlNewText().length() <= InventarioService.MAX_NOTA ? c : null));
        proveedor.getItems().add(new Elegible(null, "Sin proveedor"));
        proveedores.forEach(p -> proveedor.getItems().add(new Elegible(p.id(), p.nombre())));
        proveedor.setMaxWidth(Double.MAX_VALUE);
        proveedor.getSelectionModel().select(0);
        deLaCompra.setWrapText(true);
        deLaCompra.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        proveedor.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> buscarCompra());
        buscarCompra();
        queda.getStyleClass().add("texto-suave");
        referencia.getStyleClass().add("texto-suave");
        referencia.setWrapText(true);
        usarCatalogo.setOnAction(e -> usarDatosDelCatalogo());
        cantidad.textProperty().addListener((o, a, n) -> actualizarQueda());
        mostrarProducto(producto);

        for (TextField campo : List.of(cantidad, costo, nota)) {
            campo.setOnAction(e -> guardar());
        }
        javafx.scene.layout.VBox campoCosto = Campos.campo("", costo, new Label(veCostos
                ? "Un costo mayor que cero actualiza el del producto. Vacío o 0: se conserva el anterior."
                : "El de la factura. Queda en la entrada; el costo del producto lo actualiza el jefe."));
        // El rótulo del costo cambia con la unidad vigente ("por pieza" / "por kilo")
        campoCosto.getChildren().set(0, etiquetaCosto);
        etiquetaCosto.setLabelFor(costo);
        actualizarEtiquetaCosto();
        cuerpo.getChildren().addAll(que,
                Campos.campo("Cantidad que llegó", cantidad, queda),
                campoCosto,
                Campos.campo("Proveedor", proveedor), deLaCompra,
                referencia, usarCatalogo,
                Campos.campo("Nota", nota));
        botonCancelar();
        boton("Registrar entrada  Enter", true, this::guardar);
    }

    /** Si la mercancía es de una compra ya anotada, su costo no debe contar otra vez como dinero invertido. */
    private void buscarCompra() {
        Elegible p = proveedor.getValue();
        compra = null;
        if (p != null && p.id() != null) {
            try {
                compra = Contenedor.compras().sinDetallar(p.id()).orElse(null);
            } catch (RuntimeException e) {
                e.printStackTrace(); // sin la pregunta, la entrada se registra como siempre
            }
        }
        if (compra != null) {
            deLaCompra.setText("Es de la compra del " + Fechas.dia(compra.fecha())
                    + (veCostos ? " por " + Dinero.formato(compra.totalCentavos()) : "")
                    + ", ya anotada sin sus productos (no se cuenta otro gasto)");
        }
        deLaCompra.setSelected(compra != null);
        deLaCompra.setVisible(compra != null);
        deLaCompra.setManaged(compra != null);
    }

    /** Pone en pantalla el producto (al abrir o al refrescarlo porque cambió). */
    private void mostrarProducto(Producto p) {
        if (this.producto != null && this.producto.unidad() != p.unidad()) {
            // Cantidad y costo estaban en la otra unidad: se vuelven a capturar
            cantidad.clear();
            costo.clear();
        }
        this.producto = p;
        actualizarEtiquetaCosto();
        que.setText(p.nombre() + " · existencia actual: " + p.unidad().formato(p.existencia()));
        cantidad.setPromptText(Campos.ejemploCantidad(p.unidad()));
        String proveedorHabitual = proveedor.getItems().stream()
                .filter(e -> e.id() != null && e.id().equals(p.proveedorId())).map(Elegible::nombre).findFirst().orElse(null);
        boolean hayReferencia = (veCostos && p.costoCentavos() > 0) || proveedorHabitual != null;
        referencia.setText(veCostos
                ? "En el catálogo: " + (p.costoCentavos() > 0 ? "último costo " + Dinero.formato(p.costoCentavos()) : "sin costo")
                        + (proveedorHabitual == null ? "" : " · proveedor " + proveedorHabitual) + "."
                : "Proveedor de siempre: " + proveedorHabitual + ".");
        referencia.setVisible(hayReferencia);
        referencia.setManaged(hayReferencia);
        usarCatalogo.setVisible(hayReferencia);
        usarCatalogo.setManaged(hayReferencia);
        actualizarQueda();
    }

    private void actualizarEtiquetaCosto() {
        if (producto != null) {
            etiquetaCosto.setText("Costo por " + (producto.esGranel() ? "kilo" : "pieza"));
        }
    }

    private void usarDatosDelCatalogo() {
        if (veCostos && producto.costoCentavos() > 0) {
            costo.setText(Campos.montoParaEditar(producto.costoCentavos()));
        }
        proveedor.getItems().stream().filter(e -> e.id() != null && e.id().equals(producto.proveedorId())).findFirst()
                .ifPresent(e -> proveedor.getSelectionModel().select(e));
        cantidad.requestFocus();
    }

    private void actualizarQueda() {
        try {
            long c = producto.unidad().leer(cantidad.getText());
            queda.setText("Quedará en " + producto.unidad().formato(producto.existencia() + c) + ".");
        } catch (IllegalArgumentException e) {
            queda.setText(" ");
        }
    }

    /**
     * Lo que casi siempre es un dedazo o un código escaneado sin querer, y cuesta notarlo después.
     *
     * @param costo a cuánto salió cada unidad, o null si no se sabe
     * @return qué se ve raro, o null si nada
     */
    static String rareza(Producto p, long cantidad, Long costo) {
        String por = p.esGranel() ? "kilo" : "pieza";
        if (esMucho(p.unidad(), cantidad)) {
            return "¿Llegaron " + p.unidad().formato(cantidad) + (p.esGranel() ? "" : " piezas") + " de «" + p.nombre() + "»?";
        }
        return costo == null || costo < p.precioCentavos() ? null : "«" + p.nombre() + "» se vende a "
                + Dinero.formato(p.precioCentavos()) + " por " + por + " y escribiste que cuesta " + Dinero.formato(costo) + ".";
    }

    /** Mil piezas o 200 kilos de una vez: en una tienda de la esquina casi nunca pasa. */
    static boolean esMucho(Unidad unidad, long cantidad) {
        return cantidad >= (unidad == Unidad.KG ? 200_000 : 1_000_000);
    }

    private void guardar() {
        try {
            limpiarError();
            if (cantidad.getText().isBlank()) {
                throw new CampoInvalido(cantidad, "Escribe cuánto llegó.");
            }
            long c = Campos.leerCantidad(cantidad, producto.unidad(), "la cantidad que llegó");
            Long costoCentavos = costo.getText().isBlank() ? null : Campos.leerMonto(costo, "el costo", null);
            if (!confirmado(rareza(producto, c, costoCentavos), esMucho(producto.unidad(), c) ? cantidad : costo)) {
                return;
            }
            aceptar(compra != null && deLaCompra.isSelected()
                    ? Contenedor.compras().entradaDeCompra(compra.id(), producto.id(), producto.unidad(), c, costoCentavos,
                            nota.getText())
                    : Contenedor.inventario().entrada(producto.id(), producto.unidad(), c, costoCentavos,
                            proveedor.getValue().id(), nota.getText()));
        } catch (CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
        } catch (InventarioDesactualizadoException e) {
            // El producto cambió (p. ej. de unidad): se muestra al día y se conserva lo capturado
            mostrarProducto(e.producto()); // tal como lo comparó el servicio
            error(e.getMessage() + " Vuelve a escribir la cantidad y el costo.");
            cantidad.requestFocus();
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return cantidad;
    }
}
