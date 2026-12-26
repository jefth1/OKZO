package com.pos.modulos.administrador.secciones;

import javafx.scene.control.TableColumn;
import com.pos.modulos.comun.Botones;
import com.pos.app.Contenedor;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.MayoreoDialogo;
import com.pos.modulos.administrador.dialogos.PaquetesDialogo;
import com.pos.modulos.administrador.dialogos.ProductoDialogo;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Elegible;
import com.pos.modulos.comun.Tablas;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Productos: buscar, filtrar, dar de alta (Ctrl+N), editar (Enter o doble clic) y desactivar o
 * reactivar. La existencia se ve aquí pero se cambia desde Inventario.
 *
 * <p>Un cajero da de alta y edita según sus permisos (G3c); sus altas quedan por aprobar y el jefe las revisa aquí
 * («Revisar y aprobar»). Desactivar y exportar siguen siendo del jefe.
 */
public class ProductosSeccion extends VistaSeccion {

    private final TextField buscar = new TextField();
    private final ComboBox<Elegible> categoria = new ComboBox<>();
    /** Qué productos mostrar. Un solo selector: con letra grande en pantalla chica, la tabla conserva su alto. */
    private enum Mostrar {
        ACTIVOS("Activos"), POR_RESURTIR("Por resurtir"), POR_APROBAR("Por aprobar"),
        CON_DESACTIVADOS("Activos y desactivados");

        private final String texto;

        Mostrar(String texto) {
            this.texto = texto;
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    private final ComboBox<Mostrar> mostrar = new ComboBox<>(javafx.collections.FXCollections.observableArrayList(
            Mostrar.values()));
    /** Puede dar de alta (el jefe, o un cajero con «Alta y edición de productos»). */
    private final boolean puedeDarDeAlta = puede(Permiso.ALTA_PRODUCTOS);
    /** Puede abrir un producto para cambiarlo: sus datos o su precio. */
    private final boolean puedeEditar = puede(Permiso.ALTA_PRODUCTOS) || puede(Permiso.PRECIOS_Y_COSTOS);
    private final TableView<Producto> tabla = Tablas.nueva("Aún no hay productos. Da de alta el primero con «Nuevo producto».");
    private final Button editar = Botones.conTecla("Editar  Enter");
    private final Button estado = new Button("Desactivar");
    /** El six, la caja, la cajetilla: otra forma de vender el mismo producto. */
    private final Button paquetes = new Button("Paquetes (six, caja…)");
    private final Button mayoreo = new Button("Mayoreo");
    private final FlowPane acciones = new FlowPane();
    private final FlowPane filtros = new FlowPane();
    private final Map<Long, String> nombresCategoria = new HashMap<>();
    /** Mientras se llena el filtro de categorías no se recarga la tabla en cada cambio. */
    private boolean llenando;

    public ProductosSeccion(PanelJefe panel) {
        super(panel, Seccion.PRODUCTOS);
        buscar.setPromptText("Buscar por nombre o código");
        HBox.setHgrow(buscar, Priority.ALWAYS);
        buscar.textProperty().addListener((o, a, n) -> {
            if (!llenando) {
                recargar();
            }
        });
        // Desde la búsqueda: Enter o flecha abajo pasan a la lista para elegir con el teclado
        buscar.setOnAction(e -> irALista());
        buscar.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.DOWN) {
                irALista();
                e.consume();
            }
        });
        categoria.setOnAction(e -> {
            if (!llenando) {
                recargar();
            }
        });
        mostrar.getSelectionModel().select(Mostrar.ACTIVOS);
        mostrar.setAccessibleText("Mostrar");
        mostrar.setOnAction(e -> {
            if (!llenando) {
                recargar();
            }
        });

        Button nuevo = Botones.conTecla("Nuevo producto  Ctrl+N");
        nuevo.getStyleClass().add("primario");
        nuevo.setOnAction(e -> nuevo());
        editar.setOnAction(e -> editar());
        estado.setOnAction(e -> cambiarEstado());
        paquetes.setOnAction(e -> paquetes());
        mayoreo.setOnAction(e -> mayoreo());

