package com.pos.modulos.administrador.secciones;

import javafx.scene.control.TableColumn;
import com.pos.modulos.comun.Botones;
import com.pos.app.Contenedor;
import com.pos.core.dao.ProductoDAO.TipoMovimiento;
import com.pos.core.model.Inventario.CambioExistencia;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Producto;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.AjusteDialogo;
import com.pos.modulos.administrador.dialogos.EntradaDialogo;
import com.pos.modulos.comun.Tablas;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Inventario: existencias de los productos activos, entradas de mercancía (Ctrl+E), ajustes por
 * merma o conteo (Ctrl+J) y el historial de movimientos del producto elegido (o de todos), por
 * páginas: "Cargar anteriores" sigue donde terminó la página.
 */
public class InventarioSeccion extends VistaSeccion {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yy HH:mm");
    /** Movimientos por página del historial. */
    static final int PAGINA_HISTORIAL = 200;

    private final TextField buscar = new TextField();
    private final CheckBox soloBajo = new CheckBox("Solo por resurtir");
    private final TableView<Producto> productos = Tablas.nueva("No hay productos activos. Dalos de alta en Productos.");
    private final TableView<Movimiento> historial = Tablas.nueva("Sin movimientos todavía.");
    private final Label tituloHistorial = new Label();
    private final Label alcanceHistorial = new Label();
    private final Button entrada = Botones.conTecla("Registrar entrada  Ctrl+E");
    private final Button ajuste = Botones.conTecla("Ajustar existencia  Ctrl+J");
    private final Button todos = new Button("Ver movimientos de todos");
    private final Button anteriores = new Button("Cargar anteriores");
    /** Mostrar el historial de todos los productos aunque haya uno elegido. */
    private boolean historialGeneral;
    /** Último producto elegido (para distinguir "eligió otro" de "la lista se recargó"). */
    private Long idElegido;
    /** ¿La última página vino llena? (Entonces puede haber movimientos anteriores.) */
    private boolean hayMas;

