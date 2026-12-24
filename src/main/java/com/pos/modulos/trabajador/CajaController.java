package com.pos.modulos.trabajador;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.core.model.Caja.Renglon;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Caja.VentaCobrada;
import com.pos.core.model.Articulo;
import com.pos.core.model.Permiso;
import com.pos.core.model.Unidad;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.service.Ticket;
import com.pos.core.service.TurnoService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.trabajador.dialogos.AperturaDialogo;
import com.pos.modulos.trabajador.dialogos.AutorizacionDialogo;
import com.pos.modulos.trabajador.dialogos.BusquedaDialogo;
import com.pos.modulos.trabajador.dialogos.CantidadDialogo;
import com.pos.modulos.trabajador.dialogos.CobroDialogo;
import com.pos.modulos.trabajador.dialogos.CorteDialogo;
import com.pos.modulos.trabajador.dialogos.CuentasDialogo;
import com.pos.modulos.trabajador.dialogos.DevolucionDialogo;
import com.pos.modulos.trabajador.dialogos.DineroDialogo;
import com.pos.modulos.trabajador.dialogos.NotaDialogo;
import com.pos.modulos.trabajador.dialogos.PausadasDialogo;
import com.pos.modulos.trabajador.dialogos.VentaSinProductosDialogo;
import com.pos.modulos.trabajador.dialogos.VentasDelDiaDialogo;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Impresion;
import com.pos.core.service.VentaService;
import java.util.List;
import com.pos.modulos.comun.SegundoPlano;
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
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;

