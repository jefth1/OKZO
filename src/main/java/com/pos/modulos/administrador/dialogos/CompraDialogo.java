package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Contacto;
import com.pos.core.model.Finanzas.Compra;
import com.pos.core.model.Finanzas.Pago;
import com.pos.core.model.Finanzas.ProductoDeProveedor;
import com.pos.core.model.Finanzas.RenglonCompra;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.service.CompraService;
import com.pos.core.service.DineroService;
import com.pos.core.service.ValidacionException;
import com.pos.core.session.Sesion;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.administrador.dialogos.Campos.CampoInvalido;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Sonido;
import com.pos.modulos.trabajador.dialogos.BusquedaDialogo;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javafx.geometry.HPos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

/**
 * Compra a un proveedor: ya trae la lista de lo que se le compra (del inventario), con su último costo; solo se escribe
 * cuánto llegó. Los renglones sin cantidad no cuentan. Al registrar, los productos entran al inventario y el pago queda
 * anotado.
 *
 * <p>También agrega los productos a una compra que se pagó en la caja sin detallarlos.
 */
public class CompraDialogo extends Dialogo<Compra> {

    /** Renglones que trae de entrada; si el proveedor surte más, los demás se agregan con F2. */
    private static final int MAX_RENGLONES = 60;

    private final Contacto proveedor;
    /** Compra ya anotada a la que se le agregan productos, o null si es una compra nueva. */
    private final Compra existente;
    private final boolean veCostos;
    private final GridPane rejilla = new GridPane();
    private final List<Renglon> renglones = new ArrayList<>();
    private final Label vacio = new Label("Aún no hay productos de este proveedor. Agrégalos con «Agregar otro producto»; "
            + "la próxima vez ya aparecerán aquí.");
    private final TextField total = new TextField();
    private final Label ayudaTotal = new Label();
    private final ToggleGroup pago = new ToggleGroup();
    private final TextField nota = new TextField();
    private final BotonTecla agregar = BotonTecla.de("Agregar otro producto  F2");
    /** El total lo escribió el usuario: ya no sigue a la suma de los productos. */
    private boolean totalPropio;
    /** Un campo se está llenando solo (costo ↔ importe ↔ total): no es captura del usuario. */
    private boolean llenando;

    /** @param existente compra sin productos a la que se le agregan, o null para registrar una nueva */
    public CompraDialogo(Contacto proveedor, Compra existente, boolean veCostos) {
        super((existente == null ? "Compra a " : "Productos de la compra a ") + proveedor.nombre());
        this.proveedor = proveedor;
        this.existente = existente;
        this.veCostos = veCostos;
        tarjeta.getStyleClass().add("dialogo-ancho");

        Label ayuda = new Label((existente == null ? "" : "Se pagaron " + Dinero.formato(existente.totalCentavos()) + " el "
                + Fechas.dia(existente.fecha()) + "; aquí solo entra la mercancía, sin contar otro gasto. ")
                + "Escanea un producto o búscalo en la lista y escribe cuánto llegó; los que dejes vacíos no se registran. "
                + "Puedes poner el costo por unidad o lo que pagaste por todo: el otro se calcula.");
        ayuda.getStyleClass().add("texto-suave");
        ayuda.setWrapText(true);
        ayuda.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        vacio.setWrapText(true);
        vacio.getStyleClass().add("estado-vacio");
        agregar.setOnAction(e -> agregarOtro());
        prepararRejilla();
        List<ProductoDeProveedor> suyos = Contenedor.compras().productosDe(proveedor.id());
        if (suyos.size() > MAX_RENGLONES) {
            // Los que se han comprado hace menos; luego otra vez por nombre
            suyos = suyos.stream().sorted(Comparator.comparing((ProductoDeProveedor p) ->
                            p.ultimaCompra() == null ? "" : p.ultimaCompra()).reversed()).limit(MAX_RENGLONES)
                    .sorted(Comparator.comparing(p -> p.producto().nombre(), String.CASE_INSENSITIVE_ORDER)).toList();
        }
        suyos.forEach(p -> nuevoRenglon(p.producto(), p.ultimoCostoCentavos()));
        cuerpo.getChildren().addAll(ayuda, vacio, rejilla, agregar);

        if (existente == null) {
            total.setPromptText("Se suma solo; cámbialo si la nota dice otra cosa");
            total.textProperty().addListener((o, a, n) -> {
                if (!llenando) {
                    totalPropio = !n.isBlank();
                    actualizarTotal();
                }
            });
            nota.setPromptText("Opcional, por ejemplo: factura 1234");
            nota.setTextFormatter(new TextFormatter<String>(c ->
                    c.getControlNewText().length() <= DineroService.MAX_DETALLE ? c : null));
            total.setOnAction(e -> guardar());
            nota.setOnAction(e -> guardar());
            cuerpo.getChildren().addAll(Campos.campo("Total de la compra", total, ayudaTotal),
                    Campos.campo("¿Cómo se pagó?", pagos()), Campos.campo("Nota", nota));
        }
        actualizarTotal();
        botonCancelar();
        // En los renglones Enter baja al siguiente producto: F12 termina desde cualquier campo, como al cobrar
        boton((existente == null ? "Registrar compra" : "Agregar al inventario") + "  F12", true, this::guardar);
    }

