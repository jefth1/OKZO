package com.pos.modulos.trabajador;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.core.model.Caja.Renglon;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Caja.VentaCobrada;
import com.pos.core.model.Caja.VentaPausada;
import com.pos.core.model.Articulo;
import com.pos.core.model.Finanzas.TipoDinero;
import com.pos.core.model.Permiso;
import com.pos.core.model.Unidad;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.service.Ticket;
import com.pos.core.service.TurnoService;
import com.pos.core.service.ValidacionException;
import com.pos.core.session.Sesion;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.Seccion;
import com.pos.modulos.comun.Desglose;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.trabajador.dialogos.AperturaDialogo;
import com.pos.modulos.trabajador.dialogos.ArticuloComunDialogo;
import com.pos.modulos.trabajador.dialogos.AutorizacionDialogo;
import com.pos.modulos.trabajador.dialogos.BusquedaDialogo;
import com.pos.modulos.trabajador.dialogos.CobroDialogo;
import com.pos.modulos.trabajador.dialogos.CorteDialogo;
import com.pos.modulos.trabajador.dialogos.CuentasDialogo;
import com.pos.modulos.trabajador.dialogos.DineroDialogo;
import com.pos.modulos.trabajador.dialogos.NotaDialogo;
import com.pos.modulos.trabajador.dialogos.PausadasDialogo;
import com.pos.modulos.trabajador.dialogos.VentaSinProductosDialogo;
import com.pos.modulos.trabajador.dialogos.VentasDelDiaDialogo;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Impresion;
import com.pos.core.service.VentaService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import com.pos.modulos.comun.SegundoPlano;
import java.util.function.Function;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.css.PseudoClass;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TableRow;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.util.Duration;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;

/**
 * Pantalla de Caja. Solo coordina: toda regla de negocio vive en los servicios
 * ({@code VentaService}, {@code TurnoService}, {@code DevolucionService}).
 *
 * <p>Los botones y las teclas son los de «Abarrotes Punto de Venta» (contexto/01-proyecto.md): F1 a F4 cambian de módulo;
 * Ins varios, Ctrl+P artículo común, F10 buscar, F11 mayoreo, F7 entradas, F8 salidas, Supr borrar; F5 cambiar de ticket,
 * F6 pendiente, F12 cobrar. Además, F9 ventas del día y + / − la cantidad. Tras cada acción el foco vuelve al código.
 */
public class CajaController {

    @FXML private BorderPane raiz;
    @FXML private StackPane capas;
    @FXML private TextField campoCodigo;
    @FXML private Label mensaje;
    @FXML private TableView<Renglon> tabla;
    @FXML private HBox lugarDeMas;
    @FXML private Button botonAgregar;
    @FXML private FlowPane teclasVenta;
    @FXML private Button botonBorrar;
    @FXML private Button botonPendiente;
    @FXML private Button botonEliminar;
    @FXML private HBox filaUltima;
    @FXML private Label total;
    @FXML private Label cuantos;
    @FXML private Label articulos;
    @FXML private FlowPane pestanas;
    @FXML private Button botonClientes;
    @FXML private Button botonProductos;
    @FXML private Button botonInventario;
    @FXML private Button botonProveedores;
    @FXML private Button botonConfiguracion;
    @FXML private Button botonComun;
    @FXML private Button botonMayoreo;
    @FXML private Button botonEntradas;
    @FXML private Button botonSalidas;
    @FXML private Button botonCambiar;
    @FXML private Button botonReimprimir;
    @FXML private Label ultimoTotal;
    @FXML private Label ultimoPago;
    @FXML private Label ultimoCambio;
    @FXML private Label fechaHora;
    @FXML private HBox pistas;
    @FXML private ScrollPane desplazable;
    @FXML private Label aviso;
    @FXML private HBox avisoRespaldo;
    @FXML private Label respaldoFallido;
    @FXML private Button reintentarRespaldo;

    private final Ticket ticket = new Ticket();
    private static final String NO_SE_ACTUALIZO = "No se pudo actualizar la caja. La venta en pantalla sigue igual.";
    private static final String FALLO_TECNICO = "No se pudo completar por un problema técnico. "
            + "Revisa la venta en pantalla y vuelve a intentarlo.";