/**
 * Pantalla de Caja. Solo coordina: toda regla de negocio vive en los servicios
 * ({@code VentaService}, {@code TurnoService}, {@code DevolucionService}).
 *
 * <p>Teclado primero: F2 buscar, F3 cantidad, Supr quitar, F6 pausar, F7 reanudar, F8 cancelar,
 * F9 devolución, F12 cobrar, F1 fiado, Ctrl+P ticket. Tras cada acción el foco vuelve al campo de escaneo.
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
    @FXML private Button botonDinero;
    @FXML private Button botonFiado;
    @FXML private Button botonTicket;
    @FXML private Label teclaTicket;
    @FXML private Label teclaFiado;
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
        var permisos = Contenedor.permisos().deLaSesion();
        ver(botonDinero, permisos.contains(Permiso.MOVER_DINERO));
        ver(botonFiado, permisos.contains(Permiso.FIADO));
        ver(teclaFiado, permisos.contains(Permiso.FIADO));
        ofrecerTicket();
        raiz.addEventFilter(KeyEvent.KEY_PRESSED, this::atajo);
        // Al cerrar sesión, la venta en curso se pausa para el siguiente cajero
        Navegador.alSalir(this::alSalir);
        // Un corte que se quedó sin respaldo se ve en cualquier Caja (también la del siguiente cajero)
        Contenedor.respaldos().alTerminarTrasCorte(() -> Platform.runLater(this::actualizarAvisoRespaldo));
        actualizarAvisoRespaldo();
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
        // La caja del jefe queda en espera mientras él está en su panel: al volver, sigue igual y al día
        raiz.getProperties().put(Navegador.AL_VOLVER, (Runnable) () -> {
            try {
                refrescar();
                ofrecerTicket(); // el jefe pudo elegir la impresora en su panel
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

    /** Imprimir se ofrece solo si hay impresora elegida; sin ella, «Fiado» usa todo el renglón. */
    private void ofrecerTicket() {
        boolean hay = Impresion.hayImpresora();
        ver(botonTicket, hay);
        ver(teclaTicket, hay);
        GridPane.setColumnSpan(botonFiado, hay ? 1 : 2);
        GridPane.setColumnIndex(botonTicket, botonFiado.isVisible() ? 1 : 0);
        GridPane.setColumnSpan(botonTicket, botonFiado.isVisible() ? 1 : 2);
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
    /** Vuelve a pintar el ticket (en memoria) y el número de pausadas; no lanza. */
    /** En pantalla chica con letra grande, el que cede es el nombre: precio e importe nunca se cortan. */
    private void cuidarCifras() {
        for (TableColumn<Renglon, ?> c : tabla.getColumns().subList(1, tabla.getColumns().size())) {
            double ancho = tabla.getItems().stream().mapToDouble(r -> {
                Text texto = new Text(String.valueOf(c.getCellObservableValue(r).getValue()));
                texto.setFont(articulos.getFont());
                return texto.getLayoutBounds().getWidth();
            }).max().orElse(0);
            c.setMinWidth(Math.max(10, Math.ceil(ancho) + articulos.getFont().getSize()));
        }
    }

    private void refrescar() {
        int seleccion = tabla.getSelectionModel().getSelectedIndex();
        tabla.getItems().setAll(ticket.renglones());
        if (seleccion >= 0 && seleccion < tabla.getItems().size()) {
            tabla.getSelectionModel().select(seleccion);
        }
        cuidarCifras();
        total.setText(Dinero.formato(ticket.totalCentavos()));
        long piezas = ticket.piezas();
        long granel = ticket.renglonesGranel();
        // Con un six o una caja, «pieza» confundiría: cuenta como un artículo
        String cosa = ticket.renglones().stream().anyMatch(Renglon::dePaquete) ? " artículo" : " pieza";
        articulos.setText(piezas + cosa + (piezas == 1 ? "" : "s")
                + (granel > 0 ? " + " + granel + " a granel" : ""));
        // El conteo de pausadas es lo único que lee la base: si falla (incluso por un problema técnico), el botón
        // queda sin número y refrescar no lanza. Así quien lo llama tras agregar un producto termina su trabajo
        // (p. ej. vaciar el código escaneado) y nadie lo vuelve a escanear creyendo que no entró.
        try {
            int pausadas = Contenedor.turnos().abierto().isPresent() ? Contenedor.ventas().pausadas().size() : 0;
            botonReanudar.setText(pausadas > 0 ? "Reanudar  F7 (" + pausadas + ")" : "Reanudar  F7");
        } catch (ValidacionException e) {
            botonReanudar.setText("Reanudar  F7");
        } catch (RuntimeException e) {
            e.printStackTrace();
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
    private void agregarOPedirPeso(Articulo a, Runnable trasAgregar) {
        if (a.producto().esGranel()) {
            if (ticket.vacio()) {
                Contenedor.turnos().exigirAbierto(); // sin turno no tiene caso pedir el peso
            }
            mostrar(new CantidadDialogo(a.nombre(), Unidad.KG, a.precioCentavos(), 0, gramos -> {
                try {
                    agregarDirecto(a, gramos);
                    trasAgregar.run();
                } catch (TurnoService.SinTurnoException e) {
                    // Otra ventana hizo el corte durante la captura: el diálogo se cierra y se ofrece la apertura
                    aperturaPendiente = ticket.vacio();
                    throw e;
                }
            }), gramos -> { });
        } else {
            agregarDirecto(a, Unidad.MIL);
            trasAgregar.run();
        }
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
        boolean manejado = true;
        switch (e.getCode()) {
            case F1 -> fiado();
            case P -> {
                if (e.isShortcutDown() && botonTicket.isVisible()) {
                    imprimirTicket();
                } else {
                    manejado = false;
                }
            }
            case F2 -> buscar();
            case F3 -> cantidad();
            case F4 -> ventasDelDia();
            case F5 -> irAlPanel();
            case F10 -> corte();
            case F11 -> dinero();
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
        mostrar(new BusquedaDialogo(true), a -> intentar(() -> agregarOPedirPeso(a, () -> { })));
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
            VentaService.Reanudacion revision;
            try {
                revision = Contenedor.ventas().reanudar(ticket, id);
            } catch (ValidacionException e) {
                if (pausoLaActual) {
                    aviso.setText("Tu venta anterior quedó en pausa (F7).");
                }
                throw e;
            }
            String reanudada = ticket.nota().isBlank() ? "Venta reanudada." : "Venta reanudada: " + ticket.nota();
            String precios = textoPreciosCambiados(revision.preciosCambiados());
            aviso.setText(precios.isEmpty() || reanudada.endsWith(".") ? reanudada + precios : reanudada + "." + precios);
            if (!revision.noDisponibles().isEmpty()) {
                // Antes de cobrar: se pide quitar lo que ya no se vende (el cobro lo rechazaría)
                ofrecerQuitarLuego(revision.noDisponibles(), revision.preciosCambiados());
            }
        }));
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
        // que ya tenga el precio nuevo (por eso F3 deja ahí TODAS las piezas); a granel, cada escaneo pide el peso y
        // abre su propio renglón (por eso se captura solo el peso del renglón anterior)
        boolean porPieza = cambios.stream().anyMatch(c -> !c.granel());
        boolean aGranel = cambios.stream().anyMatch(VentaService.CambioPrecio::granel);
        texto.append(". El ticket conserva el precio con que se agregó. Para cobrar el nuevo");
        if (porPieza) {
            texto.append(aGranel ? ", por pieza" : "").append(": agrégalo otra vez, deja con F3 en el renglón del precio "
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
                    "Esta venta no se puede cobrar: páusala (F6) o cancélala (F8).")), pausar -> {
                if (pausar) {
                    intentar(() -> {
                        Contenedor.ventas().pausar(ticket, ticket.nota().isBlank() ? "Revisar con el jefe" : ticket.nota());
                        aviso.setText("La venta volvió a la pausa (F7).");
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
            error("No hay venta que cancelar.");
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

    @FXML
    private void devolucion() {
        mostrar(new DevolucionDialogo(), aviso::setText);
    }

    @FXML
    private void ventasDelDia() {
        mostrar(new VentasDelDiaDialogo(), nada -> { });
    }

    /** Dinero que entra o sale del cajón sin ser venta: pagar a un proveedor, un gasto, cambio que mete el jefe… */
    @FXML
    private void dinero() {
        intentar(() -> mostrar(new DineroDialogo(true), aviso::setText));
    }

    /** Cuentas de los clientes: cuánto deben y recibir abonos. */
    @FXML
    private void fiado() {
        intentar(() -> mostrar(new CuentasDialogo(false), nada -> { }));
    }

    /** Última venta cobrada en esta caja, para imprimir su ticket. */
    private Long ultimoFolio;

    @FXML
    private void imprimirTicket() {
        intentar(() -> {
            Long folio = ultimoFolio != null ? ultimoFolio : Contenedor.ventas().ventasDelTurno().stream().findFirst()
                    .map(v -> v.folio()).orElseThrow(() -> new ValidacionException("Todavía no hay ventas en este turno."));
            aviso.setText("Imprimiendo el ticket del folio " + folio + "…");
            Impresion.mandar(() -> Contenedor.tickets().imprimirVenta(folio, false),
                    () -> aviso.setText("Se imprimió el ticket del folio " + folio + "."), texto -> {
                        aviso.setText("");
                        error(texto);
                    });
        });
        enfocarEscaneo();
    }

    @FXML
    private void corte() {
        if (!ticket.vacio()) {
            error("Cobra o pausa la venta actual antes del corte.");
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
        mostrar(new CobroDialogo(ticket), (VentaCobrada v) -> {
            ultimoFolio = v.folio();
            aviso.setText("Folio " + v.folio() + " · Cambio " + Dinero.formato(v.cambioCentavos()));
            // La venta ya quedó: si la impresora falla, solo se avisa y se puede volver a imprimir
            Impresion.mandar(() -> Contenedor.tickets().alCobrar(v.folio()), () -> { },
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
            try {
                refrescar();
            } catch (RuntimeException e) {
                e.printStackTrace(); // la venta en pantalla sigue igual; lo que siga (p. ej. cancelar) corre de todos modos
                Controles.mostrarMensaje(mensaje, NO_SE_ACTUALIZO);
            }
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

    /** F5: al panel (el del jefe, o «Productos» del cajero con lo que el jefe le permite). La caja queda en espera. */
    private void irAlPanel() {
        try {
            if (!com.pos.modulos.administrador.Seccion.hayPanelParaLaSesion()) {
                error("El jefe no te ha dado permisos de productos, inventario ni proveedores.");
                return;
            }
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; la venta sigue en pantalla
            error("No se pudieron revisar tus permisos. Intenta de nuevo; si sigue, reinicia la aplicación.");
            return;
        }
        com.pos.app.Navegador.irAlPanel();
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
                    + " Cóbrala, páusala o cancélala y vuelve a intentar salir.");
            return false;
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; al cajero, qué hacer
            avisarAlSalir("No se pudo guardar la venta antes de salir. Vuelve a intentar salir; "
                    + "si sigue fallando, cobra o cancela la venta.");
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
