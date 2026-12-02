package com.pos.modulos.administrador.secciones;

import com.pos.app.Contenedor;
import com.pos.core.model.Reportes.Periodo;
import com.pos.core.service.ReporteService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Fechas;
import com.pos.modulos.comun.CampoFecha;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Elegir el periodo de un reporte: Hoy, Esta semana (lunes a hoy), Este mes o un Rango de días. Los tres
 * primeros se aplican al tocarlos; el rango, con «Ver» o Enter. Los errores del rango aparecen aquí mismo,
 * junto a las fechas, y la línea de abajo dice siempre qué días se están viendo.
 */
public class SelectorPeriodo extends VBox {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' uuuu", Fechas.ES_MX);

    /** Periodos rápidos. */
    public enum Rapido { HOY, SEMANA, MES }

    private final ToggleGroup grupo = new ToggleGroup();
    private final ToggleButton hoy = opcion("Hoy");
    private final ToggleButton semana = opcion("Esta semana");
    private final ToggleButton mes = opcion("Este mes");
    private final ToggleButton rango = opcion("Rango");
    private final CampoFecha desde = new CampoFecha();
    private final CampoFecha hasta = new CampoFecha();
    private final Button ver = new Button("Ver");
    private final FlowPane filaRango;
    private final Label mensaje = new Label();
    private final Label descripcion = new Label();
    private final Consumer<Periodo> alElegir;
    /** Qué se está viendo, para la línea de descripción ("turnos abiertos"); vacío = ventas. */
    private final String que;
    private Periodo actual;

    /**
     * @param inicial  el periodo con que abre la sección
     * @param alElegir qué hacer con el periodo elegido (cargar el reporte)
     */
    public SelectorPeriodo(Rapido inicial, Consumer<Periodo> alElegir) {
        this(inicial, "", alElegir);
    }

    /** @param que qué filtra el periodo, si no son ventas (p. ej. "turnos abiertos") */
    public SelectorPeriodo(Rapido inicial, String que, Consumer<Periodo> alElegir) {
        this.alElegir = alElegir;
        this.que = que;
        getStyleClass().add("selector-periodo");
        Controles.evitarDeseleccion(grupo);
        FlowPane opciones = new FlowPane(hoy, semana, mes, rango);
        opciones.getStyleClass().add("opciones");
        desde.setAccessibleText("Primer día del rango");
        hasta.setAccessibleText("Último día del rango");
        Label a = new Label("al");
        filaRango = new FlowPane(new Label("Del"), desde, a, hasta, ver);
        filaRango.getStyleClass().add("opciones");
        filaRango.setAlignment(Pos.CENTER_LEFT);
        mensaje.setWrapText(true);
        mensaje.setMinHeight(Region.USE_PREF_SIZE);
        mensaje.getStyleClass().add("mensaje-error");
        Controles.mostrarMensaje(mensaje, null);
        descripcion.setWrapText(true);
        descripcion.setMinHeight(Region.USE_PREF_SIZE);
        descripcion.getStyleClass().add("texto-suave");
        getChildren().addAll(opciones, filaRango, mensaje, descripcion);

        hoy.setOnAction(e -> elegir(Contenedor.reportes().hoy()));
        semana.setOnAction(e -> elegir(Contenedor.reportes().semana()));
        mes.setOnAction(e -> elegir(Contenedor.reportes().mes()));
        rango.setOnAction(e -> {
            mostrarRango(true);
            if (desde.getEditor().getText().isBlank() && actual != null) {
                // Parte del periodo que se estaba viendo: casi siempre se ajusta un día, no se escribe todo
                desde.setValue(actual.desde());
                hasta.setValue(actual.hasta());
            }
            desde.corregir();
        });
        ver.setOnAction(e -> aplicarRango());
        // Enter aplica el rango con el calendario cerrado (el DatePicker procesa Enter a su manera: se intercepta)
        hasta.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER && !hasta.isShowing()) {
                e.consume();
                aplicarRango();
            }
        });
        desde.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER && !desde.isShowing()) {
                e.consume();
                hasta.corregir();
            }
        });
        desde.alRechazar(() -> Controles.mostrarMensaje(mensaje, "El primer día no existe o está mal escrito: escríbelo como 01/12/2026."));
        hasta.alRechazar(() -> Controles.mostrarMensaje(mensaje, "El último día no existe o está mal escrito: escríbelo como 31/12/2026."));

        (switch (inicial) {
            case HOY -> hoy;
            case SEMANA -> semana;
            case MES -> mes;
        }).setSelected(true);
        mostrarRango(false);
    }

    private ToggleButton opcion(String texto) {
        ToggleButton b = new ToggleButton(texto);
        b.setToggleGroup(grupo);
        return b;
    }

    private void mostrarRango(boolean visible) {
        filaRango.setVisible(visible);
        filaRango.setManaged(visible);
    }

    /** Vuelve a cargar el periodo elegido (al volver a la sección, "Hoy" vuelve a ser hoy). */
    public void recargar() {
        if (rango.isSelected() && actual != null) {
            elegir(actual);
        } else if (semana.isSelected()) {
            elegir(Contenedor.reportes().semana());
        } else if (mes.isSelected()) {
            elegir(Contenedor.reportes().mes());
        } else {
            elegir(Contenedor.reportes().hoy());
        }
    }

    private void aplicarRango() {
        String textoDesde = desde.escrito();
        String textoHasta = hasta.escrito();
        LocalDate a = CampoFecha.leer(textoDesde);
        LocalDate b = CampoFecha.leer(textoHasta);
        if (a == null) {
            Controles.mostrarMensaje(mensaje, textoDesde.isBlank() ? "Escribe el primer día del rango."
                    : "El primer día no existe o está mal escrito: escríbelo como 01/12/2026.");
            desde.corregir();
            return;
        }
        if (b == null) {
            Controles.mostrarMensaje(mensaje, textoHasta.isBlank() ? "Escribe el último día del rango."
                    : "El último día no existe o está mal escrito: escríbelo como 31/12/2026.");
            hasta.corregir();
            return;
        }
        try {
            elegir(ReporteService.rango(a, b));
        } catch (ValidacionException e) {
            Controles.mostrarMensaje(mensaje, e.getMessage());
            hasta.corregir();
        }
    }

    private void elegir(Periodo p) {
        Controles.mostrarMensaje(mensaje, null);
        if (!rango.isSelected()) {
            mostrarRango(false);
        }
        actual = p;
        String viendo = que.isEmpty() ? "Viendo" : "Viendo " + que;
        descripcion.setText(p.dias() == 1
                ? viendo + " el " + p.desde().format(DIA) + "."
                : viendo + " del " + p.desde().format(DIA) + " al " + p.hasta().format(DIA) + " (" + p.dias() + " días).");
        alElegir.accept(p);
    }

    /** Periodo que se está viendo, para volver a cargarlo igual (p. ej. si un turno cambió de estado). */
    Periodo actualParaRecargar() {
        return actual;
    }

    /** Opción elegida, para el foco inicial de la sección. */
    public Node enfoque() {
        return (Node) grupo.getSelectedToggle();
    }
}
