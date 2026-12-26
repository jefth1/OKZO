package com.pos.modulos.administrador.secciones;

import com.pos.app.Contenedor;
import com.pos.core.model.Inventario.CambioExistencia;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.service.ImportacionService.Accion;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.AjusteDialogo;
import com.pos.modulos.administrador.dialogos.CategoriasDialogo;
import com.pos.modulos.administrador.dialogos.EntradaDialogo;
import com.pos.modulos.administrador.dialogos.ImportarDialogo;
import com.pos.modulos.administrador.dialogos.MovimientosDialogo;
import com.pos.modulos.administrador.dialogos.ProductoDialogo;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Elegible;
import com.pos.modulos.comun.Tablas;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Productos: toda la mercancía en una pantalla. A la vista va lo de diario: buscar, dar de alta (Ctrl+N), editar (Enter) y
 * registrar lo que llegó (Ctrl+E). En «Ver más», ajustar la existencia (Ctrl+J), ver sus movimientos (Ctrl+M), filtrar,
 * desactivar, importar y exportar.
 *
 * <p>Arriba queda lo de la lista y abajo lo del producto elegido. La existencia no se escribe: cambia con una entrada, con un
 * ajuste y su motivo, o al vender.
 *
 * <p>Un cajero ve lo que el jefe le permite; sus altas quedan por aprobar y el jefe las revisa aquí («Revisar y aprobar»).
 * Desactivar, importar, exportar y las categorías son del jefe.
 */
public class ProductosSeccion extends VistaSeccion {

    /** Qué productos mostrar. Un solo selector: con letra grande en pantalla chica, la tabla conserva su alto. */
    private enum Mostrar {
        ACTIVOS("Activos"), POR_RESURTIR("Por resurtir"), POR_APROBAR("Por aprobar"),
        CON_DESACTIVADOS("Todos");

        private final String texto;

