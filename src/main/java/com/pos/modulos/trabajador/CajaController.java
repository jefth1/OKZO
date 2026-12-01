package com.pos.modulos.trabajador;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.core.model.Caja.Renglon;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Caja.VentaCobrada;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.service.Ticket;
import com.pos.core.service.TurnoService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import com.pos.core.service.TurnoService;
import com.pos.modulos.trabajador.dialogos.AperturaDialogo;
import com.pos.modulos.trabajador.dialogos.AutorizacionDialogo;
import com.pos.modulos.trabajador.dialogos.BusquedaDialogo;
import com.pos.modulos.trabajador.dialogos.CantidadDialogo;
import com.pos.modulos.trabajador.dialogos.CobroDialogo;
import com.pos.modulos.trabajador.dialogos.CorteDialogo;
import com.pos.modulos.trabajador.dialogos.DevolucionDialogo;
import com.pos.modulos.trabajador.dialogos.NotaDialogo;
import com.pos.modulos.trabajador.dialogos.PausadasDialogo;
import com.pos.modulos.trabajador.dialogos.VentasDelDiaDialogo;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;

/**
 * Pantalla de Caja. Solo coordina: toda regla de negocio vive en los servicios
 * ({@code VentaService}, {@code TurnoService}, {@code DevolucionService}).
 *
 * <p>Teclado primero: F2 buscar, F3 cantidad, Supr quitar, F6 pausar, F7 reanudar, F8 cancelar,
 * F9 devolución, F12 cobrar. Tras cada acción el foco vuelve al campo de escaneo.
 */
public class CajaController {

    @FXML private BorderPane raiz;
    @FXML private StackPane capas;
    @FXML private TextField campoCodigo;
    @FXML private Label mensaje;
    @FXML private TableView<Renglon> tabla;
    @FXML private Label total;
    @FXML private Label articulos;
    @FXML private Button botonReanudar;
    @FXML private Label aviso;

    private final Ticket ticket = new Ticket();

    @FXML
    private void initialize() {
        prepararTabla();
        campoCodigo.setOnAction(e -> escanear());
        raiz.addEventFilter(KeyEvent.KEY_PRESSED, this::atajo);
        // Al cerrar sesión, la venta en curso se pausa para el siguiente cajero
        Navegador.alSalir(this::alSalir);
        intentar(() -> {
            int recuperadas = Contenedor.ventas().recuperarReanudadas(ticket);
            if (recuperadas > 0) {
                aviso.setText(recuperadas + (recuperadas == 1 ? " venta volvió" : " ventas volvieron")
                        + " a la lista de pausa (F7).");
            }
        });
        refrescar();
        if (Contenedor.turnos().abierto().isEmpty()) {
            Platform.runLater(this::abrirCaja);
        } else {
            enfocarEscaneo();
        }
    }

    // ---------- Tabla ----------

