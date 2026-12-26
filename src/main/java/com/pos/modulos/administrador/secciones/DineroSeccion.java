package com.pos.modulos.administrador.secciones;

import javafx.scene.control.TableColumn;
import com.pos.modulos.comun.Botones;
import com.pos.app.Contenedor;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.model.Finanzas.ResumenDinero;
import com.pos.core.model.Finanzas.TotalPorNombre;
import com.pos.core.model.Reportes.Periodo;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.comun.Tablas;
import com.pos.modulos.trabajador.dialogos.AutorizacionDialogo;
import com.pos.modulos.trabajador.dialogos.DineroDialogo;
import com.pos.modulos.trabajador.dialogos.MovimientosTurnoDialogo;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Dinero: cuánto ganó la tienda en el periodo, en qué se gastó y cuánto se invirtió en mercancía, con cada entrada y
 * salida. Lo invertido se muestra aparte de la ganancia: se resta cuando la mercancía se vende.
 */
public class DineroSeccion extends VistaSeccion {

    private static final String NO_CARGO = "No se pudo cargar. Vuelve a elegir el periodo para reintentar.";

    private final SelectorPeriodo selector = new SelectorPeriodo(SelectorPeriodo.Rapido.MES, this::cargar);
    private final Indicador ventas = new Indicador("Ventas");
    private final Indicador costo = new Indicador("Costo de lo vendido");
    private final Indicador gastos = new Indicador("Gastos");
    private final Indicador ganancia = new Indicador("Ganancia");
    private final Indicador invertido = new Indicador("Invertido en mercancía");
    private final Indicador porPagar = new Indicador("Se debe a proveedores");
    private final Indicador porCobrar = new Indicador("Te deben tus clientes");
    private final Label notaCosto = new Label();
    private final TableView<MovimientoDinero> movimientos = Tablas.nueva("");
    private final TableView<TotalPorNombre> porProveedor = Tablas.nueva("");
    private final TableView<TotalPorNombre> porGasto = Tablas.nueva("");
    private final ToggleGroup vistas = new ToggleGroup();
    private final StackPane listas = new StackPane();
    private final Button registrar = Botones.conTecla("Registrar entrada o salida  Ctrl+N");
    private final Button anular = new Button("Anular la elegida");
    /** Lo que se está viendo (null si la última carga falló): es lo que se exporta. */
    private ResumenDinero actual;

