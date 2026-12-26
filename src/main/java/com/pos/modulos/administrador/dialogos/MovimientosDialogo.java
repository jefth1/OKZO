package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.dao.ProductoDAO.TipoMovimiento;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Producto;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Tablas;
import java.util.List;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;

/**
 * Por qué hay lo que hay: ventas, entradas, ajustes y devoluciones de un producto (o de todos), de lo más reciente hacia atrás.
 * Por páginas: «Cargar anteriores» sigue donde terminó la última.
 */
public class MovimientosDialogo extends Dialogo<Void> {

    static final int PAGINA = 200;

    /** null: no había uno elegido, se ven los de todos. */
    private final Producto producto;
    private final CheckBox todos = new CheckBox("Ver los de todos los productos");
    private final TableView<Movimiento> tabla = Tablas.nueva("");
    private final TableColumn<Movimiento, String> suProducto = Tablas.anchoMinimo(
            Tablas.columna("Producto", Movimiento::producto, false), 8.8);
    private final TableColumn<Movimiento, String> suCosto = Tablas.anchoMinimo(Tablas.columna("Costo u.",
            m -> m.costoUnitario() == null ? "—" : Dinero.formato(m.costoUnitario()), true), 5);
    private final Label cuantos = new Label();
    private final Button anteriores = BotonTecla.de("Cargar anteriores  F9");

    /** @param producto el elegido, o null para ver los de todos */
    public MovimientosDialogo(Producto producto, boolean veCostos) {
        super(producto == null ? "Movimientos" : "Movimientos de " + producto.nombre());
        this.producto = producto;
        tarjeta.getStyleClass().add("dialogo-ancho");
        tabla.getStyleClass().add("tabla-movimientos");
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Fecha", m -> Fechas.diaYHora(m.fecha()), false), 7.7));
        tabla.getColumns().add(suProducto);
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Movimiento", m -> tipo(m.tipo()), false), 5.5));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Cantidad",
                m -> (m.cantidad() > 0 ? "+" : "") + m.unidad().formato(m.cantidad()), true), 5.5));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Detalle", Movimiento::referencia, false), 7.5));
        if (veCostos) {
            tabla.getColumns().add(suCosto);
        }
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Quién", Movimiento::usuario, false), 5.5));
        cuantos.getStyleClass().add("texto-suave");
        anteriores.setOnAction(e -> cargar(true));
        anteriores.managedProperty().bind(anteriores.visibleProperty());
        todos.setSelected(producto == null);
        todos.setVisible(producto != null);
        todos.setManaged(producto != null);
        todos.setOnAction(e -> cargar(false));
        cuantos.managedProperty().bind(cuantos.textProperty().isNotEmpty());
        FlowPane pie = new FlowPane(cuantos, anteriores);
        pie.getStyleClass().add("opciones");
        pie.setAlignment(Pos.CENTER_LEFT);
        cuerpo.getChildren().addAll(todos, tabla, pie);
        boton("Cerrar  Esc", false, this::cerrar);
        cargar(false);
    }

    private void cargar(boolean masViejos) {
        List<Movimiento> vistos = tabla.getItems();
        Movimiento ultimo = masViejos && !vistos.isEmpty() ? vistos.get(vistos.size() - 1) : null;
        suProducto.setVisible(todos.isSelected()); // las dos no caben
        suCosto.setVisible(!todos.isSelected());
        if (ultimo == null) {
            vistos.clear();
        }
        try {
            limpiarError();
            Tablas.mensajeVacio(tabla, "Sin movimientos todavía.");
            List<Movimiento> pagina = Contenedor.inventario().historial(todos.isSelected() ? null : producto.id(), PAGINA, ultimo);
            vistos.addAll(pagina);
            boolean hayMas = pagina.size() == PAGINA;
            int n = vistos.size();
            cuantos.setText(n == 0 ? "" : hayMas ? "Los " + n + " más recientes."
                    : n == 1 ? "Es el único movimiento." : "Son todos: " + n + " movimientos.");
            anteriores.setVisible(hayMas);
            if (ultimo != null && !pagina.isEmpty()) {
                tabla.scrollTo(pagina.get(0));
            }
        } catch (RuntimeException e) {
            if (!(e instanceof com.pos.core.service.ValidacionException)) {
                e.printStackTrace(); // detalle técnico a la consola
            }
            anteriores.setVisible(false);
            Tablas.mensajeVacio(tabla, "No se pudieron leer."); // que vacía no parezca «no hay movimientos»
            error("No se pudieron leer los movimientos. Cierra y vuelve a intentarlo.");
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

    @Override
    protected Node enfoqueInicial() {
        return tabla;
    }
}