    private FlowPane pagos() {
        FlowPane opciones = new FlowPane();
        opciones.getStyleClass().add("opciones");
        boolean cajaAbierta = Contenedor.turnos().abierto().isPresent()
                && Contenedor.permisos().deLaSesion().contains(Permiso.MOVER_DINERO);
        boolean jefe = Sesion.vigente().map(s -> s.usuario().esJefe()).orElse(false);
        for (Pago p : Pago.values()) {
            if (p == Pago.FUERA && !jefe) {
                continue; // un cajero paga de la caja o lo deja a deber
            }
            ToggleButton b = BotonTecla.ponerEn(new ToggleButton(p == Pago.CAJA && !cajaAbierta ? "De la caja (cerrada)"
                    : p.etiqueta()), "F" + (5 + p.ordinal())); // cada una la suya, aunque falte otra
            b.getStyleClass().add("chip");
            b.setUserData(p);
            b.setToggleGroup(pago);
            b.setDisable(p == Pago.CAJA && !cajaAbierta);
            opciones.getChildren().add(b);
        }
        Controles.evitarDeseleccion(pago); // ninguno elegido de entrada: uno equivocado descuadra el corte
        return opciones;
    }

    // ---------- Renglones ----------

    private void prepararRejilla() {
        rejilla.getStyleClass().add("rejilla-compra");
        ColumnConstraints nombre = new ColumnConstraints();
        nombre.setHgrow(Priority.ALWAYS);
        rejilla.getColumnConstraints().add(nombre);
        for (int i = 0; i < 4; i++) {
            ColumnConstraints numero = new ColumnConstraints();
            numero.setHalignment(HPos.RIGHT);
            rejilla.getColumnConstraints().add(numero);
        }
        String[] titulos = {"Producto", "Hay", "Llegaron", "Costo c/u", "Importe"};
        for (int i = 0; i < titulos.length; i++) {
            Label t = new Label(titulos[i]);
            t.getStyleClass().add("texto-suave");
            rejilla.add(t, i, 0);
        }
    }

    private Renglon nuevoRenglon(Producto p, long ultimoCosto) {
        Renglon r = new Renglon(p, ultimoCosto);
        renglones.add(r);
        rejilla.addRow(renglones.size(), r.nombre, r.hay, r.cantidad, r.costo, r.importe);
        vacio.setVisible(false);
        vacio.setManaged(false);
        return r;
    }

    private void agregarOtro() {
        new BusquedaDialogo(false).mostrar(capas(), a -> intentar(() -> irA(a.producto())));
    }

    /** Escanear lleva a la cantidad de ese producto (si no estaba, lo agrega): se recibe caja por caja, sin ratón. */
    @Override
    protected boolean alEscanear(String codigo) {
        intentar(() -> Contenedor.catalogo().conCodigo(codigo).ifPresentOrElse(a -> {
            irA(a.producto());
            if (a.paquete() != null) {
                int trae = a.paquete().piezas();
                avisar("Ese código es de «" + a.paquete().nombre() + "», que trae " + trae + " piezas. Si llegaron 4, escribe "
                        + "4x" + trae + ".");
            }
        }, () -> {
            Sonido.alerta();
            error("Ningún producto tiene el código «" + codigo + "». Búscalo por su nombre con F2, o dalo de alta en "
                    + "Productos.");
        }));
        return true;
    }

