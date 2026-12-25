package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.EstadoCobro;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.VentaCobrada;
import com.pos.core.model.Fiado.Cuenta;
import com.pos.core.model.Permiso;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.service.FiadoService;
import com.pos.core.service.Ticket;
import com.pos.core.service.ValidacionException;
import com.pos.core.service.VentaService;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.ConfirmacionDialogo;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Impresion;
import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.geometry.Pos;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.input.KeyEvent;

/**
 * Cobro (F12) con pagos combinados. Las cifras (restante y cambio) salen de
 * {@link VentaService#calcularCobro}: las mismas reglas que aplica el servicio al cobrar.
 *
 * <p>«Pagó Con» trae escrito lo que falta: Enter cobra exacto en un paso. Si el monto escrito no alcanza, se agrega como un
 * pago y se sigue con lo que falta. F1 cobra e imprime, F2 cobra sin imprimir y Enter hace lo que diga Configuración.
 */
public class CobroDialogo extends Dialogo<VentaCobrada> {

    private final Ticket ticket;
    private final long total;
    private final List<Pago> pagos = new ArrayList<>();
    private final ToggleGroup metodos = new ToggleGroup();
    private final TextField monto = new TextField();
    private final TextField referencia = new TextField();
    private final ListView<Pago> lista = new ListView<>();
    private final Label restante = new Label();
    private final Label cambio = new Label();
    private final Label notaPuesta = new Label();
    /** Lo que falta solo se dice cuando falta. */
    private final Label falta = new Label("Falta:");
    private final HBox filaCambio = new HBox(cambio, falta, restante);
    private final Button quitar;
    private final Button agregar;
    private final boolean hayImpresora = Impresion.hayImpresora();
    /** true = con ticket (F1), false = solo registrar (F2), null = como esté configurado (Enter). */
    private Boolean conTicket;
    private String nota = "";
    private boolean cobrada;
    /** Dice qué hará Enter en el estado actual (cambia con el método, el monto y los pagos). */
    private final Label ayudaEnter = new Label();
    /** A quién se le fía (solo con el método Fiado): se elige al tocar «Fiado». */
    private Cuenta cliente;
    private final Label aQuien = new Label();
    private final Button cambiarCliente = new Button("Cambiar");
    private final HBox filaCliente = new HBox(aQuien, cambiarCliente);