    public InventarioSeccion(PanelJefe panel) {
        super(panel, Seccion.INVENTARIO);
        buscar.setPromptText("Buscar por nombre o código");
        HBox.setHgrow(buscar, Priority.ALWAYS);
        buscar.textProperty().addListener((o, a, n) -> recargarProductos());
        buscar.setOnAction(e -> irALista());
        buscar.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.DOWN) {
                irALista();
                e.consume();
            }
        });
        soloBajo.setOnAction(e -> recargarProductos());
        entrada.getStyleClass().add("primario");
        entrada.setOnAction(e -> entrada());
        ajuste.setOnAction(e -> ajuste());
        todos.setOnAction(e -> {
            historialGeneral = !historialGeneral;
            recargarHistorial();
        });
        anteriores.setOnAction(e -> cargarAnteriores());

        productos.getColumns().add(Tablas.anchoMinimo(CeldasProducto.nombre(), 16));
        productos.getColumns().add(Tablas.anchoMinimo(CeldasProducto.existencia(), 9.5));
        TableColumn<Producto, String> minimo = Tablas.anchoMinimo(Tablas.columna("Mínimo",
                p -> p.stockMinimo() == 0 ? "—" : p.unidad().formato(p.stockMinimo()), true), 7);
        productos.getColumns().add(minimo);
        secundarias(minimo);
        if (veCostos()) {
            TableColumn<Producto, String> costo = Tablas.anchoMinimo(Tablas.columna("Costo",
                    p -> p.costoCentavos() == 0 ? "—" : Dinero.formato(p.costoCentavos()), true), 6.5);
            productos.getColumns().add(costo);
            secundarias(costo);
        }
        productos.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> {
            // Solo al elegir OTRO producto se vuelve a su historial; una recarga (que vuelve a elegir el
            // mismo) respeta "ver movimientos de todos"
            if (n != null && (idElegido == null || idElegido != n.id())) {
                historialGeneral = false;
                idElegido = n.id();
            }
            actualizarBotones();
            recargarHistorial();
        });

        historial.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Fecha", m -> fecha(m.fecha()), false), 8));
        historial.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Producto", Movimiento::producto, false), 11));
        historial.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Movimiento", m -> tipo(m.tipo()), false), 7));
        historial.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Cantidad",
                m -> (m.cantidad() > 0 ? "+" : "") + m.unidad().formato(m.cantidad()), true), 7));
        historial.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Detalle", Movimiento::referencia, false), 13));
        if (veCostos()) {
            historial.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Costo u.",
                    m -> m.costoUnitario() == null ? "—" : Dinero.formato(m.costoUnitario()), true), 6.5));
        }
        historial.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Quién", Movimiento::usuario, false), 7));

        HBox busqueda = new HBox(buscar, soloBajo);
        busqueda.getStyleClass().add("fila");
        busqueda.setAlignment(Pos.CENTER_LEFT);
        Button excel = new Button("Exportar a Excel");
        excel.setOnAction(e -> exportar("inventario", destino -> com.pos.app.Contenedor.excel().exportarInventario(destino),
                n -> "Se exportó el inventario de " + n + (n == 1 ? " producto." : " productos.")));
        Button importar = new Button("Importar productos…");
        importar.setOnAction(e -> importar());
        javafx.scene.layout.FlowPane acciones = new javafx.scene.layout.FlowPane(entrada, ajuste, importar, excel);
        // Cada quien ve lo que puede hacer: entradas y ajustes según sus permisos; importar y exportar, el jefe
        mostrarSi(entrada, puede(com.pos.core.model.Permiso.REGISTRAR_ENTRADAS));
        mostrarSi(ajuste, puede(com.pos.core.model.Permiso.AJUSTAR_EXISTENCIAS));
        mostrarSi(importar, jefe);
        mostrarSi(excel, jefe);
        mostrarSi(acciones, entrada.isManaged() || ajuste.isManaged() || jefe);
        acciones.getStyleClass().add("opciones");
        tituloHistorial.getStyleClass().add("subtitulo");
        alcanceHistorial.getStyleClass().add("texto-suave");
        HBox cabeceraHistorial = new HBox(tituloHistorial, todos);
        cabeceraHistorial.getStyleClass().add("fila");
        cabeceraHistorial.setAlignment(Pos.CENTER_LEFT);
        HBox pieHistorial = new HBox(alcanceHistorial, anteriores);
        pieHistorial.getStyleClass().add("fila");
        pieHistorial.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(productos, Priority.ALWAYS);
        VBox.setVgrow(historial, Priority.ALWAYS);
        VBox movimientos = new VBox(cabeceraHistorial, historial, pieHistorial);
        movimientos.getStyleClass().add("grupo");
        VBox.setVgrow(movimientos, Priority.ALWAYS);
        getChildren().addAll(busqueda, productos, acciones, movimientos);
        secundario(importar, excel, movimientos);
        actualizarBotones();
    }

    @Override
    public void alMostrar() {
        recargarProductos();
    }

    @Override
    public Node enfoqueInicial() {
        return buscar;
    }

    /** Tras un diálogo, a la lista si el producto sigue elegido (para seguir con el teclado). */
    @Override
    public Node enfoqueTrasDialogo() {
        return seleccionado() != null ? productos : buscar;
    }

    private void importar() {
        panel.mostrar(new com.pos.modulos.administrador.dialogos.ImportarDialogo(), r -> {
            long nuevos = r.cuantos(com.pos.core.service.ImportacionService.Accion.NUEVO);
            long entradas = r.cuantos(com.pos.core.service.ImportacionService.Accion.ENTRADA);
            confirmar(recargarProductos(), "Importación lista: " + nuevos + (nuevos == 1 ? " producto nuevo" : " productos nuevos")
                    + " y " + entradas + (entradas == 1 ? " entrada." : " entradas."));
        });
    }

    @Override
    public boolean atajo(KeyEvent e) {
        if (e.isShortcutDown() && e.getCode() == KeyCode.E && entrada.isManaged()) {
            entrada();
            return true;
        }
        if (e.isShortcutDown() && e.getCode() == KeyCode.J && ajuste.isManaged()) {
            ajuste();
            return true;
        }
        return false;
    }

    /** @return true si la lista y el historial quedaron al día */
    private boolean recargarProductos() {
        Producto elegido = seleccionado();
        boolean bien = intentar(() -> {
            productos.getItems().setAll(Contenedor.productos().listar(
                    new FiltroProductos(buscar.getText(), null, false, soloBajo.isSelected())));
            boolean filtrando = !buscar.getText().isBlank() || soloBajo.isSelected();
            Tablas.mensajeVacio(productos, filtrando
                    ? (soloBajo.isSelected() && buscar.getText().isBlank()
                            ? "Ningún producto está agotado, en su mínimo ni en negativo. Todo en orden."
                            : "Ningún producto coincide. Prueba con otra búsqueda.")
                    : jefe ? "Aún no hay productos. Dalos de alta en Productos o tráelos de otro programa: «Ver más» › "
                            + "«Importar productos…»." : "No hay productos activos.");
            if (elegido != null) {
                // Se vuelve a elegir y se lleva a la vista: el jefe sigue viendo el producto que movió
                productos.getItems().stream().filter(p -> p.id() == elegido.id()).findFirst().ifPresent(p -> {
                    productos.getSelectionModel().select(p);
                    javafx.application.Platform.runLater(() -> Tablas.desplazarA(productos, p));
                });
            }
        });
        actualizarBotones();
        return recargarHistorial() && bien;
    }

    /** @return true si se cargó; si no, queda vacío (nunca los movimientos de otra consulta) */
    private boolean recargarHistorial() {
        Producto p = historialGeneral ? null : seleccionado();
        tituloHistorial.setText(p == null ? "Últimos movimientos de todos los productos"
                : "Movimientos de «" + p.nombre() + "»");
        todos.setText(p == null && seleccionado() != null ? "Ver solo el elegido" : "Ver movimientos de todos");
        todos.setDisable(seleccionado() == null);
        historial.getItems().clear();
        hayMas = false;
        Tablas.mensajeVacio(historial, "Sin movimientos todavía.");
        boolean bien = intentar(() -> {
            List<Movimiento> pagina = Contenedor.inventario().historial(p == null ? null : p.id(), PAGINA_HISTORIAL, null);
            historial.getItems().setAll(pagina);
            hayMas = pagina.size() == PAGINA_HISTORIAL;
        });
        if (!bien) {
            // Que la tabla vacía no parezca "no hay movimientos"
            Tablas.mensajeVacio(historial, "No se pudo cargar el historial. Vuelve a abrir Inventario para reintentar.");
        }
        actualizarAlcance();
        return bien;
    }

    private void cargarAnteriores() {
        if (historial.getItems().isEmpty()) {
            return;
        }
        Producto p = historialGeneral ? null : seleccionado();
        Movimiento ultimo = historial.getItems().get(historial.getItems().size() - 1);
        intentar(() -> {
            List<Movimiento> pagina = Contenedor.inventario().historial(p == null ? null : p.id(), PAGINA_HISTORIAL, ultimo);
            historial.getItems().addAll(pagina);
            hayMas = pagina.size() == PAGINA_HISTORIAL;
            if (!pagina.isEmpty()) {
                historial.scrollTo(pagina.get(0));
            }
        });
        actualizarAlcance();
    }

    private void actualizarAlcance() {
        int n = historial.getItems().size();
        alcanceHistorial.setText(n == 0 ? "" : hayMas
                ? "Mostrando los " + n + " más recientes."
                : (n == 1 ? "Es el único movimiento." : "Son todos: " + n + " movimientos."));
        anteriores.setVisible(hayMas);
        anteriores.setManaged(hayMas);
    }

    private Producto seleccionado() {
        return productos.getSelectionModel().getSelectedItem();
    }

    private void irALista() {
        if (!productos.getItems().isEmpty()) {
            if (seleccionado() == null) {
                productos.getSelectionModel().select(0);
            }
            productos.requestFocus();
        }
    }

    private void actualizarBotones() {
        // Uno por aprobar no recibe entradas ni ajustes: lo que llegó entra cuando el jefe lo aprueba (G3c)
        boolean sinMovimientos = seleccionado() == null || seleccionado().porAprobar();
        entrada.setDisable(sinMovimientos);
        ajuste.setDisable(sinMovimientos);
    }

    /** @return true (y lo explica) si el producto está por aprobar: el atajo no abre nada */
    private boolean porAprobar(Producto p) {
        if (p.porAprobar()) {
            error("«" + p.nombre() + "» está por aprobar: su mercancía entra al inventario cuando el jefe lo aprueba "
                    + "en Productos.");
        }
        return p.porAprobar();
    }

    private void entrada() {
        Producto p = seleccionado();
        if (p == null) {
            error("Elige en la lista el producto que llegó.");
            return;
        }
        if (porAprobar(p)) {
            return;
        }
        intentar(() -> panel.mostrar(new EntradaDialogo(p, Contenedor.inventario().proveedores(), veCostos()),
                cambio -> terminar("Entrada registrada", p, cambio)));
    }

    private void ajuste() {
        Producto p = seleccionado();
        if (p == null) {
            error("Elige en la lista el producto que vas a ajustar.");
            return;
        }
        if (porAprobar(p)) {
            return;
        }
        intentar(() -> panel.mostrar(new AjusteDialogo(p), cambio -> terminar("Ajuste guardado", p, cambio)));
    }

    private void terminar(String que, Producto p, CambioExistencia cambio) {
        // Con la unidad del movimiento guardado (pudo cambiar mientras el diálogo estaba abierto)
        confirmar(recargarProductos(), que + ": «" + p.nombre() + "» pasó de " + cambio.unidad().formato(cambio.antes())
                + " a " + cambio.unidad().formato(cambio.despues()) + ".");
    }

    private static String fecha(String marca) {
        try {
            return LocalDateTime.parse(marca.replace(' ', 'T')).format(FECHA);
        } catch (RuntimeException e) {
            return marca;
        }
    }

    private static String tipo(TipoMovimiento tipo) {
        return switch (tipo) {
            case VENTA -> "Venta";
            case DEVOLUCION -> "Devolución";
            case ENTRADA -> "Entrada";
            case AJUSTE -> "Ajuste";
        };
    }
}