    private void prepararTabla() {
        tabla.setPlaceholder(new Label("Escanea un producto para empezar."));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setFocusTraversable(false);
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
                if (r.esAlcohol()) {
                    Label alcohol = new Label("Alcohol");
                    alcohol.getStyleClass().add("etiqueta-alcohol");
                    fila.getChildren().add(alcohol);
                }
                setGraphic(fila);
            }
        });
        tabla.getColumns().add(producto);
        tabla.getColumns().add(columna("Cant.", r -> r.unidad().formato(r.cantidad()), true));
        tabla.getColumns().add(columna("Precio", r -> Dinero.formato(r.precioUnitarioCentavos())
                + (r.unidad() == Unidad.KG ? " /kg" : ""), true));
        tabla.getColumns().add(columna("Importe", r -> Dinero.formato(r.importeCentavos()), true));
        tabla.getColumns().get(0).setPrefWidth(320);
    }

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

    /** Vuelve a pintar ticket, totales y ventas en pausa. */
    private void refrescar() {
        int seleccion = tabla.getSelectionModel().getSelectedIndex();
        tabla.getItems().setAll(ticket.renglones());
        if (seleccion >= 0 && seleccion < tabla.getItems().size()) {
            tabla.getSelectionModel().select(seleccion);
        }
        total.setText(Dinero.formato(ticket.totalCentavos()));
        long piezas = ticket.piezas();
        long granel = ticket.renglonesGranel();
        articulos.setText(piezas + (piezas == 1 ? " pieza" : " piezas")
                + (granel > 0 ? " + " + granel + " a granel" : ""));
        try {
            int pausadas = Contenedor.turnos().abierto().isPresent() ? Contenedor.ventas().pausadas().size() : 0;
            botonReanudar.setText(pausadas > 0 ? "Reanudar  F7 (" + pausadas + ")" : "Reanudar  F7");
        } catch (ValidacionException e) {
            botonReanudar.setText("Reanudar  F7");
        }
    }

    private void seleccionar(int indice) {
        tabla.getSelectionModel().select(indice);
        tabla.scrollTo(indice);
    }

    // ---------- Escaneo ----------

    private void escanear() {
        String codigo = campoCodigo.getText();
        intentar(() -> {
            // El código se borra solo cuando el producto quedó en el ticket (en granel, al aplicar el peso):
            // ante un rechazo o si se cancela el peso, el código se queda para reintentar
            agregarOPedirPeso(Contenedor.catalogo().porCodigo(codigo), campoCodigo::clear);
        });
        campoCodigo.selectAll(); // si hubo error, el código queda seleccionado para reintentar
    }

    /**
     * Pieza: se agrega 1. Granel: se pide el peso y se aplica con el diálogo abierto.
     *
     * @throws ValidacionException si no se puede agregar (quien llama decide cómo avisar)
     */
    private void agregarOPedirPeso(Producto p, Runnable trasAgregar) {
        if (p.esGranel()) {
            if (ticket.vacio()) {
                Contenedor.turnos().exigirAbierto(); // sin turno no tiene caso pedir el peso
            }
            mostrar(new CantidadDialogo(p.nombre(), Unidad.KG, p.precioCentavos(), 0, gramos -> {
                try {
                    agregarDirecto(p, gramos);
                    trasAgregar.run();
                } catch (TurnoService.SinTurnoException e) {
                    // Otra ventana hizo el corte durante la captura: el diálogo se cierra y se ofrece la apertura
                    aperturaPendiente = ticket.vacio();
                    throw e;
                }
            }), gramos -> { });
        } else {
            agregarDirecto(p, Unidad.MIL);
            trasAgregar.run();
        }
    }

    /** Agrega (puede lanzar ValidacionException), vuelve a pintar y resalta el renglón afectado. */
    private void agregarDirecto(Producto p, long cantidad) {
        boolean empiezaVenta = ticket.vacio();
        int indice = Contenedor.ventas().agregar(ticket, p, cantidad);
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
        boolean manejado = true;
        switch (e.getCode()) {
            case F2 -> buscar();
            case F3 -> cantidad();
            case F4 -> ventasDelDia();
            case F10 -> corte();
            // Flechas desde el escaneo: elegir el renglón para F3 o Supr sin soltar el teclado
            case UP -> moverSeleccion(-1);
            case DOWN -> moverSeleccion(1);
            case F6 -> pausar();
            case F7 -> reanudar();
            case F8 -> cancelar();
            case F9 -> devolucion();
            case F12 -> cobrar();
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

    @FXML
    private void buscar() {
        mostrar(new BusquedaDialogo(), p -> intentar(() -> agregarOPedirPeso(p, () -> { })));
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
    private void cantidad() {
        int i = renglonElegido();
        if (i < 0) {
            return;
        }
        Renglon r = ticket.renglones().get(i);
        mostrar(new CantidadDialogo(r.nombre(), r.unidad(), r.precioUnitarioCentavos(), r.cantidad(),
                nueva -> Contenedor.ventas().cambiarCantidad(ticket, i, nueva)), nueva -> { });
    }

    @FXML
    private void quitar() {
        int i = renglonElegido();
        if (i >= 0) {
            intentar(() -> Contenedor.ventas().quitar(ticket, i));
            refrescar();
            enfocarEscaneo();
        }
    }

    @FXML
    private void pausar() {
        if (ticket.vacio()) {
            error("No hay productos para pausar.");
            return;
        }
        mostrar(new NotaDialogo(ticket.nota()), nota -> intentar(() -> {
            Contenedor.ventas().pausar(ticket, nota);
            aviso.setText("Venta pausada. Recupérala con F7.");
        }));
    }

    @FXML
    private void reanudar() {
        mostrar(new PausadasDialogo(), id -> intentar(() -> {
            // Si hay una venta en curso, primero se pausa (con su nota, si tenía)
            boolean pausoLaActual = false;
            if (!ticket.vacio()) {
                Contenedor.ventas().pausar(ticket, ticket.nota().isBlank() ? "En espera" : ticket.nota());
                pausoLaActual = true;
            }
            try {
                Contenedor.ventas().reanudar(ticket, id);
            } catch (ValidacionException e) {
                if (pausoLaActual) {
                    aviso.setText("Tu venta anterior quedó en pausa (F7).");
                }
                throw e;
            }
            aviso.setText(ticket.nota().isBlank() ? "Venta reanudada." : "Venta reanudada: " + ticket.nota());
        }));
    }

    @FXML
    private void cancelar() {
        if (ticket.vacio()) {
            error("No hay venta que cancelar.");
            return;
        }
        mostrar(new AutorizacionDialogo(Operacion.CANCELAR_VENTA,
                        "Cancelar la venta en curso de " + Dinero.formato(ticket.totalCentavos())),
                autorizacion -> intentar(() -> {
                    Contenedor.ventas().cancelar(ticket, autorizacion);
                    aviso.setText("Venta cancelada.");
                }));
    }

    @FXML
    private void devolucion() {
        mostrar(new DevolucionDialogo(), aviso::setText);
    }

    @FXML
    private void ventasDelDia() {
        mostrar(new VentasDelDiaDialogo(), nada -> { });
    }

    @FXML
    private void corte() {
        if (!ticket.vacio()) {
            error("Cobra o pausa la venta actual antes del corte.");
            return;
        }
        mostrar(new CorteDialogo(), (Turno cerrado) -> {
            aviso.setText("Turno cerrado. Diferencia: " + TurnoService.textoDiferencia(cerrado.diferenciaCentavos()) + ".");
            abrirCaja(); // el siguiente turno empieza con su fondo
        });
    }

    @FXML
    private void cobrar() {
        if (ticket.vacio()) {
            error("Escanea productos antes de cobrar.");
            return;
        }
        mostrar(new CobroDialogo(ticket), (VentaCobrada v) -> aviso.setText("Folio " + v.folio() + " · Cambio "
                + Dinero.formato(v.cambioCentavos())));
    }

    /** Un diálogo se cerró porque ya no hay turno: al quedar libre la pantalla, se ofrece la apertura. */
    private boolean aperturaPendiente;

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
            refrescar();
            enfocarEscaneo();
            if (capas.getChildren().size() == 1) {
                raiz.getTop().setDisable(false);
                if (aperturaPendiente) {
                    aperturaPendiente = false;
                    abrirCaja();
                }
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
        }
        refrescar();
        return bien;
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
            error("No se pudo pausar la venta antes de salir: " + e.getMessage()
                    + " Cóbrala, páusala o cancélala y vuelve a cerrar sesión.");
            refrescar();
            return false;
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; al cajero, qué hacer
            error("No se pudo guardar la venta antes de salir. Intenta cerrar sesión otra vez; "
                    + "si sigue fallando, cobra o cancela la venta.");
            return false;
        }
    }
}
