package com.pos.modulos.administrador.secciones;

import com.pos.app.Contenedor;
import com.pos.core.model.Reportes.Periodo;
import com.pos.core.model.Reportes.ProductoVendido;
import com.pos.core.model.Reportes.Reporte;
import com.pos.core.model.Reportes.TotalDia;
import com.pos.core.model.Reportes.TotalMetodo;
import com.pos.core.model.Reportes.TotalTrabajador;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.comun.Tablas;
import java.time.format.DateTimeFormatter;
import java.util.function.ToLongFunction;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * Reportes de ventas por periodo: cifras clave arriba y, en pestañas, por día, por trabajador, por forma
 * de pago y los más vendidos. Las ventas cuentan el día que se cobraron y las devoluciones el día que se
 * hicieron, así el neto es lo que realmente entró.
 */
public class ReportesSeccion extends VistaSeccion {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEE d 'de' MMM uuuu", Fechas.ES_MX);

    private static final String SIN_PRODUCTOS = "No hay productos con movimientos netos en este periodo.";
    private static final String NO_CARGO = "No se pudo cargar el reporte. Vuelve a elegir el periodo para reintentar.";

    private final SelectorPeriodo selector = new SelectorPeriodo(SelectorPeriodo.Rapido.HOY, this::cargar);
    private final Indicador vendido = new Indicador("Vendido");
    private final Indicador tickets = new Indicador("Tickets");
    private final Indicador promedio = new Indicador("Ticket promedio");
    private final Indicador devoluciones = new Indicador("Devoluciones");
    private final Indicador neto = new Indicador("Neto");
    private final Indicador ganancia = new Indicador("Ganancia estimada");
    private final Label notaCosto = new Label();
    private final TableView<TotalDia> porDia = Tablas.nueva("No hay días en este periodo.");
    private final TableView<TotalTrabajador> porTrabajador = Tablas.nueva("Nadie cobró ni devolvió en este periodo.");
    private final TableView<TotalMetodo> porMetodo = Tablas.nueva("Sin pagos en este periodo.");
    private final TableView<ProductoVendido> masVendidos = Tablas.nueva(SIN_PRODUCTOS);
    private final ToggleGroup vistas = new ToggleGroup();
    private final StackPane listas = new StackPane();