    public CobroDialogo(Ticket ticket) {
        super("Cobrar");
        this.ticket = ticket;
        this.total = ticket.totalCentavos();
        tarjeta.getStyleClass().add("dialogo-ancho");

        Label totalEtiqueta = new Label(Dinero.formato(total));
        totalEtiqueta.getStyleClass().add("cifra-grande");

        FlowPane fila = new FlowPane();
        fila.getStyleClass().add("opciones");
        for (MetodoPago m : List.of(MetodoPago.EFECTIVO, MetodoPago.FIADO, MetodoPago.TARJETA, MetodoPago.TRANSFERENCIA)) {
            if (m == MetodoPago.FIADO && !seFia()) {
                continue; // la tienda no fía, o este cajero no tiene permiso
            }
            ToggleButton b = new ToggleButton(m.etiqueta());
            b.getStyleClass().add("chip");
            b.setUserData(m);
            b.setToggleGroup(metodos); // enfocables: con Tab y flechas se elige el método
            fila.getChildren().add(b);
        }
        Controles.evitarDeseleccion(metodos);
        metodos.selectToggle(metodos.getToggles().get(0));
        metodos.selectedToggleProperty().addListener((o, a, n) -> {
            prepararReferencia();
            mostrarCifras();
            if (n != null && metodo() == MetodoPago.FIADO && cliente == null) {
                elegirCliente();
            }
        });
        aQuien.setWrapText(true);
        aQuien.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(aQuien, Priority.ALWAYS);
        filaCliente.getStyleClass().add("fila");
        filaCliente.setAlignment(Pos.CENTER_LEFT);
        cambiarCliente.setMinWidth(Region.USE_PREF_SIZE);
        cambiarCliente.setOnAction(e -> elegirCliente());

        monto.setPromptText("Monto (vacío = lo que falta)");
        monto.getStyleClass().add("campo-escaneo");
        monto.setOnAction(e -> cobrar((Boolean) null));
        referencia.setOnAction(e -> cobrar((Boolean) null));
        ayudaEnter.getStyleClass().add("texto-suave");
        ayudaEnter.setWrapText(true);
        monto.textProperty().addListener((o, a, n) -> mostrarCifras());
        agregar = new Button("Agregar pago");
        agregar.setOnAction(e -> agregar()); // el botón solo agrega: el cajero revisa y luego cobra
        agregar.setMinWidth(Region.USE_PREF_SIZE);
        monto.setPrefColumnCount(7);
        HBox filaMonto = new HBox(monto, agregar);
        filaMonto.getStyleClass().add("fila");
        filaMonto.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(monto, Priority.ALWAYS);
        prepararReferencia();

        lista.setPlaceholder(new Label("Sin pagos todavía"));
        // Método a la izquierda y monto alineado a la derecha, como una columna de cifras
        lista.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(Pago p, boolean vacio) {
                super.updateItem(p, vacio);
                setText(null);
                if (vacio || p == null) {
                    setGraphic(null);
                    return;
                }
                Label que = new Label(p.metodo().etiqueta() + (p.referencia().isEmpty() ? "" : "  (" + p.referencia() + ")"));
                Label cuanto = new Label(Dinero.formato(p.montoCentavos()));
                cuanto.getStyleClass().add("cifra");
                Region espacio = new Region();
                HBox.setHgrow(espacio, Priority.ALWAYS);
                setGraphic(new HBox(que, espacio, cuanto));
            }
        });

        restante.getStyleClass().add("cifra");
        cambio.getStyleClass().addAll("cifra-grande", "cambio");
        filaCambio.getStyleClass().add("fila");
        filaCambio.setAlignment(Pos.BASELINE_LEFT);

        quitar = new Button("Quitar último pago");
        quitar.setOnAction(e -> quitarUltimo());
        notaPuesta.setWrapText(true);
        notaPuesta.getStyleClass().add("texto-suave");
        Controles.mostrarMensaje(notaPuesta, null);
        long cuantos = ticket.piezas() + ticket.renglonesGranel();
        Label deCuantos = new Label("Total de Artículos: " + cuantos);
        deCuantos.getStyleClass().add("texto-suave");

        GridPane montos = new GridPane();
        montos.getStyleClass().add("formulario-cobro");
        ColumnConstraints crece = new ColumnConstraints();
        crece.setHgrow(Priority.ALWAYS);
        ColumnConstraints etiqueta = new ColumnConstraints();
        etiqueta.setMinWidth(Region.USE_PREF_SIZE);
        montos.getColumnConstraints().addAll(etiqueta, crece);
        montos.addRow(0, new Label("Total a Cobrar:"), totalEtiqueta);
        montos.add(fila, 0, 1, 2, 1);
        montos.add(filaCliente, 0, 2, 2, 1);
        montos.addRow(3, new Label("Pagó Con:"), filaMonto);
        montos.add(referencia, 1, 4);
        montos.addRow(5, new Label("Su Cambio:"), filaCambio);
        VBox pago = new VBox(montos, ayudaEnter, lista, notaPuesta, deCuantos);
        pago.getStyleClass().add("grupo");
        pago.setMinWidth(0);
        HBox.setHgrow(pago, Priority.ALWAYS);
        // A la derecha, en columna, como en Abarrotes Punto de Venta
        VBox acciones = new VBox();
        acciones.getStyleClass().add("acciones-cobro");
        if (hayImpresora) {
            acciones.getChildren().addAll(accion("F1 - Cobrar e Imprimir Ticket", true, () -> cobrar(true)),
                    accion("F2 - Cobrar solo registrando la venta", false, () -> cobrar(false)));
        } else {
            acciones.getChildren().add(accion("F1 - Cobrar", true, () -> cobrar(false)));
        }
        acciones.getChildren().add(accion("ESC - Cancelar", false, this::cerrar));
        if (hayImpresora) {
            acciones.getChildren().add(accion("F4 - Ingresar notas", false, this::ponerNota));
        }
        acciones.getChildren().add(quitar);
        quitar.setMaxWidth(Double.MAX_VALUE);
        HBox columnas = new HBox(pago, acciones);
        columnas.getStyleClass().add("columnas-cobro");
        cuerpo.getChildren().add(columnas);
        botones.setVisible(false);
        botones.setManaged(false);
        tarjeta.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            switch (e.getCode()) {
                case F1 -> cobrar(hayImpresora);
                case F2 -> cobrar(false);
                case F4 -> {
                    if (hayImpresora) {
                        ponerNota();
                    }
                }
                default -> {
                    return;
                }
            }
            e.consume();
        });
        actualizar();
    }

    private static Button accion(String texto, boolean primario, Runnable accion) {
        Button b = new Button(texto);
        if (primario) {
            b.getStyleClass().add("primario");
        }
        b.setMaxWidth(Double.MAX_VALUE);
        b.setMinHeight(Region.USE_PREF_SIZE);
        b.setOnAction(e -> accion.run());
        return b;
    }

    /** Qué pidió el cajero sobre el ticket: true imprimirlo, false no, null como esté configurado. */
    public Boolean conTicket() {
        return conTicket;
    }

    private void ponerNota() {
        new NotaTicketDialogo(nota).mostrar(capas(), escrita -> {
            nota = escrita;
            Controles.mostrarMensaje(notaPuesta, nota.isEmpty() ? null : "Nota: " + nota);
            monto.requestFocus();
        });
    }

    private MetodoPago metodo() {
        return (MetodoPago) metodos.getSelectedToggle().getUserData();
    }

    /** ¿Se ofrece fiar? Solo con el permiso y si el jefe ya autorizó a algún cliente. */
    private static boolean seFia() {
        try {
            return Contenedor.permisos().deLaSesion().contains(Permiso.FIADO)
                    && Contenedor.fiado().cuentas().stream().anyMatch(Cuenta::sePuedeFiar);
        } catch (RuntimeException e) {
            e.printStackTrace(); // sin fiado se puede seguir cobrando
            return false;
        }
    }

    private void elegirCliente() {
        try {
            limpiarError();
            // Si cierra sin elegir a nadie, no se queda en «Fiado» sin saber a quién
            new CuentasDialogo(true).alCerrar(() -> Platform.runLater(() -> {
                if (cliente == null) {
                    metodos.selectToggle(metodos.getToggles().get(0));
                }
            })).mostrar(capas(), c -> {
                cliente = c;
                // Lo ya agregado sigue a nombre del cliente nuevo
                pagos.replaceAll(p -> p.metodo() == MetodoPago.FIADO
                        ? new Pago(MetodoPago.FIADO, p.montoCentavos(), c.nombre()) : p);
                prepararReferencia();
                actualizar();
            });
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
    }

    /** La referencia solo aplica a tarjeta (4 dígitos) y transferencia (folio); fiado lleva al cliente. */
    private void prepararReferencia() {
        MetodoPago m = metodo();
        referencia.clear();
        boolean conReferencia = m == MetodoPago.TARJETA || m == MetodoPago.TRANSFERENCIA;
        referencia.setVisible(conReferencia);
        referencia.setManaged(conReferencia);
        boolean fiado = m == MetodoPago.FIADO && cliente != null;
        filaCliente.setVisible(fiado);
        filaCliente.setManaged(fiado);
        if (fiado) {
            aQuien.setText("Se le fía a " + cliente.nombre() + ". "
                    + (cliente.debeCentavos() == 0 ? "No debe nada" : "Debe " + Dinero.formato(cliente.debeCentavos()))
                    + (cliente.limiteCentavos() == null ? "."
                            : " y se le puede fiar " + Dinero.formato(cliente.disponibleCentavos()) + "."));
        }
        referencia.setPromptText(m == MetodoPago.TARJETA
                ? "Últimos 4 dígitos de la tarjeta (opcional)" : "Folio de la transferencia (opcional)");
        monto.requestFocus();
    }

    /**
     * Cobra con lo escrito en «Pagó Con». Si con eso no se cubre el total, queda como un pago más y se sigue con lo que
     * falta.
     */
    private void cobrar(Boolean imprimir) {
        if (cobrada) {
            return; // una tecla repetida mientras se cierra
        }
        conTicket = imprimir;
        if (!VentaService.calcularCobro(total, pagos).completo() && (!agregar()
                || !VentaService.calcularCobro(total, pagos).completo())) {
            return;
        }
        finalizar();
    }

    /** Agrega lo escrito como un pago (vacío = lo que falta). @return true si se agregó */
    private boolean agregar() {
        monto.requestFocus();
        try {
            limpiarError();
            EstadoCobro actual = VentaService.calcularCobro(total, pagos);
            if (actual.completo()) {
                error("Ya está cubierto el total: revisa el cambio y cobra.");
                return false;
            }
            long centavos = monto.getText().isBlank()
                    ? actual.restanteCentavos()
                    : Dinero.aCentavos(monto.getText());
            if (metodo() == MetodoPago.FIADO && cliente == null) {
                elegirCliente();
                return false;
            }
            List<Pago> nuevos = new ArrayList<>(pagos);
            nuevos.add(new Pago(metodo(), centavos, metodo() == MetodoPago.FIADO ? cliente.nombre() : referencia.getText()));
            VentaService.calcularCobro(total, nuevos); // valida con las reglas del servicio antes de aceptarlo
            pagos.add(nuevos.get(nuevos.size() - 1));
            referencia.clear();
            actualizar();
            return true;
        } catch (IllegalArgumentException e) {
            error("Escribe el monto en pesos, por ejemplo 200 o 150.50.");
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
        return false;
    }

    private void quitarUltimo() {
        if (!pagos.isEmpty()) {
            pagos.remove(pagos.size() - 1);
            actualizar();
        }
        monto.requestFocus();
    }

    /** Tras agregar o quitar un pago: la lista, y «Pagó Con» con lo que falta, seleccionado para escribir encima. */
    private void actualizar() {
        lista.getItems().setAll(pagos);
        boolean hayPagos = !pagos.isEmpty();
        lista.setPrefHeight((2.6 * Math.min(3, pagos.size()) + 0.4) * ayudaEnter.getFont().getSize());
        lista.setVisible(hayPagos); // casi siempre es un solo pago: la lista aparece al combinar
        lista.setManaged(hayPagos);
        quitar.setVisible(hayPagos);
        quitar.setManaged(hayPagos);
        EstadoCobro estado = VentaService.calcularCobro(total, pagos);
        agregar.setDisable(estado.completo());
        monto.setText(estado.completo() ? "" : enPesos(estado.restanteCentavos()));
        monto.selectAll();
        mostrarCifras();
    }

    private static String enPesos(long centavos) {
        return centavos / 100 + "." + String.format("%02d", centavos % 100);
    }

    /** Falta y cambio contando lo que se va escribiendo, y qué hará Enter. */
    private void mostrarCifras() {
        EstadoCobro estado = VentaService.calcularCobro(total, pagos);
        if (!estado.completo()) {
            try {
                List<Pago> conLoEscrito = new ArrayList<>(pagos);
                conLoEscrito.add(new Pago(metodo(), monto.getText().isBlank() ? estado.restanteCentavos()
                        : Dinero.aCentavos(monto.getText()), ""));
                estado = VentaService.calcularCobro(total, conLoEscrito);
            } catch (IllegalArgumentException | ValidacionException e) {
                // A medio escribir, o no es válido: se queda lo que hay; al cobrar se dice qué corregir
            }
        }
        restante.setText(Dinero.formato(estado.restanteCentavos()));
        cambio.setText(Dinero.formato(estado.cambioCentavos()));
        for (Label l : List.of(falta, restante)) {
            l.setVisible(!estado.completo());
            l.setManaged(!estado.completo());
        }
        if (!estado.completo()) {
            ayudaEnter.setText("Enter agrega este pago y sigue con lo que falta.");
        } else if (estado.cambioCentavos() > CAMBIO_GRANDE) {
            ayudaEnter.setText("Enter pide confirmar el cambio.");
        } else {
            ayudaEnter.setText("Enter cobra.");
        }
    }

    private void finalizar() {
        limpiarError();
        long cambioCentavos = VentaService.calcularCobro(total, pagos).cambioCentavos();
        if (cambioCentavos > CAMBIO_GRANDE) {
            // Casi siempre es un monto mal escrito (1000 en vez de 100): el foco queda en «Corregir»
            long efectivo = pagos.stream().filter(p -> p.metodo() == MetodoPago.EFECTIVO)
                    .mapToLong(Pago::montoCentavos).sum();
            new ConfirmacionDialogo("¿Dar " + Dinero.formato(cambioCentavos) + " de cambio?",
                    "Total: " + Dinero.formato(total) + ". Efectivo recibido: " + Dinero.formato(efectivo)
                            + ". Revisa que el monto recibido esté bien escrito.", "Dar el cambio")
                    .conFocoEnCorregir()
                    .alCorregir(this::corregirUltimoPago)
                    .mostrar(capas(), ok -> registrar(null));
            return;
        }
        registrar(null);
    }

    /**
     * «Corregir» el cambio grande: se quita el último pago (el que lo causó) y su monto queda escrito y seleccionado
     * para reescribirlo; los demás pagos se conservan.
     */
    private void corregirUltimoPago() {
        if (pagos.isEmpty()) {
            return;
        }
        Pago quitado = pagos.remove(pagos.size() - 1);
        metodos.getToggles().stream().filter(t -> t.getUserData() == quitado.metodo()).findFirst()
                .ifPresent(metodos::selectToggle);
        actualizar();
        long c = quitado.montoCentavos();
        monto.setText(enPesos(c));
        ayudaEnter.setText("Se quitó el pago de " + Dinero.formato(c) + ": escribe el monto correcto y presiona Enter.");
        Platform.runLater(() -> {
            monto.requestFocus();
            monto.selectAll();
        });
    }

    /** Cambio a partir del cual se pide confirmar ($500.00). */
    static final long CAMBIO_GRANDE = 50_000;

    /** @param sobreLimite autorización del jefe para fiar más del límite, o null */
    private void registrar(Autorizacion sobreLimite) {
        VentaCobrada venta;
        try {
            limpiarError();
            if (ticket.totalCentavos() != total) {
                // Defensa: el ticket no debería cambiar con el cobro abierto (la pantalla de abajo está bloqueada)
                error("El ticket cambió mientras cobrabas. Cierra y vuelve a abrir el cobro.");
                return;
            }
            venta = Contenedor.ventas().cobrar(ticket, List.copyOf(pagos), cliente == null ? null : cliente.clienteId(),
                    sobreLimite, nota);
        } catch (FiadoService.LimiteFiadoException e) {
            // Se le pasa del límite: el jefe decide aquí mismo; si no, se cambia el pago
            new AutorizacionDialogo(Operacion.FIAR_DE_MAS, e.getMessage()).mostrar(capas(), this::registrar);
            return;
        } catch (VentaService.TomaPerdidaException e) {
            cerrarConAviso(e.getMessage()); // el ticket ya se descartó: nada que cobrar aquí
            return;
        } catch (ValidacionException e) {
            error(e.getMessage());
            return;
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola; la transacción se deshizo
            error("No se pudo cobrar por un problema técnico; la venta no se registró. Vuelve a intentarlo.");
            return;
        }
        cobrada = true;
        aceptar(venta); // fuera del try: la venta ya quedó registrada, lo que siga no es un fallo al cobrar
    }

    @Override
    protected Node enfoqueInicial() {
        return monto;
    }
}