    public DineroSeccion(PanelJefe panel) {
        super(panel, Seccion.DINERO);
        FlowPane loPrincipal = new FlowPane(ganancia, ventas, porPagar, porCobrar);
        FlowPane comoSalio = new FlowPane(costo, gastos, invertido);
        loPrincipal.getStyleClass().add("rejilla-indicadores");
        comoSalio.getStyleClass().add("rejilla-indicadores");
        Label explicacion = new Label("Ganancia = ventas − costo de lo vendido − gastos + otros ingresos. Lo invertido en "
                + "mercancía no se resta aquí: se descuenta cuando se vende. Los retiros y el cambio tampoco cuentan. "
                + "Lo fiado cuenta como venta el día que se fía; el abono no se suma otra vez.");
        explicacion.setWrapText(true);
        explicacion.setMinHeight(Region.USE_PREF_SIZE);
        explicacion.getStyleClass().add("texto-suave");
        notaCosto.setWrapText(true);
        notaCosto.setMinHeight(Region.USE_PREF_SIZE);
        notaCosto.getStyleClass().add("etiqueta-stock-bajo");
        Controles.mostrarMensaje(notaCosto, null);

        movimientos.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Fecha",
                (MovimientoDinero m) -> ProveedoresSeccion.fecha(m.fecha()) + " " + m.fecha().substring(11, 16), false), 9));
        movimientos.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Motivo",
                (MovimientoDinero m) -> m.concepto().etiqueta() + (m.anulado() ? " (anulado)" : ""), false), 11));
        movimientos.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Detalle", MovimientoDinero::descripcion, false), 13));
        movimientos.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Monto", MovimientosTurnoDialogo::conSigno, true), 8));
        TableColumn<MovimientoDinero, String> deDonde = Tablas.anchoMinimo(Tablas.columna("De dónde",
                (MovimientoDinero m) -> m.deCaja() ? "Caja" : "Otro dinero", false), 7);
        TableColumn<MovimientoDinero, String> quien = Tablas.anchoMinimo(
                Tablas.columna("Quién", MovimientoDinero::usuario, false), 7);
        movimientos.getColumns().add(deDonde);
        movimientos.getColumns().add(quien);
        secundarias(deDonde, quien);
        movimientos.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarAnular());
        totales(porProveedor, "Proveedor", "Días que se compró", "Invertido");
        totales(porGasto, "Gasto", "Veces", "Total");

        FlowPane botonesVista = new FlowPane(vista("Entradas y salidas", movimientos),
                vista("Compras por proveedor", porProveedor), vista("En qué se gastó", porGasto));
        botonesVista.getStyleClass().add("opciones");
        Controles.evitarDeseleccion(vistas);
        vistas.getToggles().get(0).setSelected(true);
        vistas.selectedToggleProperty().addListener((o, a, n) -> actualizarAnular());

        registrar.getStyleClass().add("primario");
        registrar.setOnAction(e -> registrar());
        anular.setOnAction(e -> anular());
        Button excel = new Button("Exportar a Excel");
        excel.setOnAction(e -> {
            ResumenDinero visto = actual;
            if (visto != null) {
                exportar("dinero", destino -> Contenedor.excel().exportarDinero(visto, destino),
                        n -> "Se exportó el periodo que estabas viendo.");
            }
        });
        FlowPane acciones = new FlowPane(registrar, anular, excel);
        acciones.getStyleClass().add("opciones");
        VBox.setVgrow(listas, Priority.ALWAYS);
        getChildren().addAll(selector, loPrincipal, comoSalio, explicacion, notaCosto, acciones, botonesVista, listas);
        secundario(comoSalio, explicacion, excel);
    }

    private static void totales(TableView<TotalPorNombre> tabla, String nombre, String veces, String total) {
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna(nombre, TotalPorNombre::nombre, false), 16));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna(veces, (TotalPorNombre t) -> Integer.toString(t.veces()), true), 9));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna(total, (TotalPorNombre t) -> Dinero.formato(t.totalCentavos()), true), 9));
    }

    private ToggleButton vista(String titulo, TableView<?> tabla) {
        ToggleButton b = new ToggleButton(titulo);
        b.setToggleGroup(vistas);
        tabla.setAccessibleText(titulo);
        listas.getChildren().add(tabla);
        tabla.visibleProperty().bind(b.selectedProperty());
        return b;
    }

    @Override
    public void alMostrar() {
        selector.recargar();
    }

    @Override
    public Node enfoqueInicial() {
        return selector.enfoque();
    }

    @Override
    public boolean atajo(KeyEvent e) {
        if (e.isShortcutDown() && e.getCode() == KeyCode.N) {
            registrar();
            return true;
        }
        return false;
    }

    /** Si falla, no quedan a la vista las cifras del periodo anterior bajo las fechas nuevas. */
    private void cargar(Periodo p) {
        if (!intentar(() -> mostrar(Contenedor.reportes().dinero(p)))) {
            limpiar();
        }
        actualizarAnular();
    }

    private void limpiar() {
        actual = null;
        for (Indicador i : new Indicador[] {ventas, costo, gastos, ganancia, invertido, porPagar, porCobrar}) {
            i.poner("—", null);
        }
        Controles.mostrarMensaje(notaCosto, null);
        for (TableView<?> t : java.util.List.of(movimientos, porProveedor, porGasto)) {
            t.getItems().clear();
            Tablas.mensajeVacio(t, NO_CARGO);
        }
    }

    private void mostrar(ResumenDinero r) {
        actual = r;
        ventas.poner(Dinero.formato(r.ventasNetasCentavos()), null);
        costo.poner(Dinero.formato(r.costoVendidoCentavos()), null);
        gastos.poner(Dinero.formato(r.gastosCentavos()), null);
        ganancia.poner(Dinero.formato(r.gananciaCentavos()), String.join(" · ", java.util.stream.Stream.of(
                r.otrosIngresosCentavos() > 0 ? "Con " + Dinero.formato(r.otrosIngresosCentavos()) + " de otros ingresos" : "",
                r.retirosCentavos() > 0 ? "El jefe retiró " + Dinero.formato(r.retirosCentavos()) : "")
                .filter(t -> !t.isEmpty()).toList()));
        invertido.poner(Dinero.formato(r.invertidoCentavos()), "Hoy hay " + Dinero.formato(r.enMercanciaCentavos())
                + " en la tienda");
        porPagar.poner(Dinero.formato(r.porPagarCentavos()), null);
        porCobrar.poner(Dinero.formato(r.porCobrarCentavos()), null);
        Controles.mostrarMensaje(notaCosto, r.productosSinCosto() == 0 ? null : (r.productosSinCosto() == 1
                ? "1 producto vendido no tiene" : r.productosSinCosto() + " productos vendidos no tienen")
                + " costo: la ganancia sale más alta de lo real.");
        Tablas.mensajeVacio(movimientos, "No entró ni salió dinero en este periodo, aparte de las ventas.");
        Tablas.mensajeVacio(porProveedor, "No hay compras de mercancía en este periodo.");
        Tablas.mensajeVacio(porGasto, "No hay gastos anotados en este periodo.");
        movimientos.getItems().setAll(r.movimientos());
        porProveedor.getItems().setAll(r.porProveedor());
        porGasto.getItems().setAll(r.porGasto());
    }

    private void actualizarAnular() {
        MovimientoDinero m = movimientos.getSelectionModel().getSelectedItem();
        mostrarSi(anular, movimientos.isVisible() && m != null && !m.anulado() && m.turnoAbierto());
    }

    private void registrar() {
        intentar(() -> panel.mostrar(new DineroDialogo(false), hecho -> {
            selector.recargar();
            confirmar(actual != null, hecho);
        }));
    }

    private void anular() {
        MovimientoDinero m = movimientos.getSelectionModel().getSelectedItem();
        if (m == null) {
            return;
        }
        panel.mostrar(new AutorizacionDialogo(Operacion.ANULAR_DINERO, MovimientosTurnoDialogo.queSeAnula(m)), a -> {
            if (intentar(() -> MovimientosTurnoDialogo.anular(m, a))) {
                selector.recargar();
                confirmar(actual != null, "Quedó anulada; ya no cuenta.");
            }
        });
    }
}