    public ReportesSeccion(PanelJefe panel) {
        super(panel, Seccion.REPORTES);
        FlowPane indicadores = new FlowPane(vendido, tickets, promedio, devoluciones, neto, ganancia);
        indicadores.getStyleClass().add("rejilla-indicadores");
        Label explicacion = new Label("Neto = vendido − devoluciones. Ganancia estimada = neto − costo de lo vendido, "
                + "con el costo que tenía cada producto al cobrarse (las ventas de antes de esta versión usan el costo actual).");
        explicacion.setWrapText(true);
        explicacion.setMinHeight(Region.USE_PREF_SIZE);
        explicacion.getStyleClass().add("texto-suave");
        notaCosto.setWrapText(true);
        notaCosto.setMinHeight(Region.USE_PREF_SIZE);
        notaCosto.getStyleClass().add("etiqueta-stock-bajo");
        Controles.mostrarMensaje(notaCosto, null);

        porDia.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Día", (TotalDia d) -> d.dia().format(DIA), false), 10));
        porDia.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Tickets", (TotalDia d) -> Integer.toString(d.tickets()), true), 6));
        porDia.getColumns().add(dinero("Vendido", TotalDia::vendidoCentavos));
        porDia.getColumns().add(dinero("Devoluciones", TotalDia::devueltoCentavos));
        porDia.getColumns().add(dinero("Neto", TotalDia::netoCentavos));

        porTrabajador.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Trabajador", TotalTrabajador::nombre, false), 12));
        porTrabajador.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Tickets", (TotalTrabajador t) -> Integer.toString(t.tickets()), true), 6));
        porTrabajador.getColumns().add(dinero("Vendido", TotalTrabajador::vendidoCentavos));
        porTrabajador.getColumns().add(dinero("Devoluciones", TotalTrabajador::devueltoCentavos));
        porTrabajador.getColumns().add(dinero("Neto", TotalTrabajador::netoCentavos));

        porMetodo.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Forma de pago", TotalMetodo::metodo, false), 14));
        porMetodo.getColumns().add(dinero("Monto", TotalMetodo::montoCentavos));

        masVendidos.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Producto", ProductoVendido::nombre, false), 14));
        masVendidos.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Cantidad",
                (ProductoVendido p) -> p.unidad().formato(p.cantidad()), true), 7));
        masVendidos.getColumns().add(dinero("Importe", ProductoVendido::importeCentavos));
        masVendidos.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Costo", ReportesSeccion::textoCosto, true), 10));
        masVendidos.getColumns().add(dinero("Ganancia", ProductoVendido::gananciaCentavos));

        FlowPane botonesVista = new FlowPane(vista("Por día", porDia), vista("Por trabajador", porTrabajador),
                vista("Por forma de pago", porMetodo), vista("Más vendidos", masVendidos));
        botonesVista.getStyleClass().add("opciones");
        Controles.evitarDeseleccion(vistas);
        vistas.getToggles().get(0).setSelected(true);

        javafx.scene.control.Button excelReporte = new javafx.scene.control.Button("Exportar reporte a Excel");
        excelReporte.setOnAction(e -> {
            Reporte visto = actual; // el que el jefe ve al pulsar (aunque luego cambie de periodo)
            if (visto != null) {
                exportar("reporte", destino -> com.pos.app.Contenedor.excel().exportarReporte(visto, destino),
                        n -> "Se exportó el reporte del periodo que estabas viendo.");
            }
        });
        javafx.scene.control.Button excelVentas = new javafx.scene.control.Button("Exportar tickets a Excel");
        excelVentas.setOnAction(e -> {
            Reporte visto = actual;
            if (visto != null) {
                Periodo periodo = visto.periodo();
                exportar("ventas", destino -> com.pos.app.Contenedor.excel().exportarVentas(periodo, destino),
                        n -> n == 1 ? "Se exportó 1 ticket." : "Se exportaron " + n + " tickets.");
            }
        });
        FlowPane exportaciones = new FlowPane(excelReporte, excelVentas);
        exportaciones.getStyleClass().add("opciones");

        getChildren().addAll(selector, indicadores, explicacion, notaCosto, botonesVista, listas, exportaciones);
    }

    private static <T> TableColumn<T, String> dinero(String titulo, ToLongFunction<T> valor) {
        return Tablas.anchoMinimo(Tablas.columna(titulo, (T t) -> Dinero.formato(valor.applyAsLong(t)), true), 8);
    }

    /** Botón que muestra una de las cuatro listas (solo una a la vista: la tabla usa todo el ancho). */
    private ToggleButton vista(String titulo, TableView<?> tabla) {
        ToggleButton b = new ToggleButton(titulo);
        b.setToggleGroup(vistas);
        tabla.setAccessibleText(titulo);
        listas.getChildren().add(tabla);
        tabla.visibleProperty().bind(b.selectedProperty());
        return b;
    }

    /** "$168.00", "Sin costo" (ninguna venta lo tenía) o "$84.00 (parcial)" (algunas sí y otras no). */
    private static String textoCosto(ProductoVendido p) {
        if (p.sinCosto() && !p.conCosto()) {
            return "Sin costo";
        }
        return Dinero.formato(p.costoCentavos()) + (p.sinCosto() ? " (parcial)" : "");
    }

    @Override
    public void alMostrar() {
        selector.recargar();
    }

    @Override
    public Node enfoqueInicial() {
        return selector.enfoque();
    }

    /** Si falla, no quedan a la vista las cifras del periodo anterior bajo las fechas nuevas. */
    private void cargar(Periodo p) {
        if (intentar(() -> mostrar(Contenedor.reportes().generar(p)))) {
            mensajesDeLista(false);
        } else {
            limpiar();
            mensajesDeLista(true);
        }
    }

    /** Una lista vacía por error no debe decir "no hubo ventas": dice que falló y cómo reintentar. */
    private void mensajesDeLista(boolean fallo) {
        Tablas.mensajeVacio(porDia, fallo ? NO_CARGO : "No hay días en este periodo.");
        Tablas.mensajeVacio(porTrabajador, fallo ? NO_CARGO : "Nadie cobró ni devolvió en este periodo.");
        Tablas.mensajeVacio(porMetodo, fallo ? NO_CARGO : "Sin pagos en este periodo.");
        Tablas.mensajeVacio(masVendidos, fallo ? NO_CARGO : SIN_PRODUCTOS);
    }

    private void limpiar() {
        actual = null;
        for (Indicador i : new Indicador[] {vendido, tickets, promedio, devoluciones, neto, ganancia}) {
            i.poner("—", null);
        }
        Controles.mostrarMensaje(notaCosto, null);
        porDia.getItems().clear();
        porTrabajador.getItems().clear();
        porMetodo.getItems().clear();
        masVendidos.getItems().clear();
    }

    /** El reporte que se está viendo (null si la última carga falló): es el que se exporta. */
    private Reporte actual;

    private void mostrar(Reporte r) {
        actual = r;
        vendido.poner(Dinero.formato(r.vendidoCentavos()), null);
        tickets.poner(Integer.toString(r.tickets()), null);
        promedio.poner(Dinero.formato(r.promedioCentavos()), null);
        devoluciones.poner(Dinero.formato(r.devueltoCentavos()), null);
        neto.poner(Dinero.formato(r.netoCentavos()), null);
        ganancia.poner(Dinero.formato(r.gananciaCentavos()), null);
        Controles.mostrarMensaje(notaCosto, r.productosSinCosto() == 0 ? null
                : "Hay ventas o devoluciones sin costo registrado ("
                + (r.productosSinCosto() == 1 ? "1 producto" : r.productosSinCosto() + " productos")
                + "): la ganancia estimada usa $0.00 de costo en esos movimientos. "
                + "Registrar el costo en Productos lo aplica a los cobros siguientes.");
        porDia.getItems().setAll(r.porDia());
        porTrabajador.getItems().setAll(r.porTrabajador());
        porMetodo.getItems().setAll(r.porMetodo());
        masVendidos.getItems().setAll(r.masVendidos());
    }
}
