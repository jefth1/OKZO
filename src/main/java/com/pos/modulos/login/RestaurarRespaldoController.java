package com.pos.modulos.login;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.app.PuestaEnMarcha;
import com.pos.app.Vista;
import com.pos.core.service.Permisos;
import com.pos.core.service.RespaldoService;
import com.pos.core.service.RespaldoService.Respaldo;
import com.pos.core.service.RestauracionService;
import com.pos.core.service.RestauracionService.Preparada;
import com.pos.core.service.RestauracionService.Resumen;
import com.pos.core.service.ValidacionException;
import com.pos.core.session.Sesion;
import com.pos.core.tema.Apariencia;
import com.pos.core.tema.EscenaOcaso;
import com.pos.core.util.Controles;
import com.pos.modulos.comun.Archivos;
import com.pos.modulos.comun.SegundoPlano;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;

/**
 * Restaurar un respaldo (1.0.1 · G1c): elegir el archivo, revisar lo que se va a restaurar y confirmar. Al confirmar,
 * la copia queda pendiente y OKZO se cierra; se instala al abrir de nuevo. Las reglas (otra tienda, folios, quién
 * confirma) las aplica {@link RestauracionService}.
 */
public class RestaurarRespaldoController {

    /** Desde dónde se llegó: decide quién confirma y a dónde vuelve «Volver». */
    public enum Entrada {
        /** Jefe en sesión (Configuración): confirma con su contraseña. */
        CONFIGURACION,
        /** Configuración inicial de una computadora nueva: confirma un jefe de la copia. */
        INICIAL,
        /** Recuperación (base dañada o faltante): confirma un jefe de la copia. */
        RECUPERACION
    }

    private static Entrada entrada = Entrada.RECUPERACION;

    /** Abre la pantalla desde la configuración inicial o la recuperación. */
    public static void abrir(Entrada desde) {
        usarEntrada(desde);
        Navegador.mostrar(Vista.RESTAURAR_RESPALDO);
    }

    /**
     * Abre la pantalla desde el panel del jefe (Configuración): el panel queda en espera y «Volver» regresa a él tal
     * como estaba, con el foco en {@code origen}.
     */
    public static void abrirDesdePanel(Node origen) {
        usarEntrada(Entrada.CONFIGURACION);
        Navegador.abrirSobrePanel(Vista.RESTAURAR_RESPALDO, origen);
    }

    /** Fija la entrada sin navegar (la pantalla la lee al cargarse; lo usan las capturas de prueba). */
    public static void usarEntrada(Entrada desde) {
        entrada = desde;
    }

    private static final DateTimeFormatter FECHA_BITACORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter FECHA_LEGIBLE =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy, HH:mm", Locale.forLanguageTag("es-MX"));
    /** En la lista van los segundos: puede haber varios respaldos en el mismo minuto. */
    private static final DateTimeFormatter FECHA_LISTA =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy, HH:mm:ss", Locale.forLanguageTag("es-MX"));
    /** Número que distingue respaldos del mismo segundo: {@code okzo-respaldo-<fecha>-<n>-<tipo>.db}. */
    private static final Pattern NUMERO_DE_COPIA = Pattern.compile("^okzo-respaldo-[0-9_-]{19}-(\\d+)-[a-z-]+\\.db$");

    @FXML private EscenaOcaso escena;
    @FXML private ScrollPane desplazamiento;
    @FXML private Label explicacion;
    @FXML private VBox pasoEleccion;
    @FXML private ListView<Respaldo> lista;
    @FXML private Button usarElegido;
    @FXML private Button buscarArchivo;
    @FXML private Label mensajeEleccion;
    @FXML private VBox pasoConfirmacion;
    @FXML private Label resumenArchivo;
    @FXML private Label resumenTienda;
    @FXML private Label resumenMovimiento;
    @FXML private Label resumenFolio;
    @FXML private Label resumenTurno;
    @FXML private VBox confirmarTienda;
    @FXML private Label etiquetaTienda;
    @FXML private TextField nombreTienda;
    @FXML private Label etiquetaJefe;
    @FXML private TextField nombreJefe;
    @FXML private PasswordField contrasena;
    @FXML private Label mensajeConfirmacion;
    @FXML private Button restaurar;
    @FXML private Button otroRespaldo;
    @FXML private VBox pasoListo;
    @FXML private Button cerrarOkzo;
    @FXML private Button volver;

