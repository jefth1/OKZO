package com.pos.modulos.administrador.secciones;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.DetalleCorte;
import com.pos.core.model.Caja.ResumenCorte;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Reportes.CorteHistorial;
import com.pos.core.model.Reportes.Periodo;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.comun.Tablas;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Historial de cortes de caja: cada turno con quién lo abrió y cerró, lo vendido y la diferencia entre lo
 * esperado y lo contado (en palabras, no solo en color). Abajo, cómo se llegó al esperado del corte elegido.
 */
public class CortesSeccion extends VistaSeccion {

    // Un turno cuenta el día que se ABRIÓ (uno nocturno, del día en que empezó): la descripción lo dice
    private static final String SIN_TURNOS = "No se abrió ningún turno de caja en estas fechas.";

    private final SelectorPeriodo selector = new SelectorPeriodo(SelectorPeriodo.Rapido.MES, "turnos abiertos", this::cargar);
    private final Label resumen = new Label();
    private final TableView<CorteHistorial> tabla = Tablas.nueva(SIN_TURNOS);
    private final Label tituloDetalle = new Label("Elige un corte para ver cómo se llegó al esperado.");
    private final GridPane cifras = new GridPane();
    private final VBox detalle;

    public CortesSeccion(PanelJefe panel) {
        super(panel, Seccion.CORTES);
        resumen.setWrapText(true);
        resumen.setMinHeight(Region.USE_PREF_SIZE);

        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Turno", (CorteHistorial c) -> horario(c.turno()), false), 13));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Cajero", CortesSeccion::cajeros, false), 9));
        TableColumn<CorteHistorial, String> ventas = Tablas.anchoMinimo(
                Tablas.columna("Ventas", (CorteHistorial c) -> Integer.toString(c.ventas()), true), 5);
        tabla.getColumns().add(ventas);
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Vendido", (CorteHistorial c) -> Dinero.formato(c.vendidoCentavos()), true), 8));
        TableColumn<CorteHistorial, String> esperado = Tablas.anchoMinimo(Tablas.columna("Esperado",
                (CorteHistorial c) -> c.turno().esperadoCentavos() == null ? "—" : Dinero.formato(c.turno().esperadoCentavos()), true), 8);
        TableColumn<CorteHistorial, String> contado = Tablas.anchoMinimo(Tablas.columna("Contado",
                (CorteHistorial c) -> c.turno().contadoCentavos() == null ? "—" : Dinero.formato(c.turno().contadoCentavos()), true), 8);
        tabla.getColumns().add(esperado);
        tabla.getColumns().add(contado);
        secundarias(ventas, esperado, contado);
        tabla.getColumns().add(Tablas.anchoMinimo(diferencia(), 11));
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> mostrarDetalle(n));

        tituloDetalle.getStyleClass().add("subtitulo");
        tituloDetalle.setWrapText(true);
        tituloDetalle.setMinHeight(Region.USE_PREF_SIZE);
        cifras.getStyleClass().add("rejilla-formulario");
        // Importes alineados a la derecha (los centavos uno bajo otro), como en el historial
        javafx.scene.layout.ColumnConstraints concepto = new javafx.scene.layout.ColumnConstraints();
        javafx.scene.layout.ColumnConstraints importe = new javafx.scene.layout.ColumnConstraints();
        importe.setHalignment(javafx.geometry.HPos.RIGHT);
        cifras.getColumnConstraints().addAll(concepto, importe);
        detalle = new VBox(tituloDetalle, cifras);
        detalle.getStyleClass().addAll("tarjeta", "detalle-corte");

        javafx.scene.control.Button excel = new javafx.scene.control.Button("Exportar a Excel");
        excel.setOnAction(e -> {
            Periodo visto = selector.actualParaRecargar(); // el que se ve al pulsar
            if (visto != null) {
                exportar("cortes", destino -> Contenedor.excel().exportarCortes(visto, destino),
                        n -> n == 1 ? "Se exportó 1 turno." : "Se exportaron " + n + " turnos.");
            }
        });
        // El desglose va en su propia caja: la tarjeta también se oculta sola cuando no hay turnos
        VBox desglosado = new VBox(detalle, excel);
        desglosado.getStyleClass().add("grupo");
        getChildren().addAll(selector, resumen, tabla, desglosado);
        VBox.setVgrow(tabla, javafx.scene.layout.Priority.ALWAYS);
        secundario(desglosado);
    }

    /** "Faltante $5.00", "Sobrante $2.00", "Exacto" o "—" si sigue abierto; el faltante va en rojo y en negritas. */
    private static TableColumn<CorteHistorial, String> diferencia() {
        TableColumn<CorteHistorial, String> col = Tablas.columna("Diferencia", (CorteHistorial c) -> textoDiferencia(c.turno()), true);
        col.setCellFactory(x -> new TableCell<>() {
            @Override
            protected void updateItem(String texto, boolean vacio) {
                super.updateItem(texto, vacio);
                getStyleClass().removeAll("diferencia-faltante", "diferencia-sobrante");
                setText(vacio ? null : texto);
                CorteHistorial c = vacio || getTableRow() == null ? null : getTableRow().getItem();
                if (c != null && c.turno().diferenciaCentavos() != null && c.turno().diferenciaCentavos() != 0) {
                    getStyleClass().add(c.turno().diferenciaCentavos() < 0 ? "diferencia-faltante" : "diferencia-sobrante");
                }
            }
        });
        return col;
    }

    static String textoDiferencia(Turno t) {
        Long d = t.diferenciaCentavos();
        if (d == null) {
            return "—";
        }
        if (d == 0) {
            return "Exacto";
        }
        return (d < 0 ? "Faltante " : "Sobrante ") + Dinero.formato(Math.abs(d));
    }

    /** "01/12/2026 08:00 a 15:30", "01/12/2026 22:00 a 02/12/2026 06:00" o "01/12/2026 08:00 · abierto". */
    static String horario(Turno t) {
        String inicio = momento(t.abiertoEn());
        if (t.abierto()) {
            return inicio + " · abierto";
        }
        boolean mismoDia = t.abiertoEn().substring(0, 10).equals(t.cerradoEn().substring(0, 10));
        return inicio + " a " + (mismoDia ? t.cerradoEn().substring(11, 16) : momento(t.cerradoEn()));
    }

    /** Quién abrió y, si fue otra persona, quién cerró ("Ana López → Pedro Sánchez"). */
    private static String cajeros(CorteHistorial c) {
        return c.cerro() == null || c.cerro().equals(c.abrio()) ? c.abrio() : c.abrio() + " → " + c.cerro();
    }

    /** "2026-12-01 18:30:05" → "01/12/2026 18:30". */
    private static String momento(String marca) {
        return marca.substring(8, 10) + "/" + marca.substring(5, 7) + "/" + marca.substring(0, 4) + " " + marca.substring(11, 16);
    }

    @Override
    public void alMostrar() {
        selector.recargar();
    }

    @Override
    public Node enfoqueInicial() {
        return selector.enfoque();
    }

    private void cargar(Periodo p) {
        cargar(p, -1);
    }

    /** @param elegir id del turno que debe quedar elegido (-1: el más reciente) */
    private void cargar(Periodo p, long elegir) {
        boolean bien = intentar(() -> {
            List<CorteHistorial> cortes = Contenedor.reportes().cortes(p);
            tabla.getItems().setAll(cortes);
            long faltantes = 0;
            long sobrantes = 0;
            int conFaltante = 0;
            int conSobrante = 0;
            int cerrados = 0;
            for (CorteHistorial c : cortes) {
                Long d = c.turno().diferenciaCentavos();
                if (d == null) {
                    continue;
                }
                cerrados++;
                if (d < 0) {
                    faltantes -= d;
                    conFaltante++;
                } else if (d > 0) {
                    sobrantes += d;
                    conSobrante++;
                }
            }
            resumen.setText(cortes.isEmpty() ? "" : cerrados + (cerrados == 1 ? " corte cerrado" : " cortes cerrados")
                    + (conFaltante == 0 ? "" : " · Faltantes: " + Dinero.formato(faltantes) + " (" + conFaltante + ")")
                    + (conSobrante == 0 ? "" : " · Sobrantes: " + Dinero.formato(sobrantes) + " (" + conSobrante + ")"));
            // Sin turnos no hay nada que elegir: el detalle se oculta en vez de pedir "elige un corte"
            detalle.setVisible(!cortes.isEmpty());
            detalle.setManaged(!cortes.isEmpty());
            if (!cortes.isEmpty()) {
                CorteHistorial elegido = cortes.stream().filter(c -> c.turno().id() == elegir).findFirst()
                        .orElse(cortes.get(0));
                CorteHistorial antes = tabla.getSelectionModel().getSelectedItem();
                tabla.getSelectionModel().select(elegido);
                if (antes == tabla.getSelectionModel().getSelectedItem()) {
                    mostrarDetalle(elegido); // la selección no cambió: el detalle se carga igual
                }
            }
        });
        Tablas.mensajeVacio(tabla, bien ? SIN_TURNOS
                : "No se pudieron cargar los cortes. Vuelve a elegir el periodo para reintentar.");
        if (!bien) {
            // No quedan a la vista los cortes del periodo anterior bajo las fechas nuevas
            tabla.getItems().clear();
            resumen.setText("");
            detalle.setVisible(false);
            detalle.setManaged(false);
        }
    }

    private void mostrarDetalle(CorteHistorial c) {
        cifras.getChildren().clear();
        if (c == null) {
            tituloDetalle.setText("Elige un corte para ver cómo se llegó al esperado.");
            return;
        }
        // El título cambia al elegir la fila (no se queda el del corte anterior mientras se lee)
        tituloDetalle.setText("Turno del " + horario(c.turno()).replace(" · abierto", " (sigue abierto: cifras hasta ahora)")
                + " · " + cajeros(c));
        try {
            DetalleCorte d = Contenedor.turnos().detalle(c.turno().id());
            ResumenCorte r = d.resumen();
            if (!d.turno().equals(c.turno()) || r.numeroVentas() != c.ventas() || r.totalVendidoCentavos() != c.vendidoCentavos()) {
                // Caja cerró el turno o vendió algo desde que se cargó la lista: se recarga para que fila y detalle cuadren
                javafx.application.Platform.runLater(() -> cargar(selector.actualParaRecargar(), c.turno().id()));
                return;
            }
            Turno t = d.turno();
            int fila = 0;
            fila = renglon(fila, "Fondo inicial", Dinero.formato(r.fondoCentavos()));
            fila = renglon(fila, "+ Ventas en efectivo (recibido − cambio)", Dinero.formato(r.efectivoNetoCentavos()));
            fila = renglon(fila, "− Devoluciones en efectivo", Dinero.formato(r.devolucionesCentavos()));
            if (r.abonosEfectivoCentavos() > 0) {
                fila = renglon(fila, "+ Abonos de fiado en efectivo", Dinero.formato(r.abonosEfectivoCentavos()));
            }
            if (r.entradasCentavos() > 0) {
                fila = renglon(fila, "+ Entradas de dinero", Dinero.formato(r.entradasCentavos()));
            }
            if (r.salidasCentavos() > 0) {
                fila = renglon(fila, "− Salidas de dinero (se ven en Dinero)", Dinero.formato(r.salidasCentavos()));
            }
            fila = renglon(fila, "= Efectivo esperado", Dinero.formato(r.esperadoCentavos()));
            if (!t.abierto()) {
                fila = renglon(fila, "Efectivo contado", Dinero.formato(t.contadoCentavos()));
                fila = renglon(fila, "Diferencia", textoDiferencia(t));
            }
            fila = renglon(fila, "Tarjeta (no entra al cajón)", Dinero.formato(r.tarjetaCentavos()));
            fila = renglon(fila, "Transferencia (no entra al cajón)", Dinero.formato(r.transferenciaCentavos()));
            if (r.fiadoCentavos() > 0) {
                fila = renglon(fila, "Fiado (no entró dinero)", Dinero.formato(r.fiadoCentavos()));
            }
            if (r.abonosOtrosCentavos() > 0) {
                renglon(fila, "Abonos con tarjeta o transferencia (no entran al cajón)", Dinero.formato(r.abonosOtrosCentavos()));
            }
        } catch (RuntimeException e) {
            if (!(e instanceof com.pos.core.service.ValidacionException)) {
                e.printStackTrace();
            }
            Label error = new Label("No se pudo cargar el detalle de este corte. Vuelve a elegir el periodo para reintentar.");
            error.setWrapText(true);
            error.getStyleClass().add("mensaje-error");
            cifras.add(error, 0, 0, 2, 1);
        }
    }

    private int renglon(int fila, String concepto, String valor) {
        Label c = new Label(concepto);
        c.setWrapText(true);
        Label v = new Label(valor);
        v.getStyleClass().add("cifra");
        cifras.addRow(fila, c, v);
        return fila + 1;
    }
}