        HBox busqueda = new HBox(buscar, nuevo);
        busqueda.getStyleClass().add("fila");
        busqueda.setAlignment(Pos.CENTER_LEFT);
        Label etiquetaMostrar = new Label("Mostrar");
        etiquetaMostrar.setLabelFor(mostrar);
        HBox conEtiqueta = new HBox(etiquetaMostrar, mostrar);
        conEtiqueta.getStyleClass().add("fila");
        conEtiqueta.setAlignment(Pos.CENTER_LEFT);
        filtros.getChildren().addAll(categoria, conEtiqueta);
        filtros.getStyleClass().add("opciones");
        filtros.setAlignment(Pos.CENTER_LEFT);

        // Anchos mínimos en em: con letra grande en un monitor chico la tabla se desplaza, no corta cifras
        TableColumn<Producto, String> codigo = Tablas.anchoMinimo(
                Tablas.columna("Código", p -> p.codigoBarras() == null ? "—" : p.codigoBarras(), false), 9);
        TableColumn<Producto, String> suCategoria = Tablas.anchoMinimo(Tablas.columna("Categoría",
                p -> p.categoriaId() == null ? "—" : nombresCategoria.getOrDefault(p.categoriaId(), "—"), false), 8);
        tabla.getColumns().add(codigo);
        tabla.getColumns().add(Tablas.anchoMinimo(CeldasProducto.nombre(), 15));
        tabla.getColumns().add(suCategoria);
        secundarias(codigo, suCategoria);
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Precio",
                p -> Dinero.formato(p.precioCentavos()) + (p.esGranel() ? " / kg" : ""), true), 8.5));
        if (veCostos()) { // un cajero sin «Cambiar precios y costos» no ve costos (el servicio tampoco se los da)
            TableColumn<Producto, String> costo = Tablas.anchoMinimo(Tablas.columna("Costo",
                    p -> p.costoCentavos() == 0 ? "—" : Dinero.formato(p.costoCentavos()), true), 6.5);
            tabla.getColumns().add(costo);
            secundarias(costo);
        }
        tabla.getColumns().add(Tablas.anchoMinimo(CeldasProducto.existencia(), 9));
        TableColumn<Producto, String> minimo = Tablas.anchoMinimo(Tablas.columna("Mínimo",
                p -> p.stockMinimo() == 0 ? "—" : p.unidad().formato(p.stockMinimo()), true), 7);
        tabla.getColumns().add(minimo);
        secundarias(minimo);
        VBox.setVgrow(tabla, Priority.ALWAYS);
        if (puedeEditar) { // desactivar y exportar siguen siendo del jefe
            tabla.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER) {
                    editar();
                    e.consume();
                }
            });
            tabla.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && seleccionado() != null) {
                    editar();
                }
            });
        }
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarBotones());

        Button excel = new Button("Exportar a Excel");
        excel.setOnAction(e -> exportar("productos", destino -> com.pos.app.Contenedor.excel().exportarProductos(destino),
                n -> n == 1 ? "Se exportó 1 producto." : "Se exportaron " + n + " productos."));
        acciones.getChildren().addAll(editar, paquetes, mayoreo, estado, excel);
        acciones.getStyleClass().add("opciones");
        mostrarSi(paquetes, puede(Permiso.PRECIOS_Y_COSTOS));
        mostrarSi(mayoreo, puede(Permiso.PRECIOS_Y_COSTOS));
        mostrarSi(nuevo, puedeDarDeAlta);
        mostrarSi(editar, puedeEditar);
        mostrarSi(estado, jefe);
        mostrarSi(excel, jefe);
        mostrarSi(acciones, puedeEditar || jefe);
        if (!jefe) {
            Tablas.mensajeVacio(tabla, "Aún no hay productos.");
        }
        getChildren().addAll(busqueda, filtros, tabla, acciones);
        secundario(paquetes, mayoreo, estado, excel);
        verMas.alCambiar(ver -> {
            mostrarFiltros();
            actualizarBotones();
        });
    }

    @Override
    public void alMostrar() {
        intentar(() -> {
            List<Categoria> categorias = Contenedor.categorias().listar(true);
            nombresCategoria.clear();
            categorias.forEach(c -> nombresCategoria.put(c.id(), c.nombre()));
            Long elegida = categoria.getValue() == null ? null : categoria.getValue().id();
            llenando = true;
            try {
                categoria.getItems().setAll(new Elegible(null, "Todas las categorías"));
                categorias.forEach(c -> categoria.getItems().add(
                        new Elegible(c.id(), c.nombre() + (c.activa() ? "" : " (desactivada)"))));
                categoria.getSelectionModel().select(categoria.getItems().stream()
                        .filter(e -> elegida != null && elegida.equals(e.id())).findFirst().orElse(categoria.getItems().get(0)));
            } finally {
                llenando = false;
            }
        });
        recargar();
    }

    @Override
    public Node enfoqueInicial() {
        return buscar;
    }

    /** Tras un diálogo, a la lista si el producto sigue a la vista (para editar varios seguidos). */
    @Override
    public Node enfoqueTrasDialogo() {
        return seleccionado() != null ? tabla : buscar;
    }

    @Override
    public boolean atajo(KeyEvent e) {
        if (puedeDarDeAlta && e.isShortcutDown() && e.getCode() == KeyCode.N) {
            nuevo();
            return true;
        }
        return false;
    }

    /** @return true si la lista quedó al día */
    private boolean recargar() {
        Long elegido = seleccionado() == null ? null : seleccionado().id();
        boolean bien = intentar(() -> {
            FiltroProductos filtro = new FiltroProductos(buscar.getText(),
                    categoria.getValue() == null ? null : categoria.getValue().id(),
                    mostrar.getValue() == Mostrar.CON_DESACTIVADOS, mostrar.getValue() == Mostrar.POR_RESURTIR);
            List<Producto> lista = Contenedor.productos().listar(filtro);
            boolean soloPorAprobar = mostrar.getValue() == Mostrar.POR_APROBAR;
            tabla.getItems().setAll(soloPorAprobar
                    ? lista.stream().filter(Producto::porAprobar).toList() : lista);
            boolean filtrando = !buscar.getText().isBlank() || filtro.categoriaId() != null || filtro.soloStockBajo();
            if (soloPorAprobar && !filtrando) {
                Tablas.mensajeVacio(tabla, "No hay productos por aprobar.");
                seleccionar(elegido);
                return;
            }
            Tablas.mensajeVacio(tabla, filtrando
                    ? "Ningún producto coincide. Prueba con otra búsqueda, otra categoría o «Mostrar: Activos»."
                    : !jefe && puedeDarDeAlta
                            ? "Aún no hay productos. Da de alta uno con «Nuevo producto»: el jefe lo aprueba."
                    : !jefe
                            ? (mostrar.getValue() == Mostrar.CON_DESACTIVADOS ? "Aún no hay productos."
                                    : "No hay productos activos.")
                            : mostrar.getValue() == Mostrar.CON_DESACTIVADOS
                                    ? "Aún no hay productos. Da de alta el primero con «Nuevo producto»."
                                    : "No hay productos activos. Da de alta uno con «Nuevo producto» o muestra «Activos y desactivados».");
            seleccionar(elegido);
        });
        mostrarFiltros();
        actualizarBotones();
        return bien;
    }

    private void seleccionar(Long id) {
        if (id == null) {
            return;
        }
        tabla.getItems().stream().filter(p -> p.id() == id).findFirst().ifPresent(p -> {
            tabla.getSelectionModel().select(p);
            javafx.application.Platform.runLater(() -> Tablas.desplazarA(tabla, p));
        });
    }

    private Producto seleccionado() {
        return tabla.getSelectionModel().getSelectedItem();
    }

    private void irALista() {
        if (!tabla.getItems().isEmpty()) {
            if (seleccionado() == null) {
                tabla.getSelectionModel().select(0);
            }
            tabla.requestFocus();
        }
    }

    /** Desde el aviso de Inicio: solo lo que espera la aprobación del jefe. */
    public void mostrarPorAprobar() {
        // Sin recargar aquí: alMostrar() lee la lista una sola vez, ya con el filtro
        llenando = true;
        try {
            buscar.clear();
            mostrar.getSelectionModel().select(Mostrar.POR_APROBAR);
            // Inicio cuenta los de todas las categorías: la lista también
            if (!categoria.getItems().isEmpty()) {
                categoria.getSelectionModel().select(0);
            }
        } finally {
            llenando = false;
        }
    }

    /** Qué puede cambiar quien tiene la sesión en el formulario del producto. */
    private ProductoDialogo.Alcance alcance() {
        return jefe ? ProductoDialogo.Alcance.JEFE : new ProductoDialogo.Alcance(false, puede(Permiso.ALTA_PRODUCTOS),
                puede(Permiso.PRECIOS_Y_COSTOS), veCostos(), puede(Permiso.REGISTRAR_ENTRADAS));
    }

    /** Recogido no se ven, salvo que uno esté puesto: nunca falta un producto en la lista sin saber por qué. */
    private void mostrarFiltros() {
        mostrarSi(filtros, verMas.estaAbierto() || mostrar.getValue() != Mostrar.ACTIVOS
                || categoria.getValue() != null && categoria.getValue().id() != null);
    }

    private void actualizarBotones() {
        Producto p = seleccionado();
        acciones.setVisible(p != null || verMas.estaAbierto()); // conserva su lugar: la lista no brinca al elegir
        editar.setText(jefe && p != null && p.porAprobar() && p.activo() ? "Revisar y aprobar  Enter" : "Editar  Enter");
        editar.setDisable(p == null);
        estado.setDisable(p == null);
        mayoreo.setDisable(p == null);
        paquetes.setDisable(p == null || p.esGranel()); // lo que va por kilo no lleva paquetes
        estado.setText(p != null && !p.activo() ? "Reactivar" : "Desactivar");
    }

    private void nuevo() {
        intentar(() -> panel.mostrar(new ProductoDialogo(null, Contenedor.categorias().listar(false),
                Contenedor.productos().proveedores(), false, alcance(), null), p -> {
            boolean alDia = recargar();
            seleccionar(p.id());
            confirmar(alDia, p.porAprobar()
                    ? "Se dio de alta «" + p.nombre() + "». Queda por aprobar: Caja lo venderá cuando el jefe lo revise."
                    : "Se dio de alta «" + p.nombre() + "».");
        }));
    }

    private void editar() {
        Producto p = seleccionado();
        if (p == null) {
            error("Elige un producto de la lista.");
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
                    pendiente), editado -> {
                boolean alDia = recargar();
                seleccionar(editado.id());
                confirmar(alDia, pendiente != null
                        ? "Se aprobó «" + editado.nombre() + "»: Caja ya lo puede vender."
                        : "Se guardaron los cambios de «" + editado.nombre() + "».");
            });
        });
    }

    private void paquetes() {
        Producto p = seleccionado();
        if (p != null) {
            intentar(() -> panel.mostrar(new PaquetesDialogo(p, veCostos()), nada -> { }));
        }
    }

    private void mayoreo() {
        Producto p = seleccionado();
        if (p != null) {
            intentar(() -> panel.mostrar(new MayoreoDialogo(p), aviso -> confirmar(true, aviso)));
        }
    }

    private void cambiarEstado() {
        Producto p = seleccionado();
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
                confirmar(recargar(), "«" + p.nombre() + "» quedó desactivado.");
            }
        });
    }
}
