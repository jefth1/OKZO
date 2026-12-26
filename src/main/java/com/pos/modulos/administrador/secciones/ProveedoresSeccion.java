package com.pos.modulos.administrador.secciones;

import javafx.scene.control.TableColumn;
import com.pos.modulos.comun.Botones;
import com.pos.app.Contenedor;
import com.pos.core.model.Contacto;
import com.pos.core.model.DiasVisita;
import com.pos.core.model.Finanzas.Compra;
import com.pos.core.model.Finanzas.Pago;
import com.pos.core.model.Finanzas.ProductoDeProveedor;
import com.pos.core.model.Finanzas.ResumenProveedor;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.CompraDialogo;
import com.pos.modulos.administrador.dialogos.ContactoDialogo;
import com.pos.modulos.administrador.dialogos.PagarCompraDialogo;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Tablas;
import com.pos.modulos.trabajador.dialogos.AutorizacionDialogo;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Proveedores: qué días vienen, cuánto se les compra y qué. Arriba la lista con su próxima visita y lo gastado; abajo,
 * del proveedor elegido, los productos que se le compran (salen del inventario) y sus compras.
 *
 * <p>Un cajero con «Proveedores» ve días, teléfonos y productos, pero no cuánto se gasta.
 */
public class ProveedoresSeccion extends VistaSeccion {

    private final Label hoyVienen = new Label();
    private final CheckBox desactivados = new CheckBox("Ver desactivados");
    private final Button compra = Botones.conTecla("Registrar compra  Ctrl+E");
    private final Button nuevo = Botones.conTecla("Nuevo proveedor  Ctrl+N");
    private final Button editar = Botones.conTecla("Editar  Enter");
    private final Button estado = new Button("Desactivar");
    private final TableView<Contacto> tabla = Tablas.nueva("");
    private final TableView<ProductoDeProveedor> productos = Tablas.nueva("");
    private final TableView<Compra> compras = Tablas.nueva("");
    private final Label titulo = new Label();
    private final Label resumen = new Label();
    private final ToggleGroup vistas = new ToggleGroup();
    private final Button agregarProductos = new Button("Agregar sus productos");
    private final Button pagar = new Button("Pagar lo que se debe");
    private final Button anular = new Button("Anular compra");
    private final HBox accionesCompra = new HBox(agregarProductos, pagar, anular);
    private final VBox detalle;
    private Map<Long, ResumenProveedor> cifras = Map.of();