    private void irA(Producto p) {
        Renglon r = renglones.stream().filter(x -> x.producto.id() == p.id()).findFirst().orElseGet(() -> {
            // La búsqueda no trae el costo: se lee aparte (viene en 0 si quien captura no puede verlo)
            Producto completo = Contenedor.productos().buscar(p.id());
            return nuevoRenglon(completo, completo.costoCentavos());
        });
        siguiente = r.cantidad;
        javafx.application.Platform.runLater(r.cantidad::requestFocus);
    }

    /** Dónde queda el foco al volver de la búsqueda. */
    private TextField siguiente;

    /** Un producto de la compra: cantidad, costo por unidad e importe (los dos últimos se calculan entre sí). */
    private final class Renglon {

        final Producto producto;
        final Label nombre = new Label();
        final Label hay = new Label();
        final TextField cantidad = campo(5);
        final TextField costo = campo(6);
        final TextField importe = campo(7);
        /** Lo último que se escribió fue el importe: el costo sale de él (y no al revés). */
        boolean mandaImporte;

        Renglon(Producto p, long ultimoCosto) {
            producto = p;
            nombre.setText(p.nombre());
            nombre.setMinWidth(0);
            String marca = p.marcaResurtir();
            hay.setText((marca == null ? "" : marca + " · ") + p.unidad().formato(p.existencia()));
            hay.getStyleClass().add(marca == null ? "texto-suave" : "etiqueta-stock-bajo");
            hay.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            cantidad.setPromptText(p.esGranel() ? "kg" : "pzas");
            cantidad.setAccessibleText("Cuánto llegó de " + p.nombre());
            costo.setAccessibleText("Costo por unidad de " + p.nombre());
            importe.setAccessibleText("Importe de " + p.nombre());
            if (veCostos && ultimoCosto > 0) {
                costo.setText(Campos.montoParaEditar(ultimoCosto));
            }
            cantidad.textProperty().addListener((o, a, n) -> calcular(mandaImporte));
            costo.textProperty().addListener((o, a, n) -> calcularSiEscribe(false));
            importe.textProperty().addListener((o, a, n) -> calcularSiEscribe(true));
            for (TextField t : List.of(cantidad, costo, importe)) {
                t.setOnAction(e -> irAlSiguiente(this));
            }
        }

        private void calcularSiEscribe(boolean escribeImporte) {
            if (!llenando) {
                mandaImporte = escribeImporte && !importe.getText().isBlank();
                calcular(mandaImporte);
            }
        }

        /** Llena el importe con cantidad × costo o, si se escribió el importe, el costo con importe ÷ cantidad. */
        private void calcular(boolean desdeImporte) {
            llenando = true;
            try {
                long c = producto.unidad().leer(cantidad.getText());
                if (desdeImporte) {
                    Long unitario = CompraService.costoUnitario(new RenglonCompra(producto.id(), producto.unidad(), c, null,
                            Dinero.aCentavos(importe.getText())));
                    costo.setText(unitario == null ? "" : Campos.montoParaEditar(unitario));
                } else {
                    importe.setText(costo.getText().isBlank() || c == 0 ? ""
                            : Campos.montoParaEditar(producto.unidad().importe(Dinero.aCentavos(costo.getText()), c)));
                }
            } catch (IllegalArgumentException | ArithmeticException e) {
                if (!desdeImporte) {
                    importe.clear(); // a medio escribir: todavía no hay importe que mostrar
                }
            } finally {
                llenando = false;
            }
            actualizarTotal();
        }

        /** Lo que se registra, o null si no llegó nada de este producto. */
        RenglonCompra leer() {
            long c = Campos.leerCantidad(cantidad, producto.unidad(), "cuánto llegó de «" + producto.nombre() + "»");
            if (c == 0) {
                if (mandaImporte) {
                    throw new CampoInvalido(cantidad, "Escribe cuánto llegó de «" + producto.nombre() + "».");
                }
                return null;
            }
            long monto = mandaImporte ? Campos.leerMonto(importe, "el importe de «" + producto.nombre() + "»", 0L)
                    : Campos.leerMonto(costo, "el costo de «" + producto.nombre() + "»", 0L);
            Long valor = monto == 0 ? null : monto;
            return new RenglonCompra(producto.id(), producto.unidad(), c, mandaImporte ? null : valor,
                    mandaImporte ? valor : null);
        }
    }