    @FXML
    private void initialize() {
        prepararTabla();
        campoCodigo.setOnAction(e -> escanear());
        pausa.setOnFinished(e -> alPausar());
        masOpciones = new Desglose("CAJA", "Más opciones", "Menos opciones");
        masOpciones.setFocusTraversable(false);
        lugarDeMas.getChildren().add(masOpciones);
        mostrarUltima(null);
        masOpciones.selectedProperty().addListener((o, antes, ahora) -> {
            mostrarBotones();
            refrescar();
            enfocarEscaneo();
        });
        mostrarBotones();
        campoCodigo.textProperty().addListener((o, antes, ahora) -> ver(botonAgregar, !ahora.isBlank()));
        ver(botonAgregar, false);
        aviso.textProperty().addListener((o, antes, ahora) -> ver(aviso, !ahora.isEmpty()));
        raiz.addEventFilter(KeyEvent.KEY_PRESSED, this::atajo);
        raiz.addEventFilter(KeyEvent.KEY_TYPED, this::alTeclear);
        // Antes de que un clic haga lo suyo (cobrar, elegir otro renglón), queda puesta la cantidad que se tecleó; si
        // falta el peso de lo que se acaba de escanear, primero se pide
        raiz.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (!terminarCantidad()) {
                e.consume();
            }
        });
        andarReloj();
        raiz.heightProperty().addListener((o, a, b) -> acomodarAlto());
        articulos.fontProperty().addListener((o, a, b) -> acomodarAlto());
        // Al cerrar sesión, la venta en curso se pausa para el siguiente cajero
        Navegador.alSalir(this::alSalir);
        // Un corte que se quedó sin respaldo se ve en cualquier Caja (también la del siguiente cajero)
        Contenedor.respaldos().alTerminarTrasCorte(() -> Platform.runLater(this::actualizarAvisoRespaldo));
        actualizarAvisoRespaldo();
        intentar(() -> {
            int recuperadas = Contenedor.ventas().recuperarReanudadas(ticket);
            if (recuperadas > 0) {
                aviso.setText(recuperadas + (recuperadas == 1 ? " venta volvió" : " ventas volvieron")
                        + " a los tickets pendientes (F5).");
            }
        });
        refrescar();
        if (Contenedor.turnos().abierto().isEmpty()) {
            Platform.runLater(this::abrirCaja);
        } else {
            enfocarEscaneo();
        }
        // La caja del jefe queda en espera mientras él está en su panel: al volver, sigue igual y al día
        raiz.getProperties().put(Navegador.AL_VOLVER, (Runnable) () -> {
            try {
                refrescar();
                mostrarBotones(); // el jefe pudo elegir la impresora o cambiar permisos en su panel
                actualizarAvisoRespaldo();
            } catch (RuntimeException e) {
                e.printStackTrace(); // el ticket en pantalla sigue igual; solo no se actualizó lo de alrededor
                if (!mensaje.isVisible()) { // p. ej. el aviso de que no se pudo salir: ese explica qué hacer
                    Controles.mostrarMensaje(mensaje, NO_SE_ACTUALIZO);
                }
            }
            if (capas.getChildren().size() == 1) {
                enfocarEscaneo();
            } else {
                Dialogo.activo(capas).ifPresent(Dialogo::reenfocar); // p. ej. la apertura que quedó pendiente
            }
        });
    }

    private static void ver(javafx.scene.Node nodo, boolean visible) {
        nodo.setVisible(visible);
        nodo.setManaged(visible);
    }

    /** Los botones que le tocan a quien atiende; reimprimir, solo si hay impresora elegida. */
    private void mostrarBotones() {
        boolean jefe = Sesion.usuario().esJefe();
        var permisos = Contenedor.permisos().deLaSesion();
        ver(botonClientes, permisos.contains(Permiso.FIADO));
        ver(botonProductos, permisos.contains(Permiso.VER_INVENTARIO));
        ver(botonInventario, permisos.contains(Permiso.VER_INVENTARIO));
        boolean todo = masOpciones.estaAbierto();
        // El jefe los tiene en su panel; un cajero con permiso de productos, también en el suyo
        ver(botonProveedores, !jefe && permisos.contains(Permiso.PROVEEDORES)
                && (todo || !permisos.contains(Permiso.VER_INVENTARIO)));
        ver(botonConfiguracion, jefe && todo);
        ver(botonComun, permisos.contains(Permiso.PRECIO_LIBRE));
        ver(botonMayoreo, permisos.contains(Permiso.PRECIO_LIBRE));
        ver(botonEntradas, permisos.contains(Permiso.MOVER_DINERO));
        ver(botonSalidas, permisos.contains(Permiso.MOVER_DINERO));
        ver(botonReimprimir, Impresion.hayImpresora());
        ver(teclasVenta, todo);
        ver(filaUltima, todo);
        ver(botonCambiar, todo);
        ver(botonEliminar, todo);
        codigo.setVisible(todo);
        existencia.setVisible(todo && permisos.contains(Permiso.VER_INVENTARIO));
        acomodarAlto();
    }

    /** Despliega lo que se usa de vez en cuando, acomodado como en Abarrotes Punto de Venta. */
    private Desglose masOpciones;

    private static final PseudoClass COMPACTA = PseudoClass.getPseudoClass("compacta");
    /** Alto en letras desde el que la pantalla cabe completa y holgada. */
    private static final double ALTO_HOLGADO = 46;

    /** Monitor chico o letra grande: los botones se aprietan y se van las pistas, para que se vea lo que se cobra. */
    private void acomodarAlto() {
        boolean compacta = raiz.getHeight() > 0 && raiz.getHeight() < ALTO_HOLGADO * articulos.getFont().getSize();
        raiz.pseudoClassStateChanged(COMPACTA, compacta);
        ver(pistas, !compacta && masOpciones.estaAbierto());
    }

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("d 'de' MMMM, h:mm a",
            Locale.forLanguageTag("es-MX"));

    /** La hora de abajo; se detiene mientras la caja no está en pantalla. */
    private void andarReloj() {
        Runnable poner = () -> fechaHora.setText(LocalDateTime.now(Contenedor.reloj()).format(FECHA_HORA));
        poner.run();
        Timeline cada = new Timeline(new KeyFrame(Duration.seconds(5), e -> poner.run()));
        cada.setCycleCount(Animation.INDEFINITE);
        raiz.sceneProperty().addListener((o, antes, ahora) -> {
            if (ahora == null) {
                cada.stop();
            } else {
                poner.run();
                cada.play();
            }
        });
    }

    // ---------- Tabla ----------

    private void prepararTabla() {
        tabla.setPlaceholder(sinProductos());
        tabla.getSelectionModel().selectedIndexProperty().addListener((o, antes, ahora) -> pintarCantidad());
        // Elegir un renglón con el ratón no se queda con el teclado: lo que se escanee o teclee sigue su camino
        tabla.addEventFilter(MouseEvent.MOUSE_RELEASED, e -> enfocarEscaneo());
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setFocusTraversable(false);
        codigo = columna("Código de Barras", r -> dato(r).codigo(), false);
        codigo.setPrefWidth(150);
        TableColumn<Renglon, String> producto = columna("Producto", Renglon::nombre, false);
        // La marca "Alcohol" va aparte, con el color de acento del tema
        producto.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String nombre, boolean vacio) {
                super.updateItem(nombre, vacio);
                Renglon r = vacio || getTableRow() == null ? null : getTableRow().getItem();
                if (r == null) {
                    setGraphic(null);
                    return;
                }
                Label etiqueta = new Label(r.nombre());
                HBox fila = new HBox(etiqueta);
                fila.getStyleClass().add("fila");
                fila.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                if (r.esAlcohol()) {
                    Label alcohol = new Label("Alcohol");
                    alcohol.getStyleClass().add("etiqueta-alcohol");
                    fila.getChildren().add(alcohol);
                }
                setGraphic(fila);
            }
        });
        producto.setPrefWidth(320);
        TableColumn<Renglon, String> importe = columna("Importe", r -> Dinero.formato(r.importeCentavos()), true);
        importe.getStyleClass().add("importe");
        existencia = columna("Existencia", r -> dato(r).existencia(), true);
        tabla.getColumns().add(codigo);
        tabla.getColumns().add(producto);
        tabla.getColumns().add(columna("Precio", r -> Dinero.formato(r.precioUnitarioCentavos())
                + (r.unidad() == Unidad.KG ? " /kg" : ""), true));
        TableColumn<Renglon, String> cantidad = columna("Cant.", r -> r.unidad().formato(r.cantidad()), true);
        cantidad.setCellFactory(c -> new CeldaCantidad());
        tabla.getColumns().add(cantidad);
        tabla.getColumns().add(importe);
        tabla.getColumns().add(existencia);
        // Doble clic en un renglón: escribir ahí mismo otra cantidad o el peso
        tabla.setRowFactory(t -> {
            TableRow<Renglon> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && !fila.isEmpty()) {
                    capturar();
                }
            });
            return fila;
        });
    }

    private TableColumn<Renglon, String> codigo;
    private TableColumn<Renglon, String> existencia;
    /** Código y existencia de cada renglón en pantalla, en su orden. */
    private List<VentaService.DatosRenglon> datos = List.of();

    private VentaService.DatosRenglon dato(Renglon r) {
        // Por identidad: dos renglones pueden ser iguales (el mismo producto a granel pesado dos veces)
        List<Renglon> renglones = tabla.getItems();
        for (int i = 0; i < renglones.size() && i < datos.size(); i++) {
            if (renglones.get(i) == r) {
                return datos.get(i);
            }
        }
        return SIN_DATOS;
    }

    private static final VentaService.DatosRenglon SIN_DATOS = new VentaService.DatosRenglon("", "");

    private static TableColumn<Renglon, String> columna(String titulo, Function<Renglon, String> valor,
                                                        boolean numero) {
        TableColumn<Renglon, String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(d -> new SimpleStringProperty(valor.apply(d.getValue())));
        c.setSortable(false);
        if (numero) {
            c.getStyleClass().add("numero");
        }
        return c;
    }

    /** En pantalla chica con letra grande, el que cede es el nombre: el código, el precio y el importe nunca se cortan. */
    private void cuidarCifras() {
        for (TableColumn<Renglon, ?> c : tabla.getColumns()) {
            if (c == tabla.getColumns().get(1) || !c.isVisible()) {
                continue;
            }
            double ancho = Stream.concat(Stream.of(c.getText()), tabla.getItems().stream()
                    .map(r -> String.valueOf(c.getCellObservableValue(r).getValue()))).mapToDouble(t -> {
                        Text texto = new Text(t);
                        texto.setFont(articulos.getFont());
                        return texto.getLayoutBounds().getWidth();
                    }).max().orElse(0);
            // La cantidad va además dentro de un recuadro, y ahí se teclea
            double aire = "Cant.".equals(c.getText()) ? 4.5 : 2.2;
            c.setMinWidth(Math.max(10, Math.ceil(ancho) + aire * articulos.getFont().getSize()));
        }
    }

    /** Vuelve a pintar el ticket (en memoria), sus datos del catálogo y las pestañas; no lanza. */
    private void refrescar() {
        int seleccion = tabla.getSelectionModel().getSelectedIndex();
        // Lo que se lee de la base es de adorno: si falla (incluso por un problema técnico), el ticket se pinta igual y
        // refrescar no lanza. Así quien lo llama tras agregar un producto termina su trabajo (p. ej. vaciar el código
        // escaneado) y nadie lo vuelve a escanear creyendo que no entró
        List<VentaPausada> pendientes = List.of();
        try {
            datos = Contenedor.ventas().datosDe(ticket);
            pendientes = Contenedor.turnos().abierto().isPresent() ? Contenedor.ventas().pausadas() : List.of();
        } catch (ValidacionException e) {
            datos = List.of();
        } catch (RuntimeException e) {
            e.printStackTrace();
            datos = List.of();
        }
        tabla.getItems().setAll(ticket.renglones());
        if (pesando != null) {
            tabla.getItems().add(pesando.renglon()); // aún no está en el ticket: falta su peso
            seleccion = tabla.getItems().size() - 1;
        }
        if (seleccion >= 0 && seleccion < tabla.getItems().size()) {
            tabla.getSelectionModel().select(seleccion);
        }
        cuidarCifras();
        total.setText(Dinero.formato(ticket.totalCentavos()));
        // Un six cuenta como uno, y cada renglón a granel también
        long cuenta = ticket.piezas() + ticket.renglonesGranel();
        cuantos.setText(Long.toString(cuenta));
        articulos.setText(cuenta == 1 ? "producto" : "productos");
        ver(botonPendiente, !ticket.vacio() || masOpciones.estaAbierto());
        ver(botonBorrar, !ticket.vacio() && !masOpciones.estaAbierto()); // desplegado va con las demás teclas
        pintarPestanas(pendientes);
        pintarCantidad();
        if (!ticket.vacio()) {
            // Si aun así no cabe todo, se queda a la vista la lista (el código se sigue escaneando aunque no se vea)
            Platform.runLater(() -> desplazable.setVvalue(desplazable.getVmax()));
        }
    }

    // ---------- Tickets pendientes ----------

    /** Cómo se llama el ticket en pantalla: su nota («Señora del 5») o «Ticket 2». */
    private String nombreTicket = "Ticket 1";

    /** Una pestaña por ticket pendiente y al final la del que está en pantalla. */
    private void pintarPestanas(List<VentaPausada> pendientes) {
        nombreTicket = ticket.nota().isBlank() ? siguienteNombre(pendientes) : ticket.nota();
        pestanas.getChildren().clear();
        for (VentaPausada v : pendientes) {
            Button b = pestana(v.nota().isBlank() ? "Sin nombre" : v.nota());
            b.setTooltip(new Tooltip(Dinero.formato(v.totalCentavos())));
            b.setOnAction(e -> cambiarA(v.id()));
            pestanas.getChildren().add(b);
        }
        Button actual = pestana(nombreTicket);
        actual.getStyleClass().add("pestana-actual");
        actual.setOnAction(e -> enfocarEscaneo());
        pestanas.getChildren().add(actual);
        ver(pestanas, !pendientes.isEmpty() || masOpciones.estaAbierto()); // con un solo ticket no hay de dónde elegir
        botonCambiar.setText(pendientes.isEmpty() ? "F5 - Cambiar" : "F5 - Cambiar (" + pendientes.size() + ")");
    }

    private static Button pestana(String nombre) {
        Button b = new Button(corto(nombre));
        b.getStyleClass().add("pestana-ticket");
        b.setFocusTraversable(false); // con el teclado, F5
        return b;
    }

    private static String corto(String nombre) {
        return nombre.length() <= 24 ? nombre : nombre.substring(0, 23).trim() + "…";
    }

    /** El primer «Ticket n» que no esté usando un pendiente: así un ticket no cambia de nombre al cobrar otro. */
    static String siguienteNombre(List<VentaPausada> pendientes) {
        for (int n = 1; ; n++) {
            String nombre = "Ticket " + n;
            if (pendientes.stream().noneMatch(v -> nombre.equals(v.nota()))) {
                return nombre;
            }
        }
    }

    private void seleccionar(int indice) {
        tabla.getSelectionModel().select(indice);
        tabla.scrollTo(indice);
    }

    // ---------- Escaneo ----------

    /** «5*7501055341344»: cinco de ese código. */
    private static final Pattern CON_CANTIDAD = Pattern.compile("\\s*([\\d.]{1,8})\\s*\\*\\s*(\\S.*)");

    private void escanear() {
        String codigo = separarCantidad(campoCodigo.getText());
        Matcher veces = CON_CANTIDAD.matcher(codigo);
        intentar(() -> {
            if (veces.matches()) {
                agregarVarios(veces.group(2), veces.group(1));
                campoCodigo.clear();
                return;
            }
            // El código se borra solo si el producto quedó en la lista: ante un rechazo se queda para reintentar
            agregarOPedirPeso(Contenedor.catalogo().porCodigo(codigo), codigo);
        });
        campoCodigo.selectAll(); // si hubo error, el código queda seleccionado para reintentar
    }

    /** Agrega de una vez varias piezas (o los kilos) de un código. */
    private void agregarVarios(String codigo, String cantidad) {
        Articulo a = Contenedor.catalogo().porCodigo(codigo);
        long cuanto;
        try {
            cuanto = a.producto().unidad().leer(cantidad);
        } catch (IllegalArgumentException e) {
            throw new ValidacionException(a.producto().esGranel()
                    ? "«" + a.nombre() + "» va por kilo: escribe el peso, por ejemplo 0.350."
                    : "Escribe cuántas piezas con un número entero.");
        }
        agregarDirecto(a, cuanto);
    }

    /**
     * Pieza: se agrega 1. Granel: queda en la lista esperando su peso, que se teclea ahí mismo.
     *
     * @param codigo lo que se había escrito, para regresarlo si no se pudo agregar
     * @throws ValidacionException si no se puede agregar (quien llama decide cómo avisar)
     */
    private void agregarOPedirPeso(Articulo a, String codigo) {
        if (a.producto().esGranel()) {
            if (ticket.vacio()) {
                Contenedor.turnos().exigirAbierto(); // sin turno no tiene caso pedir el peso
            }
            pesando = new Pesando(a, codigo);
            capturando = true;
            tecleada.setLength(0);
            refrescar();
            seleccionar(tabla.getItems().size() - 1);
            aviso.setText("¿Cuánto pesa? Teclea los kilos, por ejemplo 0.350, y Enter.");
        } else {
            agregarDirecto(a, Unidad.MIL);
        }
        campoCodigo.clear();
    }

    /** Agrega (puede lanzar ValidacionException), vuelve a pintar y resalta el renglón afectado. */
    private void agregarDirecto(Articulo a, long cantidad) {
        boolean empiezaVenta = ticket.vacio();
        int indice = Contenedor.ventas().agregar(ticket, a, cantidad);
        if (empiezaVenta) {
            aviso.setText(""); // primer renglón de otra venta: el aviso anterior (cambio, devolución) ya no aplica
        }
        refrescar(); // primero la tabla con el renglón nuevo, después la selección (si no, JavaFX la ignora)
        seleccionar(indice);
    }

    // ---------- Acciones (botones y atajos) ----------

    private void atajo(KeyEvent e) {
        if (capas.getChildren().size() > 1) {
            return; // hay un diálogo abierto: él maneja su teclado
        }
        if (atenderTecleada(e)) {
            e.consume();
            return;
        }
        boolean manejado = true;
        switch (e.getCode()) {
            case F1 -> enVentas();
            case F2 -> clientes();
            case F3 -> productos();
            case F4 -> inventario();
            case F5 -> reanudar();
            case F6 -> pausar();
            case F7 -> entradas();
            case F8 -> salidas();
            case F9 -> ventasDelDia();
            case F10 -> buscar();
            case F11 -> mayoreo();
            case F12 -> cobrar();
            case P -> {
                if (e.isShortcutDown()) {
                    comun();
                } else {
                    manejado = false;
                }
            }
            case INSERT -> {
                if (e.isShiftDown() || e.isShortcutDown()) {
                    manejado = false; // copiar y pegar con Ins
                } else {
                    varios();
                }
            }
            // Flechas desde el código: elegir el renglón para +, −, F11 o Supr sin soltar el teclado
            case UP -> moverSeleccion(-1);
            case DOWN -> moverSeleccion(1);
            // Supr quita el renglón elegido solo si no se está escribiendo un código
            case DELETE -> {
                if (campoCodigo.getText().isEmpty()) {
                    quitar();
                } else {
                    manejado = false;
                }
            }
            default -> manejado = false;
        }
        if (manejado) {
            e.consume();
        }
    }

    // ---------- Cantidad del renglón elegido ----------

    /*
     * La cantidad se teclea y se ve cambiar en su renglón, sin abrir ninguna ventana. Tras escanear, el producto queda
     * elegido: un número es su cantidad (o su peso, si va por kilo). Como en el teclado comparte lugar con los códigos, se
     * distinguen así:
     *   - hasta tres dígitos (en kilos, también decimales) y una pausa: la cantidad;
     *   - si ya no cabe como cantidad (cuarto dígito, una letra): es un código, y la cantidad no se toca;
     *   - con Enter: un código si existe uno así («3» puede ser el jitomate); si no, la cantidad;
     *   - un número y enseguida el lector (mucho más rápido que una mano): la cantidad y luego el código.
     * Cuando se está capturando (Ins, doble clic, o acaba de escanearse algo por kilo), todo lo que se teclea es la cantidad.
     */

    /** Con cuánta pausa se da por terminada la cantidad que se teclea. */
    static final Duration PAUSA = Duration.millis(800);
    /** Una mano tarda más que esto entre dos teclas; un lector, menos. */
    private static final long LECTOR_MS = 60;
    private static final Pattern PIEZAS = Pattern.compile("[1-9]\\d{0,2}");
    private static final Pattern KILOS = Pattern.compile("\\d{1,3}(\\.\\d{0,3})?|\\.\\d{0,3}");

    /** Lo que se lleva tecleado y todavía puede ser cantidad o código; vacío si nada. */
    private final StringBuilder tecleada = new StringBuilder();
    /** Cuándo llegó cada letra de lo tecleado, para reconocer al lector. */
    private final List<Long> tiempos = new ArrayList<>();
    private final PauseTransition pausa = new PauseTransition(PAUSA);
    /** Todo lo que se teclee es la cantidad del renglón elegido, hasta Enter o Esc. */
    private boolean capturando;

    /** Lo que se escaneó por kilo y espera su peso: se ve en la lista, pero todavía no está en el ticket. */
    private record Pesando(Articulo articulo, String codigo) {

        Renglon renglon() {
            return new Renglon(articulo.producto().id(), articulo.nombre(), Unidad.KG, articulo.producto().esAlcohol(), 0,
                    articulo.precioCentavos(), null, 1);
        }
    }

    private Pesando pesando;

    /** La última cantidad que se tecleó, por si con Enter resulta que era un código. */
    private record Puesta(int indice, Renglon antes, String digitos) {
    }

    private Puesta puesta;

    /** La cantidad en su renglón; en el elegido va dentro de un recuadro, donde se ve lo que se teclea. */
    private final class CeldaCantidad extends TableCell<Renglon, String> {

        private final Label recuadro = new Label();

        CeldaCantidad() {
            recuadro.getStyleClass().add("cantidad-elegida");
            recuadro.setMinWidth(Region.USE_PREF_SIZE);
        }

        @Override
        protected void updateItem(String cantidad, boolean vacio) {
            super.updateItem(cantidad, vacio);
            Renglon r = vacio || getTableRow() == null ? null : getTableRow().getItem();
            boolean suyo = r != null && getIndex() == tabla.getSelectionModel().getSelectedIndex();
            setText(r == null || suyo ? null : cantidad);
            setGraphic(suyo ? recuadro : null);
            if (suyo) {
                boolean escribiendo = capturando || !tecleada.isEmpty();
                recuadro.setText(!escribiendo ? cantidad
                        : tecleada + "▏" + (r.unidad() == Unidad.KG ? " kg" : ""));
                recuadro.pseudoClassStateChanged(ESCRIBIENDO, escribiendo);
            }
        }
    }

    private static final PseudoClass ESCRIBIENDO = PseudoClass.getPseudoClass("escribiendo");

    private void pintarCantidad() {
        tabla.refresh();
    }

    /** El renglón elegido del ticket, o null si no hay (o si es el que espera su peso). */
    private Renglon elegido() {
        int i = tabla.getSelectionModel().getSelectedIndex();
        return i >= 0 && i < ticket.renglones().size() ? ticket.renglones().get(i) : null;
    }

    /** Lo que siga es la cantidad del renglón elegido (Ins o doble clic). */
    private void capturar() {
        if (pesando == null && elegido() != null) {
            capturando = true;
            tecleada.setLength(0);
            pintarCantidad();
            enfocarEscaneo();
        }
    }

    private void dejarDeCapturar() {
        pausa.stop();
        boolean esperaba = pesando != null;
        capturando = false;
        pesando = null;
        tecleada.setLength(0);
        if (esperaba) {
            aviso.setText("");
            refrescar();
            if (!ticket.vacio()) {
                seleccionar(ticket.renglones().size() - 1);
            }
        }
        pintarCantidad();
    }

    /** ¿Lo que se lleva tecleado puede ser la cantidad de ese renglón? */
    private static boolean cabeComoCantidad(Unidad unidad, String texto) {
        return (unidad == Unidad.PIEZA ? PIEZAS : KILOS).matcher(texto).matches();
    }

    /** Letras que llegan con el código vacío: la cantidad del renglón elegido, o el principio de un código. */
    private void alTeclear(KeyEvent e) {
        String letra = e.getCharacter();
        if (capas.getChildren().size() > 1 || letra.length() != 1 || letra.charAt(0) < ' ' || letra.charAt(0) == 127) {
            return;
        }
        if (capturando) {
            e.consume();
            tecleada.append(letra); // si no es una cantidad, al terminar se dice
            pintarCantidad();
            return;
        }
        if (!campoCodigo.getText().isEmpty()) {
            tiempos.add(System.nanoTime() / 1_000_000); // sigue un código: el campo lo escribe
            return;
        }
        Renglon r = elegido();
        if (tecleada.isEmpty()) {
            tiempos.clear();
            boolean mas = "+".equals(letra);
            if (r != null && (mas || "-".equals(letra))) {
                e.consume();
                sumar(r, mas ? 1 : -1);
                return;
            }
            if (r != null && r.unidad() == Unidad.KG && puesta != null && puesta.digitos().contains(".")
                    && cabeComoCantidad(r.unidad(), puesta.digitos() + letra)) {
                tecleada.append(puesta.digitos()); // «0.3», pausa, «50»: sigue siendo el mismo peso
                puesta.digitos().chars().forEach(x -> tiempos.add(0L));
            }
        }
        if (r == null || tecleada.isEmpty() && !cabeComoCantidad(r.unidad(), letra)) {
            puesta = null;
            tiempos.add(System.nanoTime() / 1_000_000);
            return; // es un código
        }
        e.consume();
        puesta = null;
        tecleada.append(letra);
        tiempos.add(System.nanoTime() / 1_000_000);
        if (cabeComoCantidad(r.unidad(), tecleada.toString())) {
            pausa.playFromStart();
        } else {
            pausa.stop();
            campoCodigo.setText(tecleada.toString());
            tecleada.setLength(0);
            campoCodigo.requestFocus();
            campoCodigo.end();
        }
        pintarCantidad();
    }

    private void alPausar() {
        if (!capturando && leerTecleada() > 0) { // «0.» todavía no dice nada: se espera a que siga
            ponerTecleada();
        }
    }

    /** Teclas que deciden qué era lo tecleado. @return true si ya se atendió */
    private boolean atenderTecleada(KeyEvent e) {
        KeyCode tecla = e.getCode();
        if (tecla.isDigitKey() || tecla.isModifierKey()) {
            return false;
        }
        if (tecla == KeyCode.ENTER && capturando) {
            ponerTecleada();
            return true;
        }
        if (tecla == KeyCode.ENTER && campoCodigo.getText().isEmpty() && (puesta != null || !tecleada.isEmpty())) {
            conEnter();
            return true;
        }
        if (tecla == KeyCode.ESCAPE && capturando || tecla == KeyCode.DELETE && pesando != null) {
            dejarDeCapturar();
            return true;
        }
        if (tecla == KeyCode.BACK_SPACE && !tecleada.isEmpty()) {
            tecleada.setLength(tecleada.length() - 1);
            if (tecleada.isEmpty()) {
                pausa.stop();
            } else if (!capturando) {
                pausa.playFromStart();
            }
            pintarCantidad();
            return true;
        }
        if (tecla == KeyCode.ESCAPE && !tecleada.isEmpty()) {
            pausa.stop();
            tecleada.setLength(0);
            pintarCantidad();
            return true;
        }
        boolean escribe = !e.getText().isEmpty() && e.getText().charAt(0) >= ' ' && e.getText().charAt(0) != 127
                && !e.isShortcutDown();
        if (escribe) {
            return false; // una letra: la atiende alTeclear
        }
        boolean lista = terminarCantidad(); // y la tecla hace lo suyo (F12 cobra ya con esa cantidad)
        puesta = null;
        return !lista;
    }

    /**
     * Antes de hacer otra cosa, queda puesto lo que se tecleó.
     *
     * @return false si no se puede seguir: falta el peso de lo que se escaneó, o lo tecleado no es una cantidad
     */
    private boolean terminarCantidad() {
        if (capas.getChildren().size() > 1) {
            return true;
        }
        if (pesando != null && tecleada.isEmpty()) {
            error("Falta el peso de «" + pesando.articulo().nombre() + "». Tecléalo y Enter, o Esc para no agregarlo.");
            return false;
        }
        if (tecleada.isEmpty()) {
            if (capturando) {
                dejarDeCapturar(); // no escribió nada: se queda como estaba
            }
            return true;
        }
        return ponerTecleada();
    }

    /** Un número y Enter: si hay un producto con ese código, es ese; si no, era la cantidad. */
    private void conEnter() {
        pausa.stop();
        String digitos = puesta != null ? puesta.digitos() : tecleada.toString();
        boolean esCodigo;
        try {
            Contenedor.catalogo().porCodigo(digitos);
            esCodigo = true;
        } catch (ValidacionException noExiste) {
            esCodigo = false;
        }
        if (!esCodigo) {
            ponerTecleada();
            puesta = null;
            return;
        }
        Puesta p = puesta;
        tecleada.setLength(0);
        puesta = null;
        if (p != null && p.indice() < ticket.renglones().size()) {
            // La pausa ya la había puesto como cantidad: se deja como estaba
            intentar(() -> Contenedor.ventas().cambiarCantidad(ticket, p.indice(), p.antes().cantidad()));
        }
        campoCodigo.setText(digitos);
        escanear();
        enfocarEscaneo();
    }

    private Unidad unidadQueSeTeclea() {
        return pesando != null || elegido() == null ? Unidad.KG : elegido().unidad();
    }

    /** Lo tecleado en milésimas, o 0 si no es una cantidad. */
    private long leerTecleada() {
        try {
            return unidadQueSeTeclea().leer(tecleada.toString().replaceAll("\\.$", ""));
        } catch (IllegalArgumentException e) {
            return 0;
        }
    }

    /** Pone como cantidad (o como peso) lo que se tecleó. @return true si quedó, o si no había nada */
    private boolean ponerTecleada() {
        pausa.stop();
        if (tecleada.isEmpty() && pesando == null) {
            dejarDeCapturar();
            return true;
        }
        long milesimas = leerTecleada();
        String digitos = tecleada.toString();
        if (milesimas == 0) {
            error(unidadQueSeTeclea() == Unidad.KG ? "Teclea el peso en kilos, por ejemplo 0.350."
                    : "Teclea la cantidad con un número entero.");
            tecleada.setLength(0);
            pintarCantidad();
            return false;
        }
        if (pesando != null) {
            return ponerPeso(milesimas);
        }
        Renglon antes = elegido();
        int i = tabla.getSelectionModel().getSelectedIndex();
        capturando = false;
        tecleada.setLength(0);
        boolean bien = ponerCantidad(milesimas);
        puesta = bien && antes != null ? new Puesta(i, antes, digitos) : null;
        return bien;
    }

    /** Lo que se escaneó por kilo ya tiene su peso: entra al ticket. */
    private boolean ponerPeso(long gramos) {
        Pesando p = pesando;
        boolean habiaVenta = !ticket.vacio();
        pesando = null; // al volver a pintar ya sale como renglón del ticket
        capturando = false;
        tecleada.setLength(0);
        aviso.setText("");
        boolean bien = intentar(() -> agregarDirecto(p.articulo(), gramos));
        if (bien) {
            enfocarEscaneo();
        } else if (capas.getChildren().size() > 1 || habiaVenta && ticket.vacio()) {
            campoCodigo.setText(p.codigo()); // se cerró el turno o la venta ya no es de aquí: el código se conserva
        } else {
            pesando = p; // el peso no se aceptó: se sigue pidiendo, con el motivo a la vista
            capturando = true;
            refrescar();
            seleccionar(tabla.getItems().size() - 1);
        }
        return bien;
    }

    /** @return true si el renglón elegido quedó con esa cantidad (en milésimas) */
    private boolean ponerCantidad(long milesimas) {
        Renglon r = elegido();
        int i = tabla.getSelectionModel().getSelectedIndex();
        boolean bien = r != null && (r.cantidad() == milesimas
                || intentar(() -> Contenedor.ventas().cambiarCantidad(ticket, i, milesimas)));
        if (r != null && i < ticket.renglones().size()) {
            seleccionar(i);
        }
        pintarCantidad();
        enfocarEscaneo();
        return bien;
    }

    private void sumar(Renglon r, int cuantas) {
        if (r.unidad() == Unidad.KG) {
            capturar(); // el peso no va de uno en uno: se teclea
            return;
        }
        long nueva = r.cantidad() + cuantas * Unidad.MIL;
        if (nueva <= 0) {
            error("Solo queda uno. Para quitarlo usa DEL Borrar Art.");
            return;
        }
        ponerCantidad(nueva);
    }

    /**
     * Si se tecleó la cantidad y sin pausa se escaneó el siguiente producto, llegaron juntos («6» y «7501…»): se le pone
     * la cantidad al renglón elegido y se regresa solo el código.
     */
    private String separarCantidad(String texto) {
        int n = tiempos.size() == texto.length() ? digitosDeCantidad(tiempos) : 0;
        tiempos.clear();
        if (n == 0) {
            return texto;
        }
        campoCodigo.setText(texto.substring(n));
        ponerCantidad(cantidadDe(texto.substring(0, n)));
        return texto.substring(n);
    }

    private static long cantidadDe(String digitos) {
        return Long.parseLong(digitos) * Unidad.MIL;
    }

    /** Cuántos dígitos del principio tecleó una mano antes de que el lector mandara el resto de corrido; 0 si ninguno. */
    static int digitosDeCantidad(List<Long> tiempos) {
        int n = 0;
        for (int i = 1; i < tiempos.size(); i++) {
            if (tiempos.get(i) - tiempos.get(i - 1) >= LECTOR_MS) {
                n = i;
            }
        }
        return n <= 3 && tiempos.size() - n >= 6 ? n : 0;
    }

    // ---------- Módulos ----------

    @FXML
    private void enVentas() {
        enfocarEscaneo(); // ya está en Ventas
    }

    @FXML
    private void productos() {
        irAlPanel(Seccion.PRODUCTOS);
    }

    @FXML
    private void inventario() {
        irAlPanel(Seccion.INVENTARIO);
    }

    @FXML
    private void proveedores() {
        irAlPanel(Seccion.PROVEEDORES);
    }

    @FXML
    private void configuracion() {
        irAlPanel(Seccion.CONFIGURACION);
    }

    @FXML
    private void salir() {
        Navegador.cerrarSesion();
    }

    // ---------- Venta ----------

    @FXML
    private void agregarProducto() {
        escanear();
        enfocarEscaneo();
    }

    /** Ins: la cantidad del renglón elegido, tecleada ahí mismo; lo que siga es cantidad y no un código. */
    @FXML
    private void varios() {
        if (pesando == null && elegido() == null) {
            error("Escanea el producto y después teclea cuántos son. También puedes escribir 5*código.");
            return;
        }
        capturar();
    }

    /** Algo que no está en el catálogo, con su precio. */
    @FXML
    private void comun() {
        if (!botonComun.isVisible()) {
            error("El jefe no te ha dado permiso para vender artículos comunes.");
            return;
        }
        mostrar(new ArticuloComunDialogo((nombre, cantidad, precio) -> {
            boolean empiezaVenta = ticket.vacio();
            int i = Contenedor.ventas().agregarComun(ticket, nombre, cantidad, precio);
            if (empiezaVenta) {
                aviso.setText("");
            }
            refrescar();
            seleccionar(i);
        }), listo -> { });
    }

    /** Le pone al renglón elegido su precio de mayoreo; otra vez, le regresa el normal. */
    @FXML
    private void mayoreo() {
        if (!botonMayoreo.isVisible()) {
            error("El jefe no te ha dado permiso para aplicar el precio de mayoreo.");
            return;
        }
        int i = renglonElegido();
        if (i < 0) {
            return;
        }
        intentar(() -> {
            boolean puesto = Contenedor.ventas().alternarMayoreo(ticket, i);
            Renglon r = ticket.renglones().get(i);
            aviso.setText(r.nombre() + (puesto ? " a precio de mayoreo: " : " a su precio normal: ")
                    + Dinero.formato(r.precioUnitarioCentavos()) + ".");
        });
        enfocarEscaneo();
    }

    @FXML
    private void buscar() {
        mostrar(new BusquedaDialogo(true), a -> intentar(() -> agregarOPedirPeso(a, "")));
    }

    private void moverSeleccion(int paso) {
        if (ticket.vacio()) {
            return;
        }
        int actual = tabla.getSelectionModel().getSelectedIndex();
        int nuevo = actual < 0 ? ticket.renglones().size() - 1 : actual + paso;
        seleccionar(Math.max(0, Math.min(ticket.renglones().size() - 1, nuevo)));
    }

    @FXML
    private void quitar() {
        if (pesando != null) {
            dejarDeCapturar(); // lo último de la lista es lo que espera su peso
            return;
        }
        int i = renglonElegido();
        if (i >= 0) {
            intentar(() -> Contenedor.ventas().quitar(ticket, i));
            refrescar();
            enfocarEscaneo();
        }
    }

    @FXML
    private void pausar() {
        if (!terminarCantidad()) {
            return;
        }
        if (ticket.vacio()) {
            error("No hay productos para dejar pendientes.");
            return;
        }
        String nombre = nombreTicket;
        mostrar(new NotaDialogo(nombre), nota -> intentar(() -> {
            Contenedor.ventas().pausar(ticket, nota.isBlank() ? nombre : nota);
            aviso.setText("Ticket pendiente. Vuelve a él con su pestaña o con F5.");
        }));
    }

    @FXML
    private void reanudar() {
        mostrar(new PausadasDialogo(), this::cambiarA);
    }

    /** Trae a la pantalla un ticket pendiente; el que estaba, si tenía productos, queda pendiente en su lugar. */
    private void cambiarA(long id) {
        if (!terminarCantidad()) {
            return;
        }
        intentar(() -> {
            boolean pausoLaActual = false;
            if (!ticket.vacio()) {
                Contenedor.ventas().pausar(ticket, nombreTicket);
                pausoLaActual = true;
            }
            VentaService.Reanudacion revision;
            try {
                revision = Contenedor.ventas().reanudar(ticket, id);
            } catch (ValidacionException e) {
                if (pausoLaActual) {
                    aviso.setText("Tu venta anterior quedó pendiente (F5).");
                }
                throw e;
            }
            String reanudada = ticket.nota().isBlank() ? "Ticket en pantalla." : "Ticket en pantalla: " + ticket.nota();
            String precios = textoPreciosCambiados(revision.preciosCambiados());
            aviso.setText(precios.isEmpty() || reanudada.endsWith(".") ? reanudada + precios : reanudada + "." + precios);
            if (!revision.noDisponibles().isEmpty()) {
                // Antes de cobrar: se pide quitar lo que ya no se vende (el cobro lo rechazaría)
                ofrecerQuitarLuego(revision.noDisponibles(), revision.preciosCambiados());
            }
        });
        enfocarEscaneo();
    }

    /**
     * El precio queda congelado al agregar: se avisa qué cambió en el catálogo desde la pausa, por si el cajero
     * prefiere quitar el producto y volver a agregarlo con el precio nuevo.
     */
    static String textoPreciosCambiados(List<VentaService.CambioPrecio> cambios) {
        if (cambios.isEmpty()) {
            return "";
        }
        StringBuilder texto = new StringBuilder(cambios.size() == 1
                ? " Cambió el precio en el catálogo: " : " Cambiaron precios en el catálogo: ");
        int mostrados = Math.min(cambios.size(), 3);
        for (int i = 0; i < mostrados; i++) {
            VentaService.CambioPrecio c = cambios.get(i);
            texto.append(i == 0 ? "" : "; ").append(c.nombre()).append(" de ").append(Dinero.formato(c.antesCentavos()))
                    .append(" a ").append(Dinero.formato(c.ahoraCentavos()));
        }
        if (cambios.size() > mostrados) {
            texto.append(" y ").append(cambios.size() - mostrados).append(" más");
        }
        // Agregar primero: el último renglón de una reanudada no se puede quitar. Por pieza, el escaneo suma al renglón
        // que ya tenga el precio nuevo (por eso + deja ahí TODAS las piezas); a granel, cada escaneo pide el peso y
        // abre su propio renglón (por eso se captura solo el peso del renglón anterior)
        boolean porPieza = cambios.stream().anyMatch(c -> !c.granel());
        boolean aGranel = cambios.stream().anyMatch(VentaService.CambioPrecio::granel);
        texto.append(". El ticket conserva el precio con que se agregó. Para cobrar el nuevo");
        if (porPieza) {
            texto.append(aGranel ? ", por pieza" : "").append(": agrégalo otra vez, deja con + en el renglón del precio "
                    + "nuevo todas las piezas (también las del renglón anterior) y después quita el renglón anterior");
        }
        if (aGranel) {
            texto.append(porPieza ? "; a granel" : "").append(": agrégalo otra vez con el peso del renglón anterior y "
                    + "después quita ese renglón");
        }
        return texto.append(".").toString();
    }

    /**
     * Ofrece quitar lo que ya no se vende en cuanto se cierre lo que esté abierto. Se recuerda qué producto había en
     * cada posición: si el ticket cambia antes de que se pregunte, no se quita otro producto por error.
     *
     * @param precios cambios de precio a mantener en el aviso después de quitar (vacío si no vienen de una pausa)
     */
    private void ofrecerQuitarLuego(List<Integer> posiciones, List<VentaService.CambioPrecio> precios) {
        List<Long> productos = posiciones.stream().map(i -> ticket.renglones().get(i).productoId()).toList();
        Long venta = ticket.ventaReanudadaId();
        Platform.runLater(() -> ofrecerQuitar(venta, posiciones, productos, precios));
    }

    /** ¿El ticket sigue siendo la misma venta reanudada, con esos productos en esas posiciones? */
    private boolean mismosRenglones(Long venta, List<Integer> posiciones, List<Long> productos) {
        if (ticket.vacio() || !java.util.Objects.equals(venta, ticket.ventaReanudadaId())) {
            return false;
        }
        for (int k = 0; k < posiciones.size(); k++) {
            int i = posiciones.get(k);
            if (i >= ticket.renglones().size() || ticket.renglones().get(i).productoId() != productos.get(k)) {
                return false;
            }
        }
        return true;
    }

    /** Renglones que ya no se pueden cobrar: se confirma quitarlos; si son todos, se elige pausar o cancelar. */
    private void ofrecerQuitar(Long venta, List<Integer> posiciones, List<Long> productos,
                               List<VentaService.CambioPrecio> precios) {
        if (!mismosRenglones(venta, posiciones, productos)) {
            return; // la venta se resolvió o cambió por otro camino: el cobro rechazará lo que no se vende
        }
        List<String> nombres = posiciones.stream().map(i -> ticket.renglones().get(i).nombre()).toList();
        String lista = String.join(", ", nombres);
        if (posiciones.size() >= ticket.renglones().size()) {
            mostrar(new VentaSinProductosDialogo(lista).alVolver(() -> error(
                    "Esta venta no se puede cobrar: déjala pendiente (F6) o elimínala.")), pausar -> {
                if (pausar) {
                    intentar(() -> {
                        Contenedor.ventas().pausar(ticket, ticket.nota().isBlank() ? "Revisar con el jefe" : ticket.nota());
                        aviso.setText("La venta volvió a los tickets pendientes (F5).");
                    });
                } else {
                    cancelarConAutorizacion();
                }
            });
            return;
        }
        String explicacion = nombres.size() == 1
                ? lista + " ya no está a la venta (el jefe lo desactivó o le cambió la unidad). Para cobrar, quítalo "
                        + "del ticket; lo demás se queda."
                : lista + " ya no están a la venta (el jefe los desactivó o les cambió la unidad). Para cobrar, quita "
                        + "estos productos del ticket; los demás se quedan.";
        mostrar(new ConfirmacionDialogo(nombres.size() == 1 ? "Un producto ya no se vende" : "Productos que ya no se venden",
                explicacion, "Quitar del ticket").alCorregir(() -> error(
                        "Antes de cobrar, quita del ticket lo que ya no se vende: " + lista + ".")),
                ok -> intentar(() -> {
                    if (!mismosRenglones(venta, posiciones, productos)) {
                        throw new ValidacionException("El ticket cambió: quita a mano lo que ya no se vende (" + lista
                                + ").");
                    }
                    Contenedor.ventas().quitarVarios(ticket, posiciones); // todo o nada
                    // El aviso de precios cambiados sigue a la vista: son de los productos que se quedan
                    aviso.setText("Se quitó del ticket lo que ya no se vende: " + lista + "."
                            + textoPreciosCambiados(precios));
                }));
    }

    @FXML
    private void cancelar() {
        if (ticket.vacio()) {
            error("No hay venta que eliminar.");
            return;
        }
        cancelarConAutorizacion();
    }

    private void cancelarConAutorizacion() {
        mostrar(new AutorizacionDialogo(Operacion.CANCELAR_VENTA,
                        "Cancelar la venta en curso de " + Dinero.formato(ticket.totalCentavos())),
                autorizacion -> intentar(() -> {
                    Contenedor.ventas().cancelar(ticket, autorizacion);
                    aviso.setText("Venta cancelada.");
                }));
    }

    /** Lo que se vendió en el turno: ver el detalle, reimprimir y devolver. */
    @FXML
    private void ventasDelDia() {
        mostrar(new VentasDelDiaDialogo(), aviso::setText);
    }

    @FXML
    private void entradas() {
        dinero(TipoDinero.ENTRADA);
    }

    @FXML
    private void salidas() {
        dinero(TipoDinero.SALIDA);
    }

    /** Dinero que entra o sale del cajón sin ser venta: pagar a un proveedor, un gasto, cambio que mete el jefe… */
    private void dinero(TipoDinero tipo) {
        intentar(() -> mostrar(new DineroDialogo(true, tipo), aviso::setText));
    }

    /** Clientes a los que se les fía: cuánto deben y recibir abonos. El jefe pasa de ahí a sus datos. */
    @FXML
    private void clientes() {
        intentar(() -> mostrar(new CuentasDialogo(Sesion.usuario().esJefe() ? () -> irAlPanel(Seccion.CLIENTES) : null),
                nada -> { }));
    }

    /** Última venta cobrada en esta caja, para volver a imprimir su ticket. */
    private Long ultimoFolio;

    private final Label cambioGrande = new Label();
    private final Label comoQuedo = new Label();
    private final Label siguiente = new Label("Escanea un producto para empezar.");

    /** Lo que se ve con la lista vacía: qué hacer y, recién cobrado, el cambio en grande mientras se entrega. */
    private Node sinProductos() {
        cambioGrande.getStyleClass().add("cambio-grande");
        comoQuedo.getStyleClass().add("texto-suave");
        siguiente.getStyleClass().add("estado-vacio");
        VBox v = new VBox(cambioGrande, comoQuedo, siguiente);
        v.getStyleClass().add("sin-productos");
        return v;
    }

    /** Lo que se cobró, con cuánto pagó y su cambio: queda a la vista hasta la siguiente venta. */
    private void mostrarUltima(VentaCobrada v) {
        ver(cambioGrande, v != null);
        ver(comoQuedo, v != null);
        siguiente.setText(v == null ? "Escanea un producto para empezar." : "Escanea para la siguiente venta.");
        if (v != null) {
            cambioGrande.setText("Cambio: " + Dinero.formato(v.cambioCentavos()));
            comoQuedo.setText("Se cobraron " + Dinero.formato(v.totalCentavos()) + " y pagó con "
                    + Dinero.formato(v.totalCentavos() + v.cambioCentavos()) + ". Folio " + v.folio() + ".");
        }
        ultimoTotal.setText(v == null ? "—" : Dinero.formato(v.totalCentavos()));
        ultimoPago.setText(v == null ? "—" : Dinero.formato(v.totalCentavos() + v.cambioCentavos()));
        ultimoCambio.setText(v == null ? "—" : Dinero.formato(v.cambioCentavos()));
    }

    @FXML
    private void reimprimir() {
        intentar(() -> {
            Long folio = ultimoFolio != null ? ultimoFolio : Contenedor.ventas().ventasDelTurno().stream().findFirst()
                    .map(v -> v.folio()).orElseThrow(() -> new ValidacionException("Todavía no hay ventas en este turno."));
            aviso.setText("Imprimiendo el ticket del folio " + folio + "…");
            Impresion.mandar(() -> Contenedor.tickets().imprimirVenta(folio, true),
                    () -> aviso.setText("Se imprimió el ticket del folio " + folio + "."), texto -> {
                        aviso.setText("");
                        error(texto);
                    });
        });
        enfocarEscaneo();
    }

    @FXML
    private void corte() {
        if (!terminarCantidad()) {
            return;
        }
        if (!ticket.vacio()) {
            error("Cobra la venta actual o déjala pendiente (F6) antes del corte.");
            return;
        }
        mostrar(new CorteDialogo(), (Turno cerrado) -> {
            aviso.setText("Turno cerrado. Diferencia: " + TurnoService.textoDiferencia(cerrado.diferenciaCentavos()) + ".");
            respaldarTrasCorte();
            abrirCaja(); // el siguiente turno empieza con su fondo
        });
    }

    @FXML
    private void cobrar() {
        if (!terminarCantidad()) {
            return;
        }
        if (ticket.vacio()) {
            error("Escanea productos antes de cobrar.");
            return;
        }
        // Lo que ya no se vende se resuelve antes de capturar pagos (el cobro lo rechazaría al final)
        VentaService.Reanudacion revision;
        try {
            revision = Contenedor.ventas().revisarCatalogo(ticket);
        } catch (ValidacionException e) {
            error(e.getMessage());
            return;
        } catch (RuntimeException e) {
            e.printStackTrace(); // el detalle técnico, a la consola; no se piden pagos sin revisar el ticket
            error("No se pudo revisar el ticket antes de cobrar. Presiona F12 otra vez; si sigue, reinicia la aplicación.");
            return;
        }
        List<Integer> noDisponibles = revision.noDisponibles();
        if (!noDisponibles.isEmpty()) {
            // Con los precios cambiados de lo que se queda: el aviso los conserva después de quitar
            ofrecerQuitar(ticket.ventaReanudadaId(), noDisponibles,
                    noDisponibles.stream().map(i -> ticket.renglones().get(i).productoId()).toList(),
                    revision.preciosCambiados());
            return;
        }
        CobroDialogo cobro = new CobroDialogo(ticket);
        mostrar(cobro, (VentaCobrada v) -> {
            ultimoFolio = v.folio();
            mostrarUltima(v);
            aviso.setText("Folio " + v.folio() + " · Cambio " + Dinero.formato(v.cambioCentavos()));
            ver(aviso, false); // la lista vacía ya lo dice en grande
            // La venta ya quedó: si la impresora falla, solo se avisa y se puede volver a imprimir
            Impresion.mandar(() -> Contenedor.tickets().alCobrar(v.folio(), cobro.conTicket()), () -> { },
                    texto -> error("La venta sí quedó, pero no se imprimió su ticket. " + texto));
        });
    }

    /**
     * Respaldo automático después del corte, fuera del hilo de la pantalla (la caja sigue respondiendo). Si falla, el
     * corte ya quedó cerrado: la franja bajo el escaneo lo dice y ofrece reintentar hasta que salga bien.
     */
    private void respaldarTrasCorte() {
        reintentoFallido = false;
        mostrarAvisoRespaldo(GUARDANDO, false);
        SegundoPlano.ejecutar(() -> Contenedor.respaldos().trasCorte(), hecho -> actualizarAvisoRespaldo(), e -> {
            e.printStackTrace(); // el detalle técnico, solo a la consola
            actualizarAvisoRespaldo();
        });
    }

    /** Ya se reintentó desde esta Caja y volvió a fallar: el texto pide avisar al jefe. */
    private boolean reintentoFallido;

    @FXML
    private void reintentarRespaldo() {
        mostrarAvisoRespaldo(GUARDANDO, false);
        SegundoPlano.ejecutar(() -> Contenedor.respaldos().trasCorte(), hecho -> {
            reintentoFallido = false;
            actualizarAvisoRespaldo();
            if (hecho.constanciaCompleta()) {
                aviso.setText("Respaldo guardado.");
                enfocarEscaneo();
            } else {
                reintentarRespaldo.requestFocus();
            }
        }, e -> {
            e.printStackTrace();
            reintentoFallido = true;
            actualizarAvisoRespaldo();
            reintentarRespaldo.requestFocus(); // para volver a intentar con Enter o Espacio
        });
    }

    /**
     * Cómo terminó el último respaldo tras el corte de esta ejecución, lo lanzara esta Caja u otra (por si después no
     * se puede leer la bitácora). Sale del servicio, en memoria.
     */
    enum Intento {
        NINGUNO, CONFIRMADO, SIN_CONSTANCIA, FALLIDO;

        static Intento de(java.util.Optional<com.pos.core.service.RespaldoService.FinTrasCorte> fin) {
            return fin.map(f -> switch (f) {
                case CONFIRMADO -> CONFIRMADO;
                case SIN_CONSTANCIA -> SIN_CONSTANCIA;
                case FALLIDO -> FALLIDO;
            }).orElse(NINGUNO);
        }
    }

    /** Lo que muestra la franja: {@code texto} null la oculta. */
    record Franja(String texto, boolean esFallo, boolean conReintento) {
        static final Franja OCULTA = new Franja(null, false, false);
    }

    static final String GUARDANDO = "Guardando el respaldo del último corte…";
    static final String SIN_CONSTANCIA = "El respaldo del último corte se guardó, pero no se pudo anotar en el registro. "
            + "Pulsa «Reintentar respaldo»; si sigue, avisa al jefe.";
    static final String PENDIENTE = "El respaldo del último corte quedó pendiente. Revisa que haya espacio libre en el "
            + "disco y pulsa «Reintentar respaldo».";
    static final String SIGUE_PENDIENTE = "El respaldo del último corte sigue pendiente. Avisa al jefe; el corte sí "
            + "quedó guardado.";

    /**
     * Decide la franja. El estado sale del servicio (bitácora); si no se pudo leer ({@code pendiente} null) y ya terminó
     * algún intento, se muestra el aviso general con reintento para no dejar «Guardando…» colgado.
     *
     * @return la franja, o null si no hay con qué decidir (se deja como está)
     */
    static Franja franja(Boolean pendiente, boolean enCurso, boolean sinConstancia, boolean reintentoFallido,
                         Intento ultimo) {
        if (pendiente == null && enCurso) {
            return new Franja(GUARDANDO, false, false); // otro respaldo se está guardando: no se ofrece otra copia
        }
        if (pendiente == null) {
            // Sin bitácora no se sabe qué corte cubre la copia: nunca se oculta ni se atribuye; se ofrece reintentar
            // (otra copia no hace daño). Así un intento terminado nunca deja «Guardando…» colgado.
            if (ultimo == Intento.NINGUNO) {
                return null;
            }
            return new Franja(reintentoFallido ? SIGUE_PENDIENTE : PENDIENTE, true, true);
        }
        if (!pendiente) {
            return Franja.OCULTA;
        }
        if (enCurso) {
            return new Franja(GUARDANDO, false, false);
        }
        if (sinConstancia) { // el servicio ya comprobó que esa copia contiene el último corte
            // El archivo sí quedó; falló anotarlo. Reintentar vuelve a copiar y anotar (el fallo pudo ser pasajero)
            return new Franja(SIN_CONSTANCIA, true, true);
        }
        // Dice a qué corte se refiere: el turno en pantalla puede ser uno nuevo
        return new Franja(reintentoFallido ? SIGUE_PENDIENTE : PENDIENTE, true, true);
    }

    /** La franja según el estado del servicio (bitácora) o, si no se puede leer, según cómo terminó el último intento. */
    private void actualizarAvisoRespaldo() {
        Intento ultimo = Intento.de(Contenedor.respaldos().ultimoTrasCorte()); // en memoria: no falla por la base
        Boolean pendiente = null;
        boolean enCurso = false;
        boolean sinConstancia = false;
        try {
            enCurso = Contenedor.respaldos().respaldandoTrasCorte();
            pendiente = Contenedor.respaldos().corteSinRespaldo();
            sinConstancia = pendiente && Contenedor.respaldos().corteGuardadoSinConstancia();
        } catch (RuntimeException e) {
            e.printStackTrace();
            pendiente = null;
        }
        Franja f = franja(pendiente, enCurso, sinConstancia, reintentoFallido, ultimo);
        if (f != null) {
            mostrarAvisoRespaldo(f.texto(), f.esFallo(), f.conReintento());
        }
    }

    /** @param texto null oculta la franja; {@code esFallo} la pone en rojo y muestra el botón */
    private void mostrarAvisoRespaldo(String texto, boolean esFallo) {
        mostrarAvisoRespaldo(texto, esFallo, esFallo);
    }

    private void mostrarAvisoRespaldo(String texto, boolean esFallo, boolean conReintento) {
        boolean ver = texto != null;
        avisoRespaldo.setVisible(ver);
        avisoRespaldo.setManaged(ver);
        respaldoFallido.setText(ver ? texto : "");
        respaldoFallido.getStyleClass().setAll("label", esFallo ? "mensaje-error" : "texto-suave");
        reintentarRespaldo.setVisible(conReintento);
        reintentarRespaldo.setManaged(conReintento);
    }

    private void abrirCaja() {
        mostrar(new AperturaDialogo(), turno -> aviso.setText("Caja abierta con fondo de "
                + Dinero.formato(turno.fondoCentavos()) + "."));
    }

    // ---------- Apoyo ----------

    /** Renglón elegido en la tabla, o el último si no hay selección. */
    private int renglonElegido() {
        if (ticket.vacio()) {
            error("No hay productos en el ticket.");
            return -1;
        }
        int i = tabla.getSelectionModel().getSelectedIndex();
        return i >= 0 ? i : ticket.renglones().size() - 1;
    }

    /** Muestra un diálogo; al cerrarse, la pantalla se actualiza y el foco vuelve al escaneo. */
    private <T> void mostrar(Dialogo<T> dialogo, java.util.function.Consumer<T> alAceptar) {
        limpiarError();
        // Con un diálogo abierto, la barra superior tampoco recibe foco ni clics. La apertura de caja trae
        // su propio botón "Cerrar sesión".
        raiz.getTop().setDisable(true);
        dialogo.alCerrar(() -> {
            try {
                refrescar();
            } catch (RuntimeException e) {
                e.printStackTrace(); // la venta en pantalla sigue igual; lo que siga (p. ej. cancelar) corre de todos modos
                Controles.mostrarMensaje(mensaje, NO_SE_ACTUALIZO);
            }
            enfocarEscaneo();
            if (capas.getChildren().size() == 1) {
                raiz.getTop().setDisable(false);
            }
        }).alAviso(this::error).mostrar(capas, alAceptar);
    }

    /** @return true si la acción terminó sin errores */
    private boolean intentar(Runnable accion) {
        boolean bien = false;
        try {
            limpiarError();
            accion.run();
            bien = true;
        } catch (TurnoService.SinTurnoException e) {
            error(e.getMessage());
            // Otra ventana hizo el corte: si no hay venta en curso ni diálogo abierto, se ofrece abrir aquí
            // mismo (el código capturado se conserva para reintentar)
            if (ticket.vacio() && capas.getChildren().size() == 1) {
                abrirCaja();
            }
        } catch (ValidacionException e) {
            error(e.getMessage());
        } catch (RuntimeException e) {
            // Fallo técnico (p. ej. la base no respondió): detalle a la consola; al cajero, qué pasó y qué hacer
            e.printStackTrace();
            error(FALLO_TECNICO);
        }
        try {
            refrescar();
        } catch (RuntimeException e) {
            e.printStackTrace();
            if (!mensaje.isVisible()) { // el aviso de la operación tiene prioridad
                Controles.mostrarMensaje(mensaje, NO_SE_ACTUALIZO);
            }
        }
        return bien;
    }

    /** Al panel (el del jefe, o el del cajero con lo que el jefe le permite), en esa sección. La caja queda en espera. */
    private void irAlPanel(Seccion seccion) {
        try {
            if (!seccion.permitida(Sesion.usuario().esJefe(), Contenedor.permisos().deLaSesion())) {
                error("El jefe no te ha dado permiso para ver " + seccion.titulo() + ".");
                return;
            }
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; la venta sigue en pantalla
            error("No se pudieron revisar tus permisos. Intenta de nuevo; si sigue, reinicia la aplicación.");
            return;
        }
        Navegador.irAlPanel(seccion);
    }

    private void error(String texto) {
        Controles.mostrarMensaje(mensaje, texto);
        enfocarEscaneo();
    }

    private void limpiarError() {
        Controles.mostrarMensaje(mensaje, null);
    }

    private void enfocarEscaneo() {
        Platform.runLater(campoCodigo::requestFocus);
    }

    /**
     * Antes de cerrar sesión: la venta en curso queda pausada para el siguiente cajero.
     *
     * @return false si no se pudo pausar: la sesión se queda abierta y se explica qué hacer
     */
    private boolean alSalir() {
        try {
            Contenedor.ventas().pausarAlSalir(ticket);
            return true;
        } catch (com.pos.core.service.VentaService.TomaPerdidaException e) {
            return true; // la venta ya está guardada (otra ventana la tiene o la regresó a pausa)
        } catch (ValidacionException e) {
            try {
                refrescar();
            } catch (RuntimeException fallo) {
                fallo.printStackTrace(); // el aviso importa más que tener la lista al día
            }
            avisarAlSalir("No se pudo pausar la venta antes de salir: " + e.getMessage()
                    + " Cóbrala, déjala pendiente o elimínala y vuelve a intentar salir.");
            return false;
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; al cajero, qué hacer
            avisarAlSalir("No se pudo guardar la venta antes de salir. Vuelve a intentar salir; "
                    + "si sigue fallando, cobra o elimina la venta.");
            return false;
        }
    }

    /**
     * El aviso de que no se pudo salir va donde el cajero está mirando: en el diálogo de arriba si hay uno abierto
     * (p. ej. cerró la ventana con el cobro a medias; lo capturado se conserva), si no, en la caja.
     */
    private void avisarAlSalir(String texto) {
        Dialogo.activo(capas).ifPresentOrElse(d -> d.mostrarError(texto), () -> error(texto));
    }
}
