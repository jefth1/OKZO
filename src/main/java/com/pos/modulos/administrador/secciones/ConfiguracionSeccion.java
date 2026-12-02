package com.pos.modulos.administrador.secciones;

import com.pos.app.Contenedor;
import com.pos.core.dao.ReglaAlcoholDAO.DiaLeySeca;
import com.pos.core.dao.ReglaAlcoholDAO.Horario;
import com.pos.core.service.ReglaAlcoholService;
import com.pos.core.service.TiendaService;
import com.pos.core.service.TiendaService.HorarioDesactualizadoException;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Fechas;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Tablas;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Configuración de la tienda: nombre, horario permitido para vender alcohol y días de ley seca.
 * Caja aplica el horario y la ley seca en cuanto se guardan. Cada tarjeta muestra sus propios
 * mensajes junto a sus controles.
 */
public class ConfiguracionSeccion extends VistaSeccion {

    /** Estricta: "30/02/2027" no existe (no se convierte en el 28). */
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DIA_LARGO = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM uuuu", Fechas.ES_MX);

    private final TextField nombre = new TextField();
    private final Label mensajeTienda = mensaje();
    private final TextField inicio = new TextField();
    private final TextField fin = new TextField();
    private final Label horarioActual = new Label();
    private final Label mensajeHorario = mensaje();
    /** El horario que el jefe tiene en pantalla (el servicio lo compara con el vigente al guardar). */
    private Horario horarioVisto;
    private final DatePicker fecha = new DatePicker();
    /**
     * Texto que no era una fecha real ("30/02/2027"). Al perder el foco el DatePicker borra lo que no puede
     * convertir; se guarda aquí para devolverlo al campo y avisar, en vez de perder la captura.
     */
    private String fechaRechazada;
    private final TextField motivo = new TextField();
    private final Label mensajeLeySeca = mensaje();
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
        VBox tienda = tarjeta("Tienda", texto("Aparece en el login y en la barra superior.", false),
                fila(nombre, guardarNombre), mensajeTienda);

        // --- Alcohol ---
        inicio.setPromptText("Desde, p. ej. 10:00");
        fin.setPromptText("Hasta, p. ej. 22:00");
        inicio.setPrefColumnCount(8);
        fin.setPrefColumnCount(8);
        Button guardarHorario = new Button("Guardar horario");
        guardarHorario.setOnAction(e -> guardarHorario());
        inicio.setOnAction(e -> guardarHorario());
        fin.setOnAction(e -> guardarHorario());
        horarioActual.getStyleClass().add("texto-suave");
        VBox alcohol = tarjeta("Venta de alcohol", horarioActual, fila(inicio, new Label("a"), fin, guardarHorario),
                mensajeHorario,
                texto("Si «hasta» es antes que «desde», el horario cruza la medianoche (p. ej. 18:00 a 02:00). "
                        + "Confirma el horario con el reglamento de tu municipio.", true));