    private static TextField campo(int columnas) {
        TextField t = new TextField();
        t.setPrefColumnCount(columnas);
        t.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        t.setStyle("-fx-alignment: center-right;");
        return t;
    }

    /** Enter baja a la cantidad del siguiente producto; en el último, al total (o registra, si solo son productos). */
    private void irAlSiguiente(Renglon r) {
        int i = renglones.indexOf(r) + 1;
        if (i < renglones.size()) {
            renglones.get(i).cantidad.requestFocus();
        } else if (existente == null) {
            total.requestFocus();
            total.selectAll();
        } else {
            guardar();
        }
    }

    // ---------- Total y guardar ----------

    private List<RenglonCompra> leerRenglones() {
        return renglones.stream().map(Renglon::leer).filter(java.util.Objects::nonNull).toList();
    }

    private void actualizarTotal() {
        if (existente != null) {
            return;
        }
        long suma;
        long sinCosto;
        try {
            List<RenglonCompra> llegaron = leerRenglones();
            suma = CompraService.suma(llegaron);
            sinCosto = llegaron.stream().filter(r -> CompraService.costoUnitario(r) == null).count();
        } catch (RuntimeException e) {
            return; // un campo a medio escribir: el total espera
        }
        if (!totalPropio) {
            llenando = true;
            total.setText(suma == 0 ? "" : Campos.montoParaEditar(suma));
            llenando = false;
        }
        ayudaTotal.setText(suma == 0 ? "Si todavía no tienes los productos a la mano, escribe solo lo que se pagó y "
                + "agrégalos después." : totalPropio ? "Los productos suman " + Dinero.formato(suma)
                + "; cuenta como gasto el total que escribiste." : "Es la suma de los productos" + (sinCosto == 0 ? "."
                : sinCosto == 1 ? "; a uno le falta el costo." : "; a " + sinCosto + " les falta el costo."));
    }

    /** Lo raro que ya se confirmó en otro renglón: F12 pasa a preguntar por el siguiente. */
    private final Set<String> confirmados = new HashSet<>();

    /** Pregunta, uno por uno, por los productos con una cantidad o un costo que parece dedazo. */
    private boolean sinDedazos(List<RenglonCompra> llegaron) {
        for (RenglonCompra l : llegaron) {
            Renglon r = renglones.stream().filter(x -> x.producto.id() == l.productoId()).findFirst().orElseThrow();
            String rareza = EntradaDialogo.rareza(r.producto, l.cantidad(), CompraService.costoUnitario(l));
            if (rareza == null || confirmados.contains(rareza)) {
                continue;
            }
            if (!confirmado(rareza, EntradaDialogo.esMucho(l.unidad(), l.cantidad()) ? r.cantidad
                    : r.mandaImporte ? r.importe : r.costo)) {
                return false;
            }
            confirmados.add(rareza);
        }
        return true;
    }

    private void guardar() {
        Compra hecha;
        try {
            limpiarError();
            List<RenglonCompra> llegaron = leerRenglones();
            if (!sinDedazos(llegaron)) {
                return;
            }
            if (existente != null) {
                hecha = Contenedor.compras().agregarProductos(existente.id(), llegaron);
            } else {
                Long escrito = totalPropio ? Long.valueOf(Campos.leerMonto(total, "el total de la compra", null)) : null;
                hecha = Contenedor.compras().registrar(proveedor.id(), llegaron, escrito,
                        pago.getSelectedToggle() == null ? null : (Pago) pago.getSelectedToggle().getUserData(),
                        nota.getText());
            }
        } catch (CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
            return;
        } catch (ValidacionException e) {
            error(e.getMessage());
            return;
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola
            error("No se pudo registrar la compra por un problema técnico; no se cambió nada. Vuelve a intentarlo.");
            return;
        }
        aceptar(hecha); // fuera del try: ya quedó registrada
    }

    @Override
    protected Node enfoqueInicial() {
        return siguiente != null ? siguiente : renglones.isEmpty() ? agregar : renglones.get(0).cantidad;
    }
}
