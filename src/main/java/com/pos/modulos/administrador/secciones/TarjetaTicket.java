package com.pos.modulos.administrador.secciones;

import com.pos.app.Contenedor;
import com.pos.core.impresion.LineaTicket;
import com.pos.core.impresion.LineaTicket.Estilo;
import com.pos.core.model.AjustesTicket;
import com.pos.core.model.AjustesTicket.Papel;
import com.pos.core.service.TicketService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.modulos.comun.Impresion;
import com.pos.modulos.comun.SegundoPlano;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Configuración › Ticket: qué impresora se usa, qué dice el ticket y cómo se verá en papel. */
class TarjetaTicket extends VBox {

    private static final String SIN_IMPRESORA = "No imprimir tickets";

    private final ComboBox<String> impresora = new ComboBox<>();
    private final ComboBox<Papel> papel = new ComboBox<>();
    private final CheckBox automatico = new CheckBox("Imprimir el ticket al cobrar (si no, solo cuando se pide con Ctrl+P)");
    private final CheckBox cajon = new CheckBox("Abrir el cajón de dinero al recibir o entregar efectivo");
    private final CheckBox sinAcentos = new CheckBox("Imprimir sin acentos (si salen letras raras en la prueba)");
    private final TextArea encabezado = new TextArea();
    private final TextArea pie = new TextArea();
    private final VBox vista = new VBox();
    private final Button probar = new Button("Imprimir prueba");
    private final Label mensaje = new Label();
    private boolean llenando;

    TarjetaTicket() {
        getStyleClass().addAll("tarjeta", "tarjeta-configuracion");
        Label titulo = new Label("Ticket");
        titulo.getStyleClass().add("subtitulo");
        papel.getItems().setAll(Papel.values());
        papel.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Papel p) {
                return p == null ? "" : p.etiqueta();
            }