        // --- Ley seca ---
        fecha.setPromptText("dd/mm/aaaa");
        fecha.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate d) {
                return d == null ? "" : d.format(DIA);
            }

            @Override
            public LocalDate fromString(String texto) {
                LocalDate d = leerFecha(texto);
                fechaRechazada = d == null && texto != null && !texto.isBlank() ? texto.trim() : null;
                return d;
            }
        });
        // Si el jefe vacía el campo a mano, ya no hay fecha rechazada que devolver. (Cuando lo vacía el DatePicker
        // al perder el foco, el control ya no tiene el foco y se conserva.)
        fecha.getEditor().textProperty().addListener((o, antes, ahora) -> {
            if ((ahora == null || ahora.isBlank()) && fecha.isFocused()) {
                fechaRechazada = null;
            }
        });
        fecha.focusedProperty().addListener((o, antes, ahora) -> {
            if (!ahora) {
                // Después de que el DatePicker haya vaciado el campo
                javafx.application.Platform.runLater(this::devolverFechaRechazada);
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
        VBox leySeca = tarjeta("Días de ley seca", texto("Ese día Caja no vende alcohol a ninguna hora.", false),
                fila(fecha, motivo, agregar), mensajeLeySeca, dias, quitar);

        getChildren().addAll(tienda, alcohol, leySeca);
    }

    // ---------- Armado ----------

    private static Label mensaje() {
        Label l = new Label();
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        Controles.mostrarMensaje(l, null);
        return l;
    }

    private static Label texto(String contenido, boolean suave) {
        Label l = new Label(contenido);
        l.setWrapText(true);
        // Con la sección ajustada al alto, sin esto el texto se encogería a una línea con "…"
        l.setMinHeight(Region.USE_PREF_SIZE);
        if (suave) {
            l.getStyleClass().add("texto-suave");
        }
        return l;
    }

    private static VBox tarjeta(String titulo, Node... contenido) {
        Label t = new Label(titulo);
        t.getStyleClass().add("subtitulo");
        VBox caja = new VBox(t);
        caja.getChildren().addAll(contenido);
        caja.getStyleClass().addAll("tarjeta", "tarjeta-configuracion");
        return caja;
    }

    /** Fila que baja a otra línea si no cabe (letra grande en monitor chico): nada se corta. */
    private static FlowPane fila(Node... nodos) {
        FlowPane f = new FlowPane(nodos);
        f.getStyleClass().add("opciones");
        f.setAlignment(Pos.CENTER_LEFT);
        return f;
    }

    /** Mensaje dentro de la tarjeta que hizo la acción (error o confirmación). */
    private static void decir(Label donde, String texto, boolean esError) {
        donde.getStyleClass().setAll("label", esError ? "mensaje-error" : "mensaje-aviso");
        Controles.mostrarMensaje(donde, texto);
    }

    /** Como {@link #intentar}, pero el error aparece en la tarjeta. @return true si salió bien */
    private boolean intentarEn(Label donde, Runnable accion) {
        try {
            Controles.mostrarMensaje(donde, null);
            accion.run();
            return true;
        } catch (ValidacionException e) {
            decir(donde, e.getMessage(), true);
            return false;
        } catch (RuntimeException e) {
            e.printStackTrace();
            decir(donde, "No se pudo completar. Intenta de nuevo; si sigue, reinicia la aplicación.", true);
            return false;
        }
    }

    // ---------- Comportamiento ----------

    @Override
    public void alMostrar() {
        // Los valores se vuelven a cargar: los avisos de la visita anterior ya no aplican
        for (Label m : new Label[] {mensajeTienda, mensajeHorario, mensajeLeySeca}) {
            Controles.mostrarMensaje(m, null);
        }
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
        horarioVisto = h;
        horarioActual.setText("Ahora se permite " + ReglaAlcoholService.descripcion(h) + ".");
        inicio.setText(h.inicio().toString());
        fin.setText(h.fin().toString());
    }

    private void guardarNombre() {
        intentarEn(mensajeTienda, () -> {
            String guardado = Contenedor.tienda().cambiarNombre(nombre.getText());
            nombre.setText(guardado);
            // La barra superior muestra el nombre: se pone al día en el acto
            if (getScene() != null && getScene().lookup("#nombreTienda") instanceof Label marca) {
                marca.setText(guardado);
            }
            decir(mensajeTienda, "Ahora la tienda se llama «" + guardado + "».", false);
        });
    }

    private void guardarHorario() {
        try {
            Controles.mostrarMensaje(mensajeHorario, null);
            Horario h = Contenedor.tienda().guardarHorarioAlcohol(horarioVisto, leerHora(inicio, "desde"), leerHora(fin, "hasta"));
            mostrarHorario(h);
            decir(mensajeHorario, "Horario guardado: la venta de alcohol es " + ReglaAlcoholService.descripcion(h) + ".", false);
        } catch (HorarioDesactualizadoException e) {
            // El límite que el jefe no tocó toma el valor nuevo (no se devuelve uno que el otro corrigió); el que
            // sí tocó se conserva para que lo revise. El siguiente Guardar compara contra el horario avisado.
            Horario anterior = horarioVisto;
            Horario vigente = e.vigente();
            java.util.List<String> revisar = new java.util.ArrayList<>();
            sincronizarHora(inicio, anterior.inicio(), vigente.inicio(), "«desde»", revisar);
            sincronizarHora(fin, anterior.fin(), vigente.fin(), "«hasta»", revisar);
            horarioVisto = vigente;
            horarioActual.setText("Ahora se permite " + ReglaAlcoholService.descripcion(vigente) + ".");
            decir(mensajeHorario, e.getMessage() + (revisar.isEmpty()
                    ? " Los campos ya muestran ese cambio; revisa y guarda otra vez."
                    : " Tú también cambiaste " + String.join(" y ", revisar) + ": revisa y guarda otra vez."), true);
        } catch (ValidacionException e) {
            decir(mensajeHorario, e.getMessage(), true);
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; al jefe, qué pasó y qué hacer
            decir(mensajeHorario, "No se pudo guardar el horario. Intenta de nuevo; si sigue, reinicia la aplicación.", true);
        }
    }

    /** Si el campo sigue con el valor que se vio y el otro jefe lo cambió, toma el nuevo; si no, lo anota. */
    private static void sincronizarHora(TextField campo, LocalTime antes, LocalTime ahora, String cual,
                                        java.util.List<String> revisar) {
        if (antes.equals(ahora)) {
            return;
        }
        if (antes.equals(horaOpcional(campo.getText()))) {
            campo.setText(ahora.toString());
        } else {
            revisar.add(cual);
        }
    }

    /** "10", "10:00" o "9:30". Sin segundos: lo que se escribe es lo que se guarda. */
    private static LocalTime leerHora(TextField campo, String cual) {
        LocalTime hora = horaOpcional(campo.getText());
        if (hora == null) {
            campo.requestFocus();
            campo.selectAll();
            throw new ValidacionException("Revisa la hora «" + cual + "»: escríbela como 10:00 o 22:30.");
        }
        return hora;
    }

    /** La hora escrita, o null si no tiene la forma H, HH, H:mm o HH:mm (o no existe, como 25:00). */
    private static LocalTime horaOpcional(String texto) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})(?::(\\d{2}))?").matcher(texto.trim());
        if (!m.matches()) {
            return null;
        }
        int h = Integer.parseInt(m.group(1));
        int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        return h < 24 && min < 60 ? LocalTime.of(h, min) : null;
    }

    /** null si está vacía o no es una fecha real. */
    private static LocalDate leerFecha(String texto) {
        try {
            return texto == null || texto.isBlank() ? null : LocalDate.parse(texto.trim(), DIA);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Si el DatePicker borró una fecha que no existe, la regresa al campo y avisa en la tarjeta. */
    private void devolverFechaRechazada() {
        if (fechaRechazada != null && fecha.getValue() == null && fecha.getEditor().getText().isBlank()) {
            fecha.getEditor().setText(fechaRechazada);
            decir(mensajeLeySeca, FECHA_INVALIDA, true);
        }
    }

    private static final String FECHA_INVALIDA =
            "Esa fecha no existe o está mal escrita: escríbela como 20/12/2026 o elígela en el calendario.";

    private void agregarDia() {
        // Se lee el texto escrito (el calendario solo lo toma al confirmar) y se valida estricto. Si el
        // DatePicker ya vació una fecha imposible al perder el foco, cuenta lo que el jefe escribió.
        String escrito = fecha.getEditor().getText();
        if (escrito.isBlank() && fecha.getValue() == null && fechaRechazada != null) {
            escrito = fechaRechazada;
            fecha.getEditor().setText(escrito);
        }
        LocalDate elegida = leerFecha(escrito);
        if (elegida == null) {
            decir(mensajeLeySeca, escrito.isBlank() ? "Elige la fecha del día de ley seca." : FECHA_INVALIDA, true);
            fecha.getEditor().requestFocus();
            fecha.getEditor().selectAll();
            return;
        }
        fechaRechazada = null;
        intentarEn(mensajeLeySeca, () -> {
            Contenedor.tienda().agregarLeySeca(elegida, motivo.getText());
            dias.getItems().setAll(Contenedor.tienda().diasLeySeca());
            fecha.setValue(null);
            fecha.getEditor().clear();
            motivo.clear();
            decir(mensajeLeySeca, "Día de ley seca agregado: " + elegida.format(DIA_LARGO) + ".", false);
        });
    }

    private void quitarDia() {
        DiaLeySeca d = dias.getSelectionModel().getSelectedItem();
        if (d == null) {
            return;
        }
        panel.mostrar(new ConfirmacionDialogo("¿Quitar la ley seca del " + d.fecha().format(DIA) + "?",
                "Ese día Caja volverá a vender alcohol en el horario permitido.", "Quitar"), ok -> {
            if (intentarEn(mensajeLeySeca, () -> {
                Contenedor.tienda().quitarLeySeca(d);
                dias.getItems().setAll(Contenedor.tienda().diasLeySeca());
            })) {
                decir(mensajeLeySeca, "Se quitó la ley seca del " + d.fecha().format(DIA_LARGO) + ".", false);
            } else {
                // Si otro jefe lo cambió o ya lo quitó, la lista se pone al día (el aviso se queda)
                try {
                    dias.getItems().setAll(Contenedor.tienda().diasLeySeca());
                } catch (RuntimeException ignorada) {
                    // el aviso de la tarjeta ya explica el fallo
                }
            }
        });
    }
}
