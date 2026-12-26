package com.pos.modulos.administrador.secciones;

import com.pos.app.Actualizaciones;
import com.pos.app.Contenedor;
import com.pos.core.dao.ReglaAlcoholDAO.DiaLeySeca;
import com.pos.core.dao.ReglaAlcoholDAO.Horario;
import com.pos.core.service.Permisos;
import com.pos.core.service.ReglaAlcoholService;
import com.pos.core.service.RespaldoService;
import com.pos.core.service.TiendaService;
import com.pos.core.service.TiendaService.HorarioDesactualizadoException;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Fechas;
import com.pos.modulos.administrador.PanelJefe;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.administrador.dialogos.ActualizarDialogo;
import com.pos.modulos.comun.Archivos;
import com.pos.modulos.comun.CampoFecha;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.SegundoPlano;
import com.pos.modulos.comun.Tablas;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Configuración de la tienda: nombre, ticket, horario permitido para vender alcohol y días de ley seca.
 * Caja aplica el horario y la ley seca en cuanto se guardan. Cada tarjeta muestra sus propios
 * mensajes junto a sus controles.
 */
public class ConfiguracionSeccion extends VistaSeccion {

    /** Estricta: "30/02/2027" no existe (no se convierte en el 28). */
    private static final DateTimeFormatter DIA = CampoFecha.FORMATO;
    private static final DateTimeFormatter DIA_LARGO = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM uuuu", Fechas.ES_MX);
    private static final DateTimeFormatter FECHA_RESPALDO =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM uuuu, HH:mm", Fechas.ES_MX);

    private static final DateTimeFormatter RESPALDO_CORTO = DateTimeFormatter.ofPattern("d 'de' MMMM, HH:mm", Fechas.ES_MX);

    private final TextField nombre = new TextField();
    private final Label mensajeTienda = mensaje();
    private final TextField inicio = new TextField();
    private final TextField fin = new TextField();
    private final Label horarioActual = new Label();
    private final Label mensajeHorario = mensaje();
    /** El horario que el jefe tiene en pantalla (el servicio lo compara con el vigente al guardar). */
    private Horario horarioVisto;
    /** ¿El jefe ya confirmó el horario de alcohol? (Una tienda que actualizó desde la 1.0.0 empieza sin confirmar.) */
    private boolean confirmado = true;
    /** Solo mientras falta confirmar: confirmado, ya no hay nada que revisar. */
    private final Label ayudaReglamento = new Label("Verifica que el horario coincida con el reglamento de tu municipio.");
    private final CampoFecha fecha = new CampoFecha();
    private final TextField motivo = new TextField();
    private final Label mensajeLeySeca = mensaje();
    private final TableView<DiaLeySeca> dias = Tablas.nueva("No hay días de ley seca próximos.");
    private final Button quitar = new Button("Quitar día");
    private final Label ultimoRespaldo = texto("", true);
    private final Label mensajeRespaldo = mensaje();
    private final Button respaldarAhora = new Button("Respaldar ahora");
    private final Button respaldarEnCarpeta = new Button("Respaldar en otra carpeta…");
    private final Button buscarVersion = new Button("Buscar versión nueva");
    private final Label mensajeVersion = mensaje();
    private final TarjetaTicket ticket = new TarjetaTicket();
    private final Apartado tienda;
    private final Apartado impresion;
    private final Apartado alcohol;
    private final Apartado leySeca;
    private final Apartado respaldos;
    private final Button restaurarRespaldo = new Button("Restaurar un respaldo…");
    /** Hay un respaldo en curso: el resultado no se borra al volver a la sección. */
    private boolean respaldando;
    /** El resultado llegó con la sección fuera de pantalla: se conserva hasta que el jefe vuelva a verla. */
    private boolean resultadoSinVer;