        Mostrar(String texto) {
            this.texto = texto;
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    private final TextField buscar = new TextField();
    private final ComboBox<Elegible> categoria = new ComboBox<>();
    private final ComboBox<Mostrar> mostrar = new ComboBox<>(FXCollections.observableArrayList(Mostrar.values()));
    private final FlowPane filtros = new FlowPane();
    private final TableView<Producto> tabla = Tablas.nueva("");
    private final BotonTecla editar = BotonTecla.de("Editar  Enter");
    private final BotonTecla estado = BotonTecla.de("Desactivar  Del");
    private final Map<Long, String> nombresCategoria = new HashMap<>();
    private final boolean puedeDarDeAlta = puede(Permiso.ALTA_PRODUCTOS);
    /** Abrir un producto para cambiar sus datos o su precio. */
    private final boolean puedeEditar = puede(Permiso.ALTA_PRODUCTOS) || puede(Permiso.PRECIOS_Y_COSTOS);
    private final boolean puedeRecibir = puede(Permiso.REGISTRAR_ENTRADAS);
    private final boolean puedeAjustar = puede(Permiso.AJUSTAR_EXISTENCIAS);
    /** Mientras se acomodan los filtros no se recarga la tabla en cada cambio. */
    private boolean acomodando;

    public ProductosSeccion(PanelJefe panel) {
        super(panel, Seccion.PRODUCTOS);
        buscar.setPromptText("Escanea, o escribe el nombre o el código");
        HBox.setHgrow(buscar, Priority.ALWAYS);
        buscar.textProperty().addListener((o, a, n) -> alFiltrar());
        Tablas.conBusqueda(buscar, tabla, () -> {
            mostrarSolo(Mostrar.ACTIVOS);
            recargar();
        });
        categoria.setAccessibleText("Categoría");
        categoria.setOnAction(e -> alFiltrar());
        mostrar.getSelectionModel().select(Mostrar.ACTIVOS);
        mostrar.setAccessibleText("Mostrar");
        mostrar.setOnAction(e -> alFiltrar());

        Button nuevo = accion("Nuevo producto  Ctrl+N", this::nuevo, puedeDarDeAlta);
        nuevo.getStyleClass().add("primario");
        HBox busqueda = new HBox(buscar, nuevo);
        busqueda.getStyleClass().add("fila");
        busqueda.setAlignment(Pos.CENTER_LEFT);

        Button categorias = accion("Editar categorías…", () -> panel.mostrar(new CategoriasDialogo(this::alMostrar), x -> { }), jefe);
        Button importar = accion("Importar productos…", this::importar, jefe);
        Button excel = accion("Exportar a Excel", this::exportar, jefe);
        Label etiquetaMostrar = new Label("Mostrar");
        etiquetaMostrar.setLabelFor(mostrar);
        HBox suMostrar = new HBox(etiquetaMostrar, mostrar);
        suMostrar.getStyleClass().add("fila");
        suMostrar.setAlignment(Pos.CENTER_LEFT);
        filtros.getChildren().addAll(categoria, categorias, suMostrar, importar, excel);
        filtros.getStyleClass().add("opciones");
        filtros.setRowValignment(javafx.geometry.VPos.CENTER);

        columnas();
        VBox.setVgrow(tabla, Priority.ALWAYS);
        tabla.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
                abrir();
            } else if (e.getCode() == KeyCode.DELETE && jefe && elegido() != null && elegido().activo()) {
                e.consume();
                cambiarEstado();
            }
        });
        tabla.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && elegido() != null) {
                abrir();
            }
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarBotones());

        editar.setOnAction(e -> editar());
        mostrarSi(editar, puedeEditar);
        estado.setOnAction(e -> cambiarEstado());
        mostrarSi(estado, jefe);
        Button ajuste = accion("Ajustar existencia  Ctrl+J", this::ajustar, puedeAjustar);
        Button movimientos = accion("Movimientos  Ctrl+M", this::movimientos, true);
        FlowPane acciones = new FlowPane(editar, accion("Registrar entrada  Ctrl+E", this::entrada, puedeRecibir), ajuste,
                movimientos, estado);
        acciones.getStyleClass().add("opciones");
        getChildren().addAll(busqueda, filtros, tabla, acciones);
        secundario(categorias, importar, excel, ajuste, movimientos, estado);
        verMas.alCambiar(ver -> mostrarFiltros());
    }

    private static Button accion(String texto, Runnable hacer, boolean permitida) {
        BotonTecla b = BotonTecla.de(texto);
        b.setOnAction(e -> hacer.run());
        mostrarSi(b, permitida);
        return b;
    }

    /**
     * Anchos mínimos en em: con letra grande en un monitor chico la tabla se desplaza, no corta cifras. Con la letra
     * normal caben todas en 1280 de ancho.
     */
    private void columnas() {
        TableColumn<Producto, String> codigo = Tablas.anchoMinimo(
                Tablas.columna("Código", p -> p.codigoBarras() == null ? "—" : p.codigoBarras(), false), 8);
        TableColumn<Producto, String> suCategoria = Tablas.anchoMinimo(Tablas.columna("Categoría",
                p -> p.categoriaId() == null ? "—" : nombresCategoria.getOrDefault(p.categoriaId(), "—"), false), 5.5);
        tabla.getColumns().add(codigo);
        tabla.getColumns().add(Tablas.anchoMinimo(CeldasProducto.nombre(), 14.5));
        tabla.getColumns().add(suCategoria);
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Precio",
                p -> Dinero.formato(p.precioCentavos()) + (p.esGranel() ? " / kg" : ""), true), 6.8));
        secundarias(codigo, suCategoria);
        if (veCostos()) { // un cajero sin «Cambiar precios y costos» no ve costos (el servicio tampoco se los da)
            TableColumn<Producto, String> costo = Tablas.anchoMinimo(Tablas.columna("Costo",
                    p -> p.costoCentavos() == 0 ? "—" : Dinero.formato(p.costoCentavos()), true), 5.2);
            tabla.getColumns().add(costo);
            secundarias(costo);
        }
        tabla.getColumns().add(Tablas.anchoMinimo(CeldasProducto.existencia(), 10.4));
        TableColumn<Producto, String> minimo = Tablas.anchoMinimo(Tablas.columna("Mínimo",
                p -> p.stockMinimo() == 0 ? "—" : p.unidad().formato(p.stockMinimo()), true), 5.2);
        tabla.getColumns().add(minimo);
        secundarias(minimo);
    }

    // ---------- La lista ----------

    @Override
    public void alMostrar() {
        intentar(this::leerCategorias);
        recargar();
    }

    private void leerCategorias() {
        List<Categoria> categorias = Contenedor.categorias().listar(true);
        nombresCategoria.clear();
        categorias.forEach(c -> nombresCategoria.put(c.id(), c.nombre()));
        Long elegida = categoriaElegida();
        acomodando = true;
        try {
            categoria.getItems().setAll(new Elegible(null, "Todas las categorías"));
            categorias.forEach(c -> categoria.getItems().add(
                    new Elegible(c.id(), c.nombre() + (c.activa() ? "" : " (desactivada)"))));
            categoria.getSelectionModel().select(categoria.getItems().stream()
                    .filter(e -> elegida != null && elegida.equals(e.id())).findFirst().orElse(categoria.getItems().get(0)));
        } finally {
            acomodando = false;
        }
    }

    private Long categoriaElegida() {
        return categoria.getValue() == null ? null : categoria.getValue().id();
    }

    private void alFiltrar() {
        if (!acomodando) {
            recargar();
        }
    }

    /** @return true si la lista quedó al día */
    private boolean recargar() {
        Long elegido = elegido() == null ? null : elegido().id();
        boolean bien = intentar(() -> {
            String texto = buscar.getText().trim();
            Mostrar cuales = mostrar.getValue();
            List<Producto> lista = Contenedor.productos().listar(new FiltroProductos(texto, categoriaElegida(),
                    cuales == Mostrar.CON_DESACTIVADOS, cuales == Mostrar.POR_RESURTIR));
            tabla.getItems().setAll(cuales == Mostrar.POR_APROBAR
                    ? lista.stream().filter(Producto::porAprobar).toList() : lista);
            if (tabla.getItems().isEmpty()) {
                Tablas.mensajeVacio(tabla, porQueVacia(texto, cuales));
            }
            seleccionar(elegido);
            if (elegido() == null && !texto.isEmpty() && !tabla.getItems().isEmpty()) {
                tabla.getSelectionModel().select(0); // lo que se acaba de escanear ya queda elegido
            }
        });
        mostrarFiltros();
        actualizarBotones();
        return bien;
    }

    private String porQueVacia(String texto, Mostrar cuales) {
        if (!texto.isEmpty()) {
            List<Producto> ocultos = Contenedor.productos().listar(new FiltroProductos(texto, null, true, false));
            if (!ocultos.isEmpty()) {
                return "«" + ocultos.get(0).nombre() + "» " + (ocultos.get(0).activo() ? "no entra en el filtro puesto"
                        : "está desactivado") + ". Para verlo, en «Ver más» elige mostrar «" + Mostrar.CON_DESACTIVADOS + "»"
                        + (categoriaElegida() == null ? "." : " y todas las categorías.");
            }
            return "Ningún producto coincide con «" + texto + "»." + (puedeDarDeAlta
                    ? " Con Ctrl+N lo das de alta" + (esCodigo(texto) ? " con ese código." : " con ese nombre.") : "");
        }
        if (cuales == Mostrar.POR_RESURTIR) {
            return "Ningún producto está agotado, en su mínimo ni en negativo.";
        }
        if (cuales == Mostrar.POR_APROBAR) {
            return "No hay productos por aprobar.";
        }
        if (categoriaElegida() != null) {
            return "No hay productos en esa categoría.";
        }
        return jefe ? "Aún no hay productos. Da de alta el primero con «Nuevo producto», o tráelos de otro programa: «Ver más» › "
                + "«Importar productos…»."
                : puedeDarDeAlta ? "Aún no hay productos. Da de alta uno con «Nuevo producto»: el jefe lo aprueba."
                : "Aún no hay productos.";
    }

    private static boolean esCodigo(String texto) {
        return texto.matches("\\d{4,}");
    }

    private void seleccionar(Long id) {
        if (id == null) {
            return;
        }
        tabla.getItems().stream().filter(p -> p.id() == id).findFirst().ifPresent(p -> {
            tabla.getSelectionModel().select(p);
            Platform.runLater(() -> Tablas.desplazarA(tabla, p));
        });
    }

    private Producto elegido() {
        return tabla.getSelectionModel().getSelectedItem();
    }

    /** Recogido no se ven, salvo que uno esté puesto: nunca falta un producto en la lista sin saber por qué. */
    private void mostrarFiltros() {
        mostrarSi(filtros, verMas.estaAbierto() || mostrar.getValue() != Mostrar.ACTIVOS || categoriaElegida() != null);
    }

    /** Deja un solo filtro, sin recargar. */
    private void mostrarSolo(Mostrar cuales) {
        acomodando = true;
        try {
            buscar.clear();
            mostrar.getSelectionModel().select(cuales);
            if (!categoria.getItems().isEmpty()) {
                categoria.getSelectionModel().select(0);
            }
        } finally {
            acomodando = false;
        }
    }

    /** Desde el aviso de Inicio: solo lo que espera la aprobación del jefe (la lista se lee al mostrar la sección). */
    public void mostrarPorAprobar() {
        mostrarSolo(Mostrar.POR_APROBAR);
    }

    /** Desde Inicio: solo lo que hay que comprar. */
    public void mostrarPorResurtir() {
        mostrarSolo(Mostrar.POR_RESURTIR);
    }

    // ---------- El producto elegido ----------

    private void actualizarBotones() {
        Producto p = elegido();
        editar.poner(jefe && p != null && p.porAprobar() && p.activo() ? "Revisar y aprobar  Enter" : "Editar  Enter");
        estado.poner(p != null && !p.activo() ? "Reactivar" : "Desactivar  Del");
    }

    /** El elegido, o null después de decir qué falta. */
    private Producto exigirElegido() {
        Producto p = elegido();
        if (p == null) {
            error("Primero elige un producto: escanéalo o búscalo por su nombre.");
        }
        return p;
    }

    /** Como {@link #exigirElegido}, además listo para mover su existencia. */
    private Producto exigirConExistencia() {
        Producto p = exigirElegido();
        if (p != null && p.porAprobar()) {
            error("«" + p.nombre() + "» está por aprobar: su mercancía entra cuando el jefe lo aprueba.");
            return null;
        }
        if (p != null && !p.activo()) {
            error("«" + p.nombre() + "» está desactivado: primero se reactiva.");
            return null;
        }
        return p;
    }

    /** Enter en la lista: editar; a quien solo recibe mercancía, la entrada. */
    private void abrir() {
        if (puedeEditar) {
            editar();
        } else if (puedeRecibir) {
            entrada();
        }
    }

    /** Qué puede cambiar quien tiene la sesión en el formulario del producto. */
    private ProductoDialogo.Alcance alcance() {
        return jefe ? ProductoDialogo.Alcance.JEFE : new ProductoDialogo.Alcance(false, puedeDarDeAlta,
                puede(Permiso.PRECIOS_Y_COSTOS), veCostos(), puedeRecibir);
    }

    private void nuevo() {
        String texto = buscar.getText().trim();
        boolean noEsta = !texto.isEmpty() && tabla.getItems().isEmpty();
        intentar(() -> {
            ProductoDialogo dialogo = new ProductoDialogo(null, Contenedor.categorias().listar(false),
                    Contenedor.productos().proveedores(), false, alcance(), null);
            if (noEsta) { // lo buscó, no está y lo da de alta: no lo vuelve a escribir
                dialogo.proponer(esCodigo(texto) ? texto : "", esCodigo(texto) ? "" : texto);
            }
            panel.mostrar(dialogo, p -> guardado(p, "Se dio de alta «" + p.nombre() + "»." + (p.porAprobar()
                    ? " Queda por aprobar: Caja lo venderá cuando el jefe lo revise." : "")));
        });
    }

    private void editar() {
        Producto p = exigirElegido();
        if (p == null) {
            return;
        }
        if (jefe && p.porAprobar() && !p.activo()) {
            // Desactivarlo fue rechazar la propuesta: para revisarla otra vez, primero se reactiva
            error("«" + p.nombre() + "» está desactivado: reactívalo para revisarlo y aprobarlo.");
            return;
        }
        intentar(() -> {
            // El jefe revisa y aprueba lo que propuso un cajero; si ya no está por aprobar, se edita normal
            var pendiente = jefe && p.porAprobar() ? Contenedor.productos().altaPendiente(p.id()).orElse(null) : null;
            panel.mostrar(new ProductoDialogo(p, Contenedor.categorias().listar(false),
                    Contenedor.productos().proveedores(), Contenedor.productos().unidadFija(p.id()), alcance(),
                    pendiente), editado -> guardado(editado, pendiente != null
                            ? "Se aprobó «" + editado.nombre() + "»: Caja ya lo puede vender."
                            : "Se guardaron los cambios de «" + editado.nombre() + "»."));
        });
    }

    private void guardado(Producto p, String aviso) {
        intentar(this::leerCategorias); // pudo crear la suya
        boolean alDia = recargar();
        seleccionar(p.id());
        confirmar(alDia, aviso);
    }

    private void entrada() {
        Producto p = exigirConExistencia();
        if (p != null) {
            intentar(() -> panel.mostrar(new EntradaDialogo(p, Contenedor.inventario().proveedores(), veCostos()),
                    cambio -> movido("Entrada registrada", p, cambio)));
        }
    }

    private void ajustar() {
        Producto p = exigirConExistencia();
        if (p != null) {
            intentar(() -> panel.mostrar(new AjusteDialogo(p), cambio -> movido("Ajuste guardado", p, cambio)));
        }
    }

    private void movido(String que, Producto p, CambioExistencia cambio) {
        // Con la unidad del movimiento guardado (pudo cambiar mientras el diálogo estaba abierto)
        confirmar(recargar(), que + ": «" + p.nombre() + "» pasó de " + cambio.unidad().formato(cambio.antes())
                + " a " + cambio.unidad().formato(cambio.despues()) + ".");
    }

    private void movimientos() {
        intentar(() -> panel.mostrar(new MovimientosDialogo(elegido(), veCostos()), x -> { }));
    }

    private void cambiarEstado() {
        Producto p = exigirElegido();
        if (p == null) {
            return;
        }
        if (!p.activo()) {
            if (intentar(() -> Contenedor.productos().cambiarActivo(p.id(), true))) {
                confirmar(recargar(), p.porAprobar()
                        ? "Se reactivó «" + p.nombre() + "». Sigue por aprobar: revísalo con «Revisar y aprobar»."
                        : "«" + p.nombre() + "» está activo otra vez y ya se puede vender.");
            }
            return;
        }
        panel.mostrar(new ConfirmacionDialogo("¿Desactivar «" + p.nombre() + "»?",
                "Ya no aparecerá en Caja, ni por código ni en la búsqueda. Su historial se conserva "
                        + "y puedes reactivarlo cuando quieras.", "Desactivar"), ok -> {
            if (intentar(() -> Contenedor.productos().cambiarActivo(p.id(), false))) {
                confirmar(recargar(), "«" + p.nombre() + "» quedó desactivado. Para reactivarlo: «Ver más», Mostrar «"
                        + Mostrar.CON_DESACTIVADOS + "».");
            }
        });
    }

    // ---------- Excel ----------

    private void importar() {
        panel.mostrar(new ImportarDialogo(), r -> {
            long nuevos = r.cuantos(Accion.NUEVO);
            long entradas = r.cuantos(Accion.ENTRADA);
            intentar(this::leerCategorias); // el archivo puede traer las suyas
            confirmar(recargar(), "Importación lista: " + nuevos + (nuevos == 1 ? " producto nuevo" : " productos nuevos")
                    + " y " + entradas + (entradas == 1 ? " entrada." : " entradas."));
        });
    }

    private void exportar() {
        exportar("productos", destino -> Contenedor.excel().exportarProductos(destino),
                n -> n == 1 ? "Se exportó 1 producto." : "Se exportaron " + n + " productos.");
    }

    // ---------- El foco ----------

    @Override
    public Node enfoqueInicial() {
        return buscar;
    }

    /** Tras un diálogo, a la lista si el producto sigue a la vista: Enter lo vuelve a abrir y escanear busca el siguiente. */
    @Override
    public Node enfoqueTrasDialogo() {
        return elegido() != null ? tabla : buscar;
    }
}