    private RestauracionService servicio;
    private Path carpetaRespaldos;
    /** Copia preparada sin confirmar (se descarta al volver o elegir otra). */
    private Preparada preparada;
    /** Hay un trabajo en segundo plano: no se acepta otro (botones, Enter ni doble clic). */
    private boolean trabajando;

    @FXML
    private void initialize() {
        // El paisaje va con los colores de la pantalla: los del jefe en sesión o, sin sesión, los de la tienda
        Apariencia apariencia = entrada == Entrada.CONFIGURACION ? Sesion.apariencia() : Apariencia.PREDETERMINADA;
        escena.setEstacion(apariencia.estacion());
        escena.setModo(apariencia.modo());
        boolean conBase = entrada != Entrada.RECUPERACION;
        servicio = conBase ? Contenedor.restauracion() : RestauracionService.sinBase(PuestaEnMarcha.rutaBase());
        carpetaRespaldos = conBase ? Contenedor.respaldos().carpeta() : PuestaEnMarcha.carpetaRespaldos();
        explicacion.setText(switch (entrada) {
            case CONFIGURACION -> "Vuelve la tienda al momento de un respaldo. Antes, OKZO guarda una copia de los "
                    + "datos actuales. Hay que haber hecho el corte de caja.";
            case INICIAL -> "¿Ya usabas OKZO en otra computadora? Elige el respaldo que trajiste (por ejemplo, de una "
                    + "memoria USB) y entra con un jefe de esa tienda.";
            case RECUPERACION -> "Elige un respaldo para volver a abrir la tienda. Confirma un jefe de ese respaldo. "
                    + "Si hay datos en esta computadora, OKZO los guardará aparte.";
        });
        boolean jefeEnSesion = entrada == Entrada.CONFIGURACION;
        nombreJefe.setVisible(!jefeEnSesion);
        nombreJefe.setManaged(!jefeEnSesion);
        etiquetaJefe.setText(jefeEnSesion ? "Confirma con tu contraseña de jefe."
                : "Confirma con el nombre y la contraseña de un jefe de ese respaldo.");
        contrasena.setPromptText(jefeEnSesion ? "Tu contraseña" : "Contraseña de ese jefe");

        lista.setPlaceholder(new Label("No hay respaldos en la carpeta de OKZO. Usa «Buscar otro archivo…»."));
        lista.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(Respaldo r, boolean vacio) {
                super.updateItem(r, vacio);
                setText(vacio || r == null ? null : rotulo(r));
            }
        });
        cargarLista();
        lista.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                usarElegido();
            }
        });
        lista.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
                usarElegido();
            }
        });
        nombreJefe.setOnAction(e -> contrasena.requestFocus());
        contrasena.setOnAction(e -> restaurar());
        nombreTienda.setOnAction(e -> (nombreJefe.isVisible() ? nombreJefe : contrasena).requestFocus());
        Platform.runLater(this::enfocarLista);
    }

    private void enfocarLista() {
        Controles.enfocar(desplazamiento, lista.getItems().isEmpty() ? buscarArchivo : lista);
    }

    /**
     * Carga los respaldos de OKZO. Sin ninguno, «Usar el elegido» no sirve: se oculta y «Buscar otro archivo…» pasa a
     * ser la acción principal.
     */
    private void cargarLista() {
        lista.getItems().setAll(RespaldoService.disponibles(carpetaRespaldos));
        lista.getSelectionModel().selectFirst();
        boolean vacia = lista.getItems().isEmpty();
        usarElegido.setVisible(!vacia);
        usarElegido.setManaged(!vacia);
        buscarArchivo.getStyleClass().remove("primario");
        if (vacia) {
            buscarArchivo.getStyleClass().add("primario");
        }
    }

    /** «6 de diciembre de 2026, 22:57:03 · después de un corte», con «(copia 2)» si hubo otro en el mismo segundo. */
    static String rotulo(Respaldo r) {
        Matcher m = NUMERO_DE_COPIA.matcher(r.archivo().getFileName().toString());
        return r.fecha().format(FECHA_LISTA) + " · " + tipo(r.tipo()) + (m.matches() ? " (copia " + m.group(1) + ")" : "");
    }

    static String tipo(RespaldoService.Tipo tipo) {
        return switch (tipo) {
            case CORTE -> "después de un corte";
            case MANUAL -> "manual";
            case ANTES_DE_ACTUALIZAR -> "antes de actualizar OKZO";
            case ANTES_DE_RESTAURAR -> "antes de restaurar otro respaldo";
        };
    }

    // ---------- Paso 1 ----------

    @FXML
    private void usarElegido() {
        if (trabajando) {
            return;
        }
        Respaldo elegido = lista.getSelectionModel().getSelectedItem();
        if (elegido == null) {
            Controles.mostrarMensaje(mensajeEleccion, "Elige un respaldo de la lista o busca otro archivo.");
            return;
        }
        preparar(elegido.archivo());
    }

    @FXML
    private void buscarArchivo() {
        if (trabajando) {
            return;
        }
        Path archivo = Archivos.abrirRespaldo(buscarArchivo, "Elige el respaldo de OKZO", carpetaRespaldos);
        if (archivo != null) {
            preparar(archivo);
        }
    }

    private void preparar(Path archivo) {
        ocupado(true);
        Controles.mostrarMensaje(mensajeEleccion, null);
        SegundoPlano.ejecutar(() -> servicio.preparar(archivo), p -> {
            ocupado(false);
            mostrarConfirmacion(p);
        }, e -> {
            ocupado(false);
            Controles.mostrarMensaje(mensajeEleccion, textoDeError(e));
        });
    }

    // ---------- Paso 2 ----------

    private void mostrarConfirmacion(Preparada p) {
        preparada = p;
        Resumen r = p.resumen();
        resumenArchivo.setText("Archivo: " + p.archivo());
        resumenTienda.setText("Tienda: «" + r.tienda() + "»");
        resumenMovimiento.setText("Último movimiento: " + fecha(r.ultimoMovimiento()));
        resumenFolio.setText(r.ultimoFolio() == 0 ? "Último folio: sin ventas" : "Último folio: " + r.ultimoFolio());
        resumenTurno.setText(r.turnoAbierto() ? "Tenía un turno abierto: seguirá abierto al restaurar."
                : "Sin turno abierto.");
        confirmarTienda.setVisible(r.sinIdentificador());
        confirmarTienda.setManaged(r.sinIdentificador());
        if (r.sinIdentificador()) {
            etiquetaTienda.setText(RestauracionService.textoConfirmarTienda(r.tienda(),
                    entrada == Entrada.CONFIGURACION ? servicio.tiendaActual() : java.util.Optional.empty()));
        }
        nombreTienda.clear();
        nombreJefe.clear();
        contrasena.clear();
        Controles.mostrarMensaje(mensajeConfirmacion, null);
        mostrarPaso(pasoConfirmacion);
        Node primero = r.sinIdentificador() ? nombreTienda : nombreJefe.isVisible() ? nombreJefe : contrasena;
        Platform.runLater(() -> {
            primero.requestFocus();
            Controles.desplazarHasta(desplazamiento, pasoConfirmacion);
        });
    }

    @FXML
    private void restaurar() {
        Preparada p = preparada;
        if (p == null || trabajando) {
            return;
        }
        String tienda = nombreTienda.getText();
        String secreto = contrasena.getText();
        String jefe = nombreJefe.getText();
        contrasena.clear(); // la contraseña no se queda en pantalla mientras se trabaja
        ocupado(true);
        restaurar.setText("Restaurando…");
        Controles.mostrarMensaje(mensajeConfirmacion, null);
        Supplier<Boolean> trabajo;
        if (entrada == Entrada.CONFIGURACION) {
            String sesion = Sesion.id();
            trabajo = () -> Permisos.enSesion(sesion, () -> {
                servicio.confirmarComoJefe(p, secreto, tienda);
                return true;
            });
        } else {
            trabajo = () -> {
                servicio.confirmarConJefeDeLaCopia(p, jefe, secreto, tienda);
                return true;
            };
        }
        SegundoPlano.ejecutar(trabajo, hecho -> {
            preparada = null; // ya quedó pendiente: no se descarta
            ocupado(false);
            restaurar.setText("Restaurar y cerrar OKZO");
            mostrarPaso(pasoListo);
            volver.setVisible(false);
            volver.setManaged(false);
            Platform.runLater(cerrarOkzo::requestFocus);
        }, e -> {
            ocupado(false);
            restaurar.setText("Restaurar y cerrar OKZO");
            if (!p.sigueDisponible()) {
                // Falló al dejarla lista: la copia se descartó y hay que elegir el respaldo otra vez
                preparada = null;
                cargarLista();
                mostrarPaso(pasoEleccion);
                Controles.mostrarMensaje(mensajeEleccion, textoDeError(e));
                Platform.runLater(this::enfocarLista);
                return;
            }
            Controles.mostrarMensaje(mensajeConfirmacion, textoDeError(e));
            contrasena.requestFocus();
        });
    }

    @FXML
    private void otroRespaldo() {
        if (trabajando) {
            return;
        }
        RestauracionService.descartar(preparada);
        preparada = null;
        mostrarPaso(pasoEleccion);
        Platform.runLater(this::enfocarLista);
    }

    // ---------- Paso 3 y salida ----------

    @FXML
    private void cerrarOkzo() {
        Platform.exit();
    }

    @FXML
    private void volver() {
        if (trabajando) {
            return;
        }
        RestauracionService.descartar(preparada);
        preparada = null;
        switch (entrada) {
            case CONFIGURACION -> Navegador.volverAlPanel();
            case INICIAL -> Navegador.mostrar(Vista.CONFIGURACION_INICIAL);
            case RECUPERACION -> Navegador.mostrar(Vista.RECUPERACION);
        }
    }

    // ---------- Apoyo ----------

    private void mostrarPaso(VBox paso) {
        for (VBox v : new VBox[] {pasoEleccion, pasoConfirmacion, pasoListo}) {
            v.setVisible(v == paso);
            v.setManaged(v == paso);
        }
    }

    private void ocupado(boolean si) {
        trabajando = si;
        for (Button b : new Button[] {usarElegido, buscarArchivo, restaurar, otroRespaldo, volver}) {
            b.setDisable(si);
        }
        for (Node n : new Node[] {lista, nombreTienda, nombreJefe, contrasena}) {
            n.setDisable(si);
        }
    }

    private static String fecha(String deBitacora) {
        if (deBitacora == null) {
            return "sin registros";
        }
        try {
            return LocalDateTime.parse(deBitacora, FECHA_BITACORA).format(FECHA_LEGIBLE);
        } catch (DateTimeParseException e) {
            return deBitacora;
        }
    }

    private static String textoDeError(RuntimeException e) {
        if (e instanceof ValidacionException || e instanceof RespaldoService.RespaldoFallidoException) {
            return e.getMessage();
        }
        e.printStackTrace();
        return "No se pudo completar. Inténtalo otra vez; si sigue, pide ayuda a quien instaló OKZO.";
    }
}
