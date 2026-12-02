package com.pos.modulos.administrador.secciones;

import com.pos.app.Contenedor;
import com.pos.core.dao.ReglaAlcoholDAO.DiaLeySeca;
import com.pos.core.dao.ReglaAlcoholDAO.Horario;
import com.pos.core.service.ReglaAlcoholService;
import com.pos.core.service.TiendaService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Fechas;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Tablas;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Configuración de la tienda: nombre, horario permitido para vender alcohol y días de ley seca.
 * Caja aplica el horario y la ley seca en cuanto se guardan.
 */
public class ConfiguracionSeccion extends VistaSeccion {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DIA_LARGO = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM yyyy", Fechas.ES_MX);

    private final TextField nombre = new TextField();
    private final TextField inicio = new TextField();
    private final TextField fin = new TextField();
    private final Label horarioActual = new Label();
    private final DatePicker fecha = new DatePicker();
    private final TextField motivo = new TextField();
    private final TableView<DiaLeySeca> dias = Tablas.nueva("No hay días de ley seca próximos.");
    private final Button quitar = new Button("Quitar día");

    public ConfiguracionSeccion(PanelJefe panel) {
        super(panel, Seccion.CONFIGURACION);

        // --- Tienda ---
        nombre.setPromptText("Nombre de la tienda");
        nombre.setTextFormatter(new javafx.scene.control.TextFormatter<String>(c ->
                c.getControlNewText().length() <= TiendaService.MAX_NOMBRE ? c : null));
        Button guardarNombre = new Button("Guardar nombre");
        guardarNombre.setOnAction(e -> guardarNombre());
        nombre.setOnAction(e -> guardarNombre());
        VBox tienda = tarjeta("Tienda", new Label("Aparece en el login y en la barra superior."), fila(nombre, guardarNombre));

        // --- Alcohol ---
        inicio.setPromptText("Desde, p. ej. 10:00");
        fin.setPromptText("Hasta, p. ej. 22:00");
        inicio.setPrefColumnCount(8);
        fin.setPrefColumnCount(8);
        Button guardarHorario = new Button("Guardar horario");
        guardarHorario.setOnAction(e -> guardarHorario());
        inicio.setOnAction(e -> guardarHorario());
        fin.setOnAction(e -> guardarHorario());
        horarioActual.setWrapText(true);
        horarioActual.getStyleClass().add("texto-suave");
        Label ayudaHorario = new Label("Si «hasta» es antes que «desde», el horario cruza la medianoche (p. ej. 18:00 a 02:00). "
                + "Confirma el horario con el reglamento de tu municipio.");
        ayudaHorario.setWrapText(true);
        ayudaHorario.getStyleClass().add("texto-suave");
        VBox alcohol = tarjeta("Venta de alcohol", horarioActual, fila(inicio, new Label("a"), fin, guardarHorario), ayudaHorario);

        // --- Ley seca ---
        fecha.setPromptText("dd/mm/aaaa");
        fecha.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate d) {
                return d == null ? "" : d.format(DIA);
            }