    public ProveedoresSeccion(PanelJefe panel) {
        super(panel, Seccion.PROVEEDORES);
        compra.getStyleClass().add("primario");
        compra.setOnAction(e -> registrarCompra());
        nuevo.setOnAction(e -> nuevo());
        editar.setOnAction(e -> editar());
        estado.setOnAction(e -> cambiarEstado());
        desactivados.setOnAction(e -> recargar());
        hoyVienen.setWrapText(true);
        hoyVienen.setMinHeight(Region.USE_PREF_SIZE);

        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Nombre",
                (Contacto c) -> c.nombre() + (c.activo() ? "" : " (desactivado)"), false), 13));
        TableColumn<Contacto, String> viene = Tablas.anchoMinimo(
                Tablas.columna("Viene", (Contacto c) -> DiasVisita.texto(c.diasVisita()), false), 9);
        tabla.getColumns().add(viene);
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Próxima visita", this::proximaVisita, false), 8));
        TableColumn<Contacto, String> ultima = Tablas.anchoMinimo(Tablas.columna("Última compra",
                (Contacto c) -> fecha(cifras(c).ultimaCompra()), false), 8);
        tabla.getColumns().add(ultima);
        secundarias(viene, ultima);
        if (veCostos()) {
            TableColumn<Contacto, String> mes = Tablas.anchoMinimo(Tablas.columna("Este mes",
                    (Contacto c) -> Dinero.formato(cifras(c).mesCentavos()), true), 7.5);
            tabla.getColumns().add(mes);
            secundarias(mes);
            tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Se le debe",
                    (Contacto c) -> cifras(c).porPagarCentavos() == 0 ? "—" : Dinero.formato(cifras(c).porPagarCentavos()), true), 7.5));
        } else {
            tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Teléfono",
                    (Contacto c) -> c.telefono().isBlank() ? "—" : c.telefono(), false), 9));
        }
        if (jefe) { // editar y desactivar siguen siendo del jefe
            tabla.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER) {
                    editar();
                    e.consume();
                }
            });
            tabla.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && elegido() != null) {
                    editar();
                }
            });
        }
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> mostrarDetalle());

        prepararDetalle();
        FlowPane arriba = new FlowPane(compra, nuevo, editar, estado, desactivados);
        arriba.getStyleClass().add("opciones");
        arriba.setAlignment(Pos.CENTER_LEFT);
        mostrarSi(compra, puede(Permiso.REGISTRAR_ENTRADAS));
        for (Node n : List.of(editar, estado, desactivados)) {
            mostrarSi(n, jefe);
        }
        ToggleButton verProductos = vista("Productos que le compras", productos);
        ToggleButton verCompras = vista("Compras", compras);
        mostrarSi(verCompras, veCostos());
        FlowPane pestanas = new FlowPane(verProductos, verCompras);
        pestanas.getStyleClass().add("opciones");
        mostrarSi(pestanas, veCostos());
        Controles.evitarDeseleccion(vistas);
        verProductos.setSelected(true);
        accionesCompra.getStyleClass().add("fila");
        accionesCompra.visibleProperty().bind(verCompras.selectedProperty());
        accionesCompra.managedProperty().bind(verCompras.selectedProperty());
        StackPane listas = new StackPane(productos, compras);
        VBox.setVgrow(listas, Priority.ALWAYS);
        VBox cuanto = new VBox(resumen); // en su caja: el resumen también se oculta solo cuando no hay qué decir
        detalle = new VBox(titulo, cuanto, pestanas, listas, accionesCompra);
        detalle.getStyleClass().add("grupo");
        VBox.setVgrow(detalle, Priority.ALWAYS);
        VBox.setVgrow(tabla, Priority.ALWAYS);
        getChildren().addAll(hoyVienen, arriba, tabla, detalle);
        secundario(editar, estado, desactivados, cuanto);
    }

    private void prepararDetalle() {
        titulo.getStyleClass().add("subtitulo");
        titulo.setWrapText(true);
        resumen.getStyleClass().add("texto-suave");
        resumen.setWrapText(true);
        resumen.setMinHeight(Region.USE_PREF_SIZE);
        productos.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Producto", (ProductoDeProveedor p) -> p.producto().nombre(), false), 15));
        productos.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Hay", (ProductoDeProveedor p) -> existencia(p.producto()), true), 9));
        TableColumn<ProductoDeProveedor, String> ultima = Tablas.anchoMinimo(Tablas.columna("Última compra",
                (ProductoDeProveedor p) -> fecha(p.ultimaCompra()), false), 8);
        TableColumn<ProductoDeProveedor, String> llegaron = Tablas.anchoMinimo(Tablas.columna("Han llegado",
                (ProductoDeProveedor p) -> p.producto().unidad().formato(p.cantidadComprada()), true), 7);
        productos.getColumns().add(ultima);
        productos.getColumns().add(llegaron);
        secundarias(ultima, llegaron);
        if (veCostos()) {
            productos.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Último costo", (ProductoDeProveedor p) ->
                    p.ultimoCostoCentavos() == 0 ? "—" : Dinero.formato(p.ultimoCostoCentavos()), true), 7.5));
            TableColumn<ProductoDeProveedor, String> gastado = Tablas.anchoMinimo(Tablas.columna("Gastado",
                    (ProductoDeProveedor p) -> Dinero.formato(p.gastadoCentavos()), true), 8);
            productos.getColumns().add(gastado);
            secundarias(gastado);
        }
        compras.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Fecha", (Compra c) -> fecha(c.fecha()), false), 6.5));
        compras.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Qué se compró", ProveedoresSeccion::queSeCompro, false), 17));
        compras.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Total", (Compra c) -> Dinero.formato(c.totalCentavos()), true), 8));
        compras.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Pago", ProveedoresSeccion::textoPago, false), 10));
        TableColumn<Compra, String> quien = Tablas.anchoMinimo(Tablas.columna("Quién", Compra::usuario, false), 7);
        compras.getColumns().add(quien);
        secundarias(quien);
        compras.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarAccionesDeCompra());
        agregarProductos.setOnAction(e -> agregarProductos());
        pagar.setOnAction(e -> pagar());
        anular.setOnAction(e -> anular());
        mostrarSi(agregarProductos, puede(Permiso.REGISTRAR_ENTRADAS));
        mostrarSi(pagar, puede(Permiso.MOVER_DINERO));
    }

    private ToggleButton vista(String nombre, TableView<?> lista) {
        ToggleButton b = new ToggleButton(nombre);
        b.setToggleGroup(vistas);
        lista.setAccessibleText(nombre);
        lista.visibleProperty().bind(b.selectedProperty());
        return b;
    }

    // ---------- Textos ----------

    private ResumenProveedor cifras(Contacto c) {
        return cifras.getOrDefault(c.id(), ResumenProveedor.vacio(c.id()));
    }

    /** "Hoy", "Mañana", "jueves 24" o "—" si no tiene día fijo. */
    private String proximaVisita(Contacto c) {
        LocalDate hoy = hoy();
        LocalDate proxima = c.activo() ? DiasVisita.proxima(c.diasVisita(), hoy) : null;
        if (proxima == null) {
            return "—";
        }
        long faltan = proxima.toEpochDay() - hoy.toEpochDay();
        return faltan == 0 ? "Hoy" : faltan == 1 ? "Mañana"
                : proxima.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d", Fechas.ES_MX));
    }

    private static LocalDate hoy() {
        return LocalDate.now(Contenedor.reloj());
    }

    private static String existencia(Producto p) {
        return (p.marcaResurtir() == null ? "" : p.marcaResurtir() + " · ") + p.unidad().formato(p.existencia());
    }

    static String fecha(String marca) {
        return marca == null ? "—" : marca.substring(8, 10) + "/" + marca.substring(5, 7) + "/" + marca.substring(2, 4);
    }

    private static String queSeCompro(Compra c) {
        String que = c.sinProductos() ? "Faltan sus productos" : c.productos() == 1 ? c.detalle()
                : c.productos() + " productos: " + c.detalle();
        return (c.anulada() ? "Anulada · " : "") + que + (c.nota().isBlank() ? "" : " · " + c.nota());
    }

    private static String textoPago(Compra c) {
        if (c.suelta()) {
            return "Entrada de Inventario";
        }
        return c.pago() == Pago.PENDIENTE ? "Se debe" : c.pago() == Pago.CAJA ? "De la caja" : "Con otro dinero";
    }

    // ---------- Cargar ----------

    @Override
    public void alMostrar() {
        recargar();
    }

    @Override
    public Node enfoqueInicial() {
        return tabla.getItems().isEmpty() ? nuevo : tabla;
    }

    @Override
    public boolean atajo(KeyEvent e) {
        if (e.isShortcutDown() && e.getCode() == KeyCode.N) {
            nuevo();
            return true;
        }
        if (e.isShortcutDown() && e.getCode() == KeyCode.E && compra.isManaged()) {
            registrarCompra();
            return true;
        }
        return false;
    }

    /** @return true si la lista quedó al día */
    private boolean recargar() {
        Contacto antes = elegido();
        boolean bien = intentar(() -> {
            List<Contacto> lista = Contenedor.proveedores().listar(desactivados.isSelected());
            cifras = Contenedor.compras().resumenes();
            tabla.getItems().setAll(lista);
            Tablas.mensajeVacio(tabla, "Aún no hay proveedores. Da de alta el primero con «Nuevo proveedor».");
            mostrarQuienViene(lista);
            Contacto elegir = lista.stream().filter(c -> antes != null && c.id() == antes.id()).findFirst()
                    .orElse(lista.isEmpty() ? null : lista.get(0));
            if (elegir != null) {
                seleccionar(elegir.id());
            }
        });
        mostrarDetalle();
        return bien;
    }

    private void mostrarQuienViene(List<Contacto> lista) {
        List<String> nombres = lista.stream().filter(Contacto::activo)
                .filter(c -> DiasVisita.viene(c.diasVisita(), hoy())).map(Contacto::nombre).toList();
        hoyVienen.setText(nombres.isEmpty() ? "Hoy no viene ningún proveedor con día fijo."
                : "Hoy " + (nombres.size() == 1 ? "viene " : "vienen ") + enumerar(nombres) + ".");
    }

    /** "Bimbo", "Bimbo y Lala" o "Bimbo, Lala y Sabritas". También lo usa Inicio. */
    static String enumerar(List<String> nombres) {
        return nombres.size() < 2 ? String.join("", nombres)
                : String.join(", ", nombres.subList(0, nombres.size() - 1)) + " y " + nombres.get(nombres.size() - 1);
    }

    private void seleccionar(long id) {
        tabla.getItems().stream().filter(c -> c.id() == id).findFirst().ifPresent(c -> {
            tabla.getSelectionModel().select(c);
            javafx.application.Platform.runLater(() -> Tablas.desplazarA(tabla, c));
        });
    }

    private Contacto elegido() {
        return tabla.getSelectionModel().getSelectedItem();
    }

    private void mostrarDetalle() {
        Contacto c = elegido();
        compra.setDisable(c == null || !c.activo());
        editar.setDisable(c == null);
        estado.setDisable(c == null);
        estado.setText(c != null && !c.activo() ? "Reactivar" : "Desactivar");
        mostrarSi(detalle, c != null);
        productos.getItems().clear();
        compras.getItems().clear();
        if (c == null) {
            return;
        }
        titulo.setText(c.nombre() + (c.telefono().isBlank() ? "" : " · " + c.telefono()));
        ResumenProveedor r = cifras(c);
        resumen.setText(String.join(" · ", java.util.stream.Stream.of(
                        veCostos() ? "Este mes le has comprado " + Dinero.formato(r.mesCentavos()) : "",
                        veCostos() ? "En total " + Dinero.formato(r.totalCentavos()) : "",
                        r.porPagarCentavos() > 0 ? "Se le deben " + Dinero.formato(r.porPagarCentavos()) : "", c.notas())
                .filter(t -> !t.isBlank()).toList()));
        mostrarSi(resumen, !resumen.getText().isEmpty());
        Tablas.mensajeVacio(productos, "Aún no hay productos de " + c.nombre() + ". Aparecen solos al registrar una compra o "
                + "al elegirlo como proveedor de un producto.");
        Tablas.mensajeVacio(compras, "Aún no hay compras a " + c.nombre() + ".");
        try {
            productos.getItems().setAll(Contenedor.compras().productosDe(c.id()));
            if (veCostos()) {
                compras.getItems().setAll(Contenedor.compras().deProveedor(c.id()));
                compras.getSelectionModel().selectFirst();
            }
        } catch (RuntimeException e) {
            if (!(e instanceof com.pos.core.service.ValidacionException)) {
                e.printStackTrace();
            }
            Tablas.mensajeVacio(productos, "No se pudieron cargar. Vuelve a elegir al proveedor para reintentar.");
            Tablas.mensajeVacio(compras, "No se pudieron cargar. Vuelve a elegir al proveedor para reintentar.");
        }
        actualizarAccionesDeCompra();
    }

    private void actualizarAccionesDeCompra() {
        Compra c = compras.getSelectionModel().getSelectedItem();
        boolean vigente = c != null && !c.suelta() && !c.anulada();
        agregarProductos.setDisable(!vigente);
        agregarProductos.setText(vigente && !c.sinProductos() ? "Agregar más productos" : "Agregar sus productos");
        pagar.setDisable(!vigente || !c.porPagar());
        anular.setDisable(!vigente);
    }

    // ---------- Acciones ----------

    private void registrarCompra() {
        Contacto c = elegido();
        if (c == null || !c.activo()) {
            error("Elige en la lista a qué proveedor le compraste.");
            return;
        }
        intentar(() -> panel.mostrar(new CompraDialogo(c, null, veCostos()), hecha -> confirmar(recargar(),
                "Compra a «" + c.nombre() + "» registrada: " + Dinero.formato(hecha.totalCentavos()) + (hecha.sinProductos()
                        ? ". Agrega sus productos cuando los tengas a la mano."
                        : ". " + (hecha.productos() == 1 ? "Entró 1 producto" : "Entraron " + hecha.productos() + " productos")
                                + " al inventario."))));
    }

    private void agregarProductos() {
        Contacto c = elegido();
        Compra elegida = compras.getSelectionModel().getSelectedItem();
        intentar(() -> panel.mostrar(new CompraDialogo(c, elegida, veCostos()), hecha -> confirmar(recargar(),
                "Los productos de «" + c.nombre() + "» entraron al inventario.")));
    }

    private void pagar() {
        Compra elegida = compras.getSelectionModel().getSelectedItem();
        intentar(() -> panel.mostrar(new PagarCompraDialogo(elegida), hecha -> confirmar(recargar(), "Se pagaron "
                + Dinero.formato(hecha.totalCentavos()) + " a «" + hecha.proveedor() + "».")));
    }

    private void anular() {
        Compra c = compras.getSelectionModel().getSelectedItem();
        panel.mostrar(new AutorizacionDialogo(Operacion.ANULAR_DINERO, "Anular la compra a " + c.proveedor() + " del "
                + fecha(c.fecha()) + " por " + Dinero.formato(c.totalCentavos()) + "."
                + (c.sinProductos() ? "" : " Lo que entró saldrá del inventario.")
                + (c.porPagar() ? "" : " Su pago también se anula; si salió de la caja y ya se hizo ese corte, el corte no cambia.")),
                a -> {
                    if (intentar(() -> Contenedor.compras().anular(c.id(), a))) {
                        confirmar(recargar(), "La compra quedó anulada.");
                    }
                });
    }

    private void nuevo() {
        panel.mostrar(new ContactoDialogo(Contenedor.proveedores(), "proveedor", null), c -> {
            boolean alDia = recargar();
            seleccionar(c.id());
            confirmar(alDia, "Se dio de alta «" + c.nombre() + "».");
        });
    }

    private void editar() {
        Contacto c = elegido();
        if (c != null) {
            panel.mostrar(new ContactoDialogo(Contenedor.proveedores(), "proveedor", c),
                    editado -> confirmar(recargar(), "Se guardaron los cambios de «" + editado.nombre() + "»."));
        }
    }

    private void cambiarEstado() {
        Contacto c = elegido();
        if (c == null) {
            return;
        }
        if (!c.activo()) {
            if (intentar(() -> Contenedor.proveedores().cambiarActivo(c.id(), true))) {
                confirmar(recargar(), "«" + c.nombre() + "» está activo otra vez.");
            }
            return;
        }
        panel.mostrar(new ConfirmacionDialogo("¿Desactivar «" + c.nombre() + "»?",
                "Ya no se ofrecerá en las listas. Sus compras se conservan y puedes reactivarlo cuando quieras.",
                "Desactivar"), ok -> {
            if (intentar(() -> Contenedor.proveedores().cambiarActivo(c.id(), false))) {
                confirmar(recargar(), "«" + c.nombre() + "» quedó desactivado.");
            }
        });
    }
}