            @Override
            public Papel fromString(String s) {
                return null; // no es editable
            }
        });
        impresora.setPrefWidth(320);
        impresora.setAccessibleText("Impresora");
        papel.setAccessibleText("Tipo de impresora");
        impresora.valueProperty().addListener((o, a, n) -> actualizar());
        papel.valueProperty().addListener((o, a, n) -> actualizar());
        encabezado.setPromptText("Dirección, teléfono, RFC… lo que quieras que salga arriba (opcional)");
        pie.setPromptText("Por ejemplo: ¡Gracias por su compra!");
        preparar(encabezado, TicketService.MAX_ENCABEZADO, 3);
        preparar(pie, TicketService.MAX_PIE, 2);
        Button guardar = new Button("Guardar ticket");
        guardar.getStyleClass().add("primario");
        guardar.setOnAction(e -> guardar());
        probar.setOnAction(e -> probar());
        Button buscar = new Button("Buscar impresoras");
        buscar.setOnAction(e -> buscarImpresoras());
        vista.getStyleClass().add("vista-ticket");
        vista.setMaxWidth(Region.USE_PREF_SIZE);
        mensaje.setWrapText(true);
        mensaje.setMinHeight(Region.USE_PREF_SIZE);
        Controles.mostrarMensaje(mensaje, null);
        for (CheckBox c : new CheckBox[] {automatico, cajon, sinAcentos}) {
            c.setWrapText(true);
            c.setMinHeight(Region.USE_PREF_SIZE);
        }
        getChildren().addAll(titulo, texto("La impresora debe estar instalada en esta computadora. El ticket no es una "
                        + "factura."), fila(impresora, papel, buscar), automatico, cajon, sinAcentos,
                campo("Datos de la tienda", encabezado), campo("Mensaje final", pie), fila(guardar, probar), mensaje,
                texto("Así se verá:"), vista);
    }

    private static Label texto(String contenido) {
        Label l = new Label(contenido);
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        return l;
    }

    private static VBox campo(String etiqueta, Node control) {
        Label l = new Label(etiqueta);
        l.setLabelFor(control);
        VBox v = new VBox(l, control);
        v.getStyleClass().add("campo-formulario");
        return v;
    }

    private static FlowPane fila(Node... nodos) {
        FlowPane f = new FlowPane(nodos);
        f.getStyleClass().add("opciones");
        f.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return f;
    }

    private void preparar(TextArea area, int maximo, int renglones) {
        area.setPrefRowCount(renglones);
        area.setWrapText(true);
        area.setMinHeight(Region.USE_PREF_SIZE);
        area.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().length() <= maximo ? c : null));
        area.textProperty().addListener((o, a, n) -> actualizar());
        // Tab pasa al siguiente control en vez de escribir una sangría
        area.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.TAB && !e.isControlDown()) {
                e.consume(); // en JavaFX, un área de texto cambia de control con Ctrl+Tab
                area.fireEvent(new javafx.scene.input.KeyEvent(area, area, e.getEventType(), "", "\t", e.getCode(),
                        e.isShiftDown(), true, false, false));
            }
        });
    }

    /** Vuelve a leer lo guardado; las impresoras se buscan aparte porque el sistema puede tardar. */
    void cargar() {
        Controles.mostrarMensaje(mensaje, null);
        AjustesTicket a = Contenedor.tickets().ajustes();
        llenando = true;
        try {
            impresora.getItems().setAll(SIN_IMPRESORA);
            if (a.hayImpresora()) {
                impresora.getItems().add(a.impresora());
            }
            impresora.setValue(a.hayImpresora() ? a.impresora() : SIN_IMPRESORA);
            papel.setValue(a.papel());
            automatico.setSelected(a.automatico());
            cajon.setSelected(a.abreCajon());
            sinAcentos.setSelected(a.sinAcentos());
            encabezado.setText(a.encabezado());
            pie.setText(a.pie());
        } finally {
            llenando = false;
        }
        actualizar();
        buscarImpresoras();
    }

    private void buscarImpresoras() {
        SegundoPlano.ejecutar(() -> Contenedor.tickets().impresoras(), (List<String> hay) -> {
            String elegida = impresora.getValue();
            boolean falta = elegida != null && !elegida.equals(SIN_IMPRESORA) && !hay.contains(elegida);
            llenando = true;
            try {
                impresora.getItems().setAll(SIN_IMPRESORA);
                impresora.getItems().addAll(hay);
                if (falta) {
                    impresora.getItems().add(elegida);
                }
                impresora.setValue(elegida);
            } finally {
                llenando = false;
            }
            if (falta) {
                decir("La impresora «" + elegida + "» no está en esta computadora. Conéctala, o elige otra y guarda.", true);
            } else if (hay.isEmpty()) {
                decir("No hay impresoras instaladas en esta computadora. Instala la tuya y presiona «Buscar impresoras».", false);
            }
        }, e -> {
            if (!(e instanceof ValidacionException)) {
                e.printStackTrace();
            }
            decir("No se pudieron buscar las impresoras de esta computadora. Presiona «Buscar impresoras».", true);
        });
    }

    private AjustesTicket capturado() {
        String elegida = impresora.getValue();
        return new AjustesTicket(elegida == null || elegida.equals(SIN_IMPRESORA) ? null : elegida, papel.getValue(),
                automatico.isSelected(), cajon.isSelected(), sinAcentos.isSelected(), encabezado.getText(), pie.getText());
    }

    /** Lo que no aplica se apaga, y la muestra se vuelve a dibujar. */
    private void actualizar() {
        if (llenando || papel.getValue() == null) {
            return;
        }
        AjustesTicket a = capturado();
        boolean termica = a.papel() != Papel.HOJA;
        automatico.setDisable(!a.hayImpresora());
        cajon.setDisable(!a.hayImpresora() || !termica);
        sinAcentos.setDisable(!a.hayImpresora() || !termica);
        probar.setDisable(!a.hayImpresora());
        try {
            vista.getChildren().clear();
            for (LineaTicket l : Contenedor.tickets().muestra(a)) {
                Label renglon = new Label(l.texto().isEmpty() ? " " : l.texto());
                renglon.setMinWidth(Region.USE_PREF_SIZE);
                if (l.estilo() != Estilo.NORMAL) {
                    renglon.getStyleClass().add(l.estilo() == Estilo.TITULO ? "ticket-titulo" : "ticket-fuerte");
                }
                if (l.estilo() == Estilo.TITULO) {
                    renglon.setMaxWidth(Double.MAX_VALUE);
                }
                vista.getChildren().add(renglon);
            }
        } catch (ValidacionException e) {
            vista.getChildren().setAll(new Label(e.getMessage())); // demasiados renglones: al guardar también se dice
        }
    }

    private void guardar() {
        try {
            AjustesTicket a = Contenedor.tickets().guardar(capturado());
            decir(!a.hayImpresora() ? "Listo: no se imprimen tickets."
                    : a.automatico() ? "Listo: Caja imprime el ticket al cobrar."
                    : "Listo: Caja imprime el ticket cuando se pide con Ctrl+P.", false);
        } catch (ValidacionException e) {
            decir(e.getMessage(), true);
        } catch (RuntimeException e) {
            e.printStackTrace();
            decir("No se pudo guardar. Intenta de nuevo; si sigue, reinicia la aplicación.", true);
        }
    }

    private void probar() {
        AjustesTicket a = capturado();
        probar.setDisable(true);
        decir("Mandando la prueba…", false);
        Impresion.mandar(() -> Contenedor.tickets().imprimirPrueba(a), () -> {
            probar.setDisable(false);
            decir("Se mandó la prueba. Si salió bien, presiona «Guardar ticket». Si salen letras raras, marca «Imprimir sin "
                    + "acentos»; si no sale nada, prueba con «Impresora normal».", false);
        }, texto -> {
            probar.setDisable(false);
            decir(texto, true);
        });
    }

    private void decir(String texto, boolean esError) {
        mensaje.getStyleClass().setAll("label", esError ? "mensaje-error" : "mensaje-aviso");
        Controles.mostrarMensaje(mensaje, texto);
    }
}