    public ConfiguracionSeccion(PanelJefe panel) {
        super(panel, Seccion.CONFIGURACION);

        // --- Tienda ---
        nombre.setPromptText("Nombre de la tienda");
        nombre.setTextFormatter(new javafx.scene.control.TextFormatter<String>(c ->
                c.getControlNewText().length() <= TiendaService.MAX_NOMBRE ? c : null));
        Button guardarNombre = new Button("Guardar nombre");
        guardarNombre.setOnAction(e -> guardarNombre());
        nombre.setOnAction(e -> guardarNombre());
        tienda = new Apartado("Tienda", texto("Aparece en el login y en la barra superior.", false),
                fila(nombre, guardarNombre), mensajeTienda);

        // --- Alcohol ---
        inicio.setPromptText("Inicio, p. ej. 10:00");
        fin.setPromptText("Fin, p. ej. 22:00");
        inicio.setPrefColumnCount(8);
        fin.setPrefColumnCount(8);
        Button guardarHorario = new Button("Guardar horario");
        guardarHorario.setOnAction(e -> guardarHorario());
        // Enter avanza (inicio → fin → botón) y no guarda: guardar confirma el horario, y un Enter a medio editar
        // confirmaría un horario incompleto
        inicio.setOnAction(e -> fin.requestFocus());
        fin.setOnAction(e -> guardarHorario.requestFocus());
        // Un botón enfocado de JavaFX solo responde a Espacio: Enter también guarda
        guardarHorario.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                e.consume();
                guardarHorario();
            }
        });
        horarioActual.getStyleClass().add("texto-suave");
        horarioActual.setWrapText(true);
        horarioActual.setMinHeight(Region.USE_PREF_SIZE); // el aviso «Sin confirmar» ocupa dos líneas
        ayudaReglamento.getStyleClass().add("texto-suave");
        ayudaReglamento.setWrapText(true);
        ayudaReglamento.setMinHeight(Region.USE_PREF_SIZE);
        alcohol = new Apartado("Venta de alcohol", horarioActual,
                fila(etiquetaDe("Inicio", inicio), inicio, etiquetaDe("Fin", fin), fin, guardarHorario), mensajeHorario,
                texto("Si la hora de fin es anterior a la de inicio, la venta termina al día siguiente "
                        + "(p. ej. 18:00 a 02:00).", true), ayudaReglamento);

        // --- Ley seca ---
        fecha.alRechazar(() -> decir(mensajeLeySeca, FECHA_INVALIDA, true));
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
        leySeca = new Apartado("Días de ley seca", texto("Ese día Caja no vende alcohol a ninguna hora.", false),
                fila(fecha, motivo, agregar), mensajeLeySeca, dias, quitar);

        // --- Respaldos ---
        respaldarAhora.setOnAction(e -> respaldar(null, false));
        respaldarEnCarpeta.setOnAction(e -> elegirCarpetaYRespaldar());
        restaurarRespaldo.setOnAction(e ->
                com.pos.modulos.login.RestaurarRespaldoController.abrirDesdePanel(restaurarRespaldo));
        respaldos = new Apartado("Respaldos",
                texto("Una copia de todos los datos de la tienda. OKZO guarda una copia automática después de cada "
                        + "corte (conserva las " + RespaldoService.AUTOMATICOS_QUE_SE_CONSERVAN + " más recientes) y antes "
                        + "de actualizarse (esas no se borran).", false),
                ultimoRespaldo, fila(respaldarAhora, respaldarEnCarpeta), mensajeRespaldo,
                texto("La copia contiene los datos de la tienda (ventas, clientes y cuentas): guárdala en un lugar "
                        + "seguro y también fuera de esta computadora, por ejemplo en una memoria USB que guardes tú.",
                        true),
                texto("Restaurar vuelve la tienda al momento de un respaldo (antes se guarda una copia de los datos "
                        + "actuales). Hay que haber hecho el corte de caja.", false),
                restaurarRespaldo);

        // --- Versión ---
        buscarVersion.setOnAction(e -> buscarVersion());
        Apartado version = new Apartado("Versión de OKZO", texto(Actualizaciones.activas()
                        ? "Tienes la versión " + Actualizaciones.version() + ". OKZO busca versiones nuevas al abrirse y te avisa "
                                + "en Inicio."
                        : "Esta es una copia de desarrollo: solo se actualiza un OKZO instalado.", false),
                buscarVersion, mensajeVersion);
        mostrarSi(buscarVersion, Actualizaciones.activas());

        version.estado(Actualizaciones.activas() ? Actualizaciones.version() : "Copia de desarrollo");
        impresion = new Apartado("Ticket", ticket);
        getChildren().addAll(tienda, impresion, alcohol, leySeca, respaldos, version);
    }

    // ---------- Armado ----------

    private static Label mensaje() {
        Label l = new Label();
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        Controles.mostrarMensaje(l, null);
        return l;
    }

    /** Etiqueta asociada a su campo (la lee el lector de pantalla al llegar al campo). */
    private static Label etiquetaDe(String texto, TextField campo) {
        Label l = new Label(texto);
        l.setLabelFor(campo);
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

    /** Fila que baja a otra línea si no cabe (letra grande en monitor chico): nada se corta. */
    private static FlowPane fila(Node... nodos) {
        FlowPane f = new FlowPane(nodos);
        f.getStyleClass().add("opciones");
        f.setAlignment(Pos.CENTER_LEFT);
        return f;
    }

    /** Mensaje dentro de la tarjeta que hizo la acción (error o confirmación). */
    private void decir(Label donde, String texto, boolean esError) {
        ponerEstados();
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

    private void buscarVersion() {
        buscarVersion.setDisable(true);
        decir(mensajeVersion, "Buscando…", false);
        Actualizaciones.buscar(hay -> {
            buscarVersion.setDisable(false);
            if (!hay) {
                decir(mensajeVersion, "Ya tienes la versión más reciente.", false);
                return;
            }
            Controles.mostrarMensaje(mensajeVersion, null);
            if (getScene() != null) { // si ya se fue a otra sección, lo verá en Inicio
                panel.mostrar(new ActualizarDialogo(Actualizaciones.disponible().get()), x -> { });
            }
        }, e -> {
            buscarVersion.setDisable(false);
            decir(mensajeVersion, "No se pudo buscar. Revisa que la computadora tenga internet y vuelve a intentarlo.", true);
        });
    }

    @Override
    public void alMostrar() {
        // Los valores se vuelven a cargar: los avisos de la visita anterior ya no aplican
        for (Label m : new Label[] {mensajeTienda, mensajeHorario, mensajeLeySeca, mensajeVersion}) {
            Controles.mostrarMensaje(m, null);
        }
        if (!respaldando && !resultadoSinVer) {
            Controles.mostrarMensaje(mensajeRespaldo, null);
        }
        resultadoSinVer = false;
        mostrarUltimoRespaldo();
        intentar(() -> {
            nombre.setText(Contenedor.tienda().nombre());
            confirmado = Contenedor.tienda().horarioAlcoholConfirmado();
            mostrarHorario(Contenedor.tienda().horarioAlcohol());
            dias.getItems().setAll(Contenedor.tienda().diasLeySeca());
            ticket.cargar();
            if (!confirmado) {
                alcohol.abrir(); // a esto manda el aviso de Inicio: Caja no vende alcohol hasta confirmarlo
            }
        });
        ponerEstados();
    }

    /** Lo que dice cada apartado sin desplegarlo. */
    private void ponerEstados() {
        tienda.estado(nombre.getText());
        impresion.estado(ticket.estado());
        alcohol.estado(!confirmado ? "Falta confirmar el horario"
                : horarioVisto == null ? "" : horarioVisto.inicio() + " a " + horarioVisto.fin());
        int n = dias.getItems().size();
        leySeca.estado(n == 0 ? "Ninguno próximo" : n == 1 ? "1 próximo" : n + " próximos");
    }

    /**
     * Al volver de la caja no se recargan los campos: el jefe pudo dejar el nombre o el horario a medio escribir.
     * Lo único que pudo cambiar con las ventas es el último respaldo (el del corte).
     */
    @Override
    public void alVolver() {
        resultadoSinVer = false; // el resultado de un respaldo terminado mientras tanto ya se ve
        mostrarUltimoRespaldo();
    }

    @Override
    public Node enfoqueInicial() {
        return tienda.titulo();
    }

    private void mostrarUltimoRespaldo() {
        try {
            respaldos.estado(Contenedor.respaldos().ultimo().map(u -> "El último, " + u.fecha().format(RESPALDO_CORTO))
                    .orElse("Todavía no hay"));
            ultimoRespaldo.setText(Contenedor.respaldos().ultimo()
                    .map(u -> "Último respaldo correcto: " + u.fecha().format(FECHA_RESPALDO) + " (" + u.donde() + ").")
                    .orElse("Todavía no hay respaldos."));
        } catch (RuntimeException e) {
            e.printStackTrace();
            ultimoRespaldo.setText("No se pudo leer cuándo fue el último respaldo.");
        }
    }

    private void elegirCarpetaYRespaldar() {
        Path carpeta = Archivos.elegirCarpeta(this, "Elige dónde guardar el respaldo");
        if (carpeta != null) {
            respaldar(carpeta, false);
        }
    }

    /**
     * Respaldo manual fuera del hilo de la pantalla. Si la carpeta elegida no protege el archivo (memoria USB), antes
     * de escribir nada se explica y se pide confirmar.
     */
    private void respaldar(Path carpeta, boolean aceptaSinProteccion) {
        respaldando = true;
        respaldarAhora.setDisable(true);
        respaldarEnCarpeta.setDisable(true);
        restaurarRespaldo.setDisable(true);
        decir(mensajeRespaldo, "Guardando respaldo…", false);
        String sesion = com.pos.core.session.Sesion.id();
        SegundoPlano.ejecutar(() -> Permisos.enSesion(sesion,
                () -> Contenedor.respaldos().respaldarAhora(carpeta, aceptaSinProteccion)), m -> {
            terminarRespaldo();
            decir(mensajeRespaldo, "Respaldo guardado " + Contenedor.respaldos().dondeQuedo(m.respaldo()) + "."
                    + (m.constanciaCompleta() ? "" : " Ojo: no se pudo anotar el final en la bitácora (sí quedó "
                    + "anotado el inicio)."), false);
            mostrarUltimoRespaldo();
        }, e -> {
            terminarRespaldo();
            if (e instanceof RespaldoService.DestinoNoPrivadoException) {
                Controles.mostrarMensaje(mensajeRespaldo, null);
                panel.mostrar(new ConfirmacionDialogo("¿Guardar el respaldo en esa carpeta?",
                        "El respaldo contiene los datos de la tienda y los hashes de los PIN y las contraseñas. "
                                + "Cualquiera con acceso a esa carpeta o memoria USB puede copiar el archivo. Guárdala "
                                + "en un lugar seguro.", "Guardar de todos modos"),
                        ok -> respaldar(carpeta, true));
            } else if (e instanceof RespaldoService.RespaldoFallidoException || e instanceof ValidacionException) {
                decir(mensajeRespaldo, e.getMessage(), true);
            } else {
                e.printStackTrace();
                decir(mensajeRespaldo, "No se pudo respaldar. Intenta de nuevo; si sigue, reinicia la aplicación.", true);
            }
        });
    }

    private void terminarRespaldo() {
        respaldando = false;
        resultadoSinVer = getScene() == null; // el jefe se fue a otra sección mientras se guardaba
        respaldarAhora.setDisable(false);
        respaldarEnCarpeta.setDisable(false);
        restaurarRespaldo.setDisable(false);
    }

    private void mostrarHorario(Horario h) {
        horarioVisto = h;
        textoHorario(h);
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
            Horario h = Contenedor.tienda().guardarHorarioAlcohol(horarioVisto, leerHora(inicio, "de inicio"),
                    leerHora(fin, "de fin"));
            boolean eraSinConfirmar = !confirmado;
            confirmado = true; // guardar lo confirma
            mostrarHorario(h);
            // El horario ya se lee arriba («Ahora se permite…»): aquí solo el resultado, sin repetirlo
            decir(mensajeHorario, eraSinConfirmar ? "Horario confirmado." : "Horario guardado.", false);
        } catch (HorarioDesactualizadoException e) {
            // El límite que el jefe no tocó toma el valor nuevo (no se devuelve uno que el otro corrigió); el que
            // sí tocó se conserva para que lo revise. El siguiente Guardar compara contra el horario avisado.
            Horario anterior = horarioVisto;
            Horario vigente = e.vigente();
            java.util.List<String> revisar = new java.util.ArrayList<>();
            sincronizarHora(inicio, anterior.inicio(), vigente.inicio(), "la hora de inicio", revisar);
            sincronizarHora(fin, anterior.fin(), vigente.fin(), "la hora de fin", revisar);
            horarioVisto = vigente;
            textoHorario(vigente);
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
            throw new ValidacionException("Revisa la hora " + cual + ": escríbela como 10:00 o 22:30.");
        }
        return hora;
    }

    /** La hora escrita, o null si no tiene la forma H, HH, H:mm o HH:mm (o no existe, como 25:00). */
    private static LocalTime horaOpcional(String texto) {
        return com.pos.core.util.Horas.leer(texto);
    }

    /**
     * Sin confirmar (tienda que actualizó desde la 1.0.0), Caja no vende alcohol: se dice en rojo y qué hacer.
     */
    private void textoHorario(Horario h) {
        horarioActual.getStyleClass().removeAll("texto-suave", "mensaje-error");
        ayudaReglamento.setVisible(!confirmado);
        ayudaReglamento.setManaged(!confirmado);
        if (confirmado) {
            horarioActual.getStyleClass().add("texto-suave");
            horarioActual.setText("Ahora se permite " + ReglaAlcoholService.descripcion(h) + ", salvo los días de ley seca.");
        } else {
            horarioActual.getStyleClass().add("mensaje-error");
            horarioActual.setText("Sin confirmar: Caja no vende alcohol hasta que revises el horario ("
                    + ReglaAlcoholService.descripcion(h) + ") y presiones «Guardar horario».");
        }
    }

    private static final String FECHA_INVALIDA =
            "Esa fecha no existe o está mal escrita: escríbela como 20/12/2026 o elígela en el calendario.";

    private void agregarDia() {
        // Se lee lo escrito (el calendario solo lo toma al confirmar), estricto; si el DatePicker vació una
        // fecha imposible al perder el foco, cuenta lo que el jefe escribió
        String escrito = fecha.escrito();
        LocalDate elegida = CampoFecha.leer(escrito);
        if (elegida == null) {
            decir(mensajeLeySeca, escrito.isBlank() ? "Elige la fecha del día de ley seca." : FECHA_INVALIDA, true);
            fecha.corregir();
            return;
        }
        intentarEn(mensajeLeySeca, () -> {
            Contenedor.tienda().agregarLeySeca(elegida, motivo.getText());
            dias.getItems().setAll(Contenedor.tienda().diasLeySeca());
            fecha.limpiar();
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
                // Si otro jefe lo cambió o ya lo quitó, se recarga la lista; el aviso dice si de verdad quedó al día
                String aviso = mensajeLeySeca.getText();
                try {
                    dias.getItems().setAll(Contenedor.tienda().diasLeySeca());
                    decir(mensajeLeySeca, aviso + " La lista ya muestra lo vigente.", true);
                } catch (RuntimeException e) {
                    decir(mensajeLeySeca, aviso + " Además no se pudo recargar la lista: sal de Configuración y vuelve "
                            + "a entrar para verla al día.", true);
                }
            }
        });
    }
}