            @Override
            public LocalDate fromString(String texto) {
                try {
                    return texto == null || texto.isBlank() ? null : LocalDate.parse(texto.trim(), DIA);
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        });
        motivo.setPromptText("Motivo (opcional), p. ej. Elecciones");
        motivo.setTextFormatter(new javafx.scene.control.TextFormatter<String>(c ->
                c.getControlNewText().length() <= TiendaService.MAX_MOTIVO ? c : null));
        Button agregar = new Button("Agregar día");
        agregar.setOnAction(e -> agregarDia());
        motivo.setOnAction(e -> agregarDia());
        dias.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Día", d -> d.fecha().format(DIA_LARGO), false), 16));
        dias.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Motivo", d -> d.motivo().isBlank() ? "—" : d.motivo(), false), 12));
        dias.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> quitar.setDisable(n == null));
        quitar.setDisable(true);
        quitar.setOnAction(e -> quitarDia());
        VBox leySeca = tarjeta("Días de ley seca", new Label("Ese día Caja no vende alcohol a ninguna hora."),
                fila(fecha, motivo, agregar), dias, quitar);

        getChildren().addAll(tienda, alcohol, leySeca);
    }

    private static VBox tarjeta(String titulo, Node... contenido) {
        Label t = new Label(titulo);
        t.getStyleClass().add("subtitulo");
        VBox caja = new VBox(t);
        caja.getChildren().addAll(contenido);
        caja.getStyleClass().addAll("tarjeta", "tarjeta-configuracion");
        for (Node n : contenido) {
            if (n instanceof Label l) {
                l.setWrapText(true);
                // Con la sección ajustada al alto, sin esto el texto se encogería a una línea con "…"
                l.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            }
        }
        return caja;
    }

    /** Fila que baja a otra línea si no cabe (letra grande en monitor chico): nada se corta. */
    private static javafx.scene.layout.FlowPane fila(Node... nodos) {
        javafx.scene.layout.FlowPane f = new javafx.scene.layout.FlowPane(nodos);
        f.getStyleClass().add("opciones");
        f.setAlignment(Pos.CENTER_LEFT);
        return f;
    }

    @Override
    public void alMostrar() {
        intentar(() -> {
            nombre.setText(Contenedor.tienda().nombre());
            mostrarHorario(Contenedor.tienda().horarioAlcohol());
            dias.getItems().setAll(Contenedor.tienda().diasLeySeca());
        });
    }

    @Override
    public Node enfoqueInicial() {
        return nombre;
    }

    private void mostrarHorario(Horario h) {
        horarioActual.setText("Ahora se permite " + ReglaAlcoholService.descripcion(h) + ".");
        inicio.setText(h.inicio().toString());
        fin.setText(h.fin().toString());
    }

    private void guardarNombre() {
        intentar(() -> {
            String guardado = Contenedor.tienda().cambiarNombre(nombre.getText());
            nombre.setText(guardado);
            aviso("Ahora la tienda se llama «" + guardado + "».");
        });
    }

    private void guardarHorario() {
        intentar(() -> {
            Horario h = Contenedor.tienda().guardarHorarioAlcohol(leerHora(inicio, "desde"), leerHora(fin, "hasta"));
            mostrarHorario(h);
            aviso("Horario guardado: la venta de alcohol es " + ReglaAlcoholService.descripcion(h) + ".");
        });
    }

    /** "10", "10:00" o "9:30". */
    private static LocalTime leerHora(TextField campo, String cual) {
        String texto = campo.getText().trim();
        try {
            if (texto.matches("\\d{1,2}")) {
                return LocalTime.of(Integer.parseInt(texto), 0);
            }
            return LocalTime.parse(texto.length() == 4 ? "0" + texto : texto);
        } catch (java.time.DateTimeException | NumberFormatException e) {
            campo.requestFocus();
            throw new ValidacionException("Revisa la hora «" + cual + "»: escríbela como 10:00 o 22:30.");
        }
    }

    private void agregarDia() {
        // El DatePicker solo toma lo escrito al confirmar; se lee el texto por si no se presionó Enter en él
        LocalDate elegida = fecha.getConverter().fromString(fecha.getEditor().getText());
        if (elegida == null && !fecha.getEditor().getText().isBlank()) {
            error("Revisa la fecha: escríbela como 20/12/2026 o elígela en el calendario.");
            return;
        }
        intentar(() -> {
            Contenedor.tienda().agregarLeySeca(elegida, motivo.getText());
            dias.getItems().setAll(Contenedor.tienda().diasLeySeca());
            fecha.setValue(null);
            fecha.getEditor().clear();
            motivo.clear();
            aviso("Día de ley seca agregado: " + elegida.format(DIA_LARGO) + ".");
        });
    }

    private void quitarDia() {
        DiaLeySeca d = dias.getSelectionModel().getSelectedItem();
        if (d == null) {
            return;
        }
        panel.mostrar(new ConfirmacionDialogo("¿Quitar la ley seca del " + d.fecha().format(DIA) + "?",
                "Ese día Caja volverá a vender alcohol en el horario permitido.", "Quitar"), ok -> {
            if (intentar(() -> {
                Contenedor.tienda().quitarLeySeca(d.fecha());
                dias.getItems().setAll(Contenedor.tienda().diasLeySeca());
            })) {
                aviso("Se quitó la ley seca del " + d.fecha().format(DIA_LARGO) + ".");
            }
        });
    }
}
