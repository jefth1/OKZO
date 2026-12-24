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
import javafx.geometry.HPos;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.GridPane;

/**
 * Cobro (F12) con pagos combinados. Las cifras (restante y cambio) salen de
 * {@link VentaService#calcularCobro}: las mismas reglas que aplica el servicio al cobrar.
 *
 * <p>Enter con el monto vacío = pagar lo que falta con el método elegido (efectivo exacto en un paso).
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
    private final Button finalizar;
    private final Button quitar;
    private final Button agregar;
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
        for (MetodoPago m : MetodoPago.values()) {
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
            actualizarAyuda();
            if (n != null && metodo() == MetodoPago.FIADO && cliente == null) {
                elegirCliente();
            }
        });
        aQuien.setWrapText(true);
        aQuien.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(aQuien, Priority.ALWAYS);
        filaCliente.getStyleClass().add("fila");
        filaCliente.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        cambiarCliente.setMinWidth(Region.USE_PREF_SIZE);
        cambiarCliente.setOnAction(e -> elegirCliente());

        monto.setPromptText("Monto (vacío = lo que falta)");
        monto.setOnAction(e -> agregar(true));
        referencia.setOnAction(e -> agregar(true));
        ayudaEnter.getStyleClass().add("texto-suave");
        ayudaEnter.setWrapText(true);
        monto.textProperty().addListener((o, a, n) -> actualizarAyuda());
        agregar = new Button("Agregar pago");
        agregar.setOnAction(e -> agregar(false)); // el botón solo agrega: el cajero revisa y luego finaliza
        HBox filaMonto = new HBox(monto, agregar);
        filaMonto.getStyleClass().add("fila");
        HBox.setHgrow(monto, Priority.ALWAYS);
        prepararReferencia();

        lista.getStyleClass().add("lista-corta");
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

        GridPane cifras = new GridPane();
        cifras.getStyleClass().add("rejilla-opciones");
        ColumnConstraints derecha = new ColumnConstraints();
        derecha.setHalignment(HPos.RIGHT);
        cifras.getColumnConstraints().addAll(new ColumnConstraints(), derecha);
        cifras.addRow(0, new Label("Falta"), restante);
        cifras.addRow(1, new Label("Cambio"), cambio);
        restante.getStyleClass().add("cifra");
        cambio.getStyleClass().addAll("cifra", "cambio");

        cuerpo.getChildren().addAll(new Label("Total a cobrar"), totalEtiqueta, fila, filaCliente, filaMonto, ayudaEnter, referencia,
                lista, cifras);
        quitar = boton("Quitar último pago", false, this::quitarUltimo);
        botonCancelar();
        finalizar = boton("Finalizar venta", true, this::finalizar);
        actualizar();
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
     * Agrega un pago (monto vacío = lo que falta). Desde el teclado ({@code conEnter}), con el saldo ya
     * cubierto finaliza, y en efectivo exacto sin pagos previos agrega y finaliza en un solo Enter.
     */
    private void agregar(boolean conEnter) {
        try {
            limpiarError();
            EstadoCobro actual = VentaService.calcularCobro(total, pagos);
            if (actual.completo()) {
                if (conEnter) {
                    finalizar();
                } else {
                    error("Ya está cubierto el total: revisa el cambio y presiona «Finalizar venta».");
                }
                return;
            }
            // El cobro más común: efectivo exacto con un solo Enter (monto vacío, sin pagos previos)
            if (conEnter && pagos.isEmpty() && monto.getText().isBlank() && metodo() == MetodoPago.EFECTIVO) {
                pagos.add(new Pago(MetodoPago.EFECTIVO, actual.restanteCentavos(), ""));
                actualizar();
                finalizar();
                return;
            }
            long centavos = monto.getText().isBlank()
                    ? actual.restanteCentavos()
                    : Dinero.aCentavos(monto.getText());
            if (metodo() == MetodoPago.FIADO && cliente == null) {
                elegirCliente();
                return;
            }
            List<Pago> nuevos = new ArrayList<>(pagos);
            nuevos.add(new Pago(metodo(), centavos, metodo() == MetodoPago.FIADO ? cliente.nombre() : referencia.getText()));
            VentaService.calcularCobro(total, nuevos); // valida con las reglas del servicio antes de aceptarlo
            pagos.add(nuevos.get(nuevos.size() - 1));
            monto.clear();
            referencia.clear();
            actualizar();
        } catch (IllegalArgumentException e) {
            error("Escribe el monto en pesos, por ejemplo 200 o 150.50.");
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
        monto.requestFocus();
    }

    private void quitarUltimo() {
        if (!pagos.isEmpty()) {
            pagos.remove(pagos.size() - 1);
            actualizar();
        }
        monto.requestFocus();
    }

    private void actualizar() {
        lista.getItems().setAll(pagos);
        EstadoCobro estado = VentaService.calcularCobro(total, pagos);
        restante.setText(Dinero.formato(estado.restanteCentavos()));
        cambio.setText(Dinero.formato(estado.cambioCentavos()));
        finalizar.setDisable(!estado.completo());
        quitar.setDisable(pagos.isEmpty());
        agregar.setDisable(estado.completo());
        finalizar.setText(estado.completo() ? "Finalizar venta  Enter" : "Finalizar venta");
        actualizarAyuda();
    }

    /** Texto junto al monto con el resultado exacto de presionar Enter ahora (mismas reglas que {@link #agregar}). */
    private void actualizarAyuda() {
        EstadoCobro estado = VentaService.calcularCobro(total, pagos);
        String metodo = metodo().etiqueta();
        if (estado.completo() && estado.cambioCentavos() > CAMBIO_GRANDE) {
            ayudaEnter.setText("Enter pide confirmar el cambio de " + Dinero.formato(estado.cambioCentavos()) + ".");
        } else if (estado.completo()) {
            ayudaEnter.setText("Enter finaliza la venta.");
        } else if (pagos.isEmpty() && monto.getText().isBlank() && metodo() == MetodoPago.EFECTIVO) {
            ayudaEnter.setText("Enter con el monto vacío cobra todo en efectivo exacto.");
        } else if (monto.getText().isBlank()) {
            ayudaEnter.setText("Enter agrega lo que falta (" + Dinero.formato(estado.restanteCentavos()) + ") a "
                    + metodo + ".");
        } else {
            ayudaEnter.setText("Enter agrega el monto escrito a " + metodo + ".");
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
                    .mostrar(capas(), ok -> cobrar(null));
            return;
        }
        cobrar(null);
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
        monto.setText(c / 100 + "." + String.format("%02d", c % 100));
        ayudaEnter.setText("Se quitó el pago de " + Dinero.formato(c) + ": escribe el monto correcto y presiona Enter.");
        Platform.runLater(() -> {
            monto.requestFocus();
            monto.selectAll();
        });
    }

    /** Cambio a partir del cual se pide confirmar ($500.00). */
    static final long CAMBIO_GRANDE = 50_000;

    /** @param sobreLimite autorización del jefe para fiar más del límite, o null */
    private void cobrar(Autorizacion sobreLimite) {
        VentaCobrada cobrada;
        try {
            limpiarError();
            if (ticket.totalCentavos() != total) {
                // Defensa: el ticket no debería cambiar con el cobro abierto (la pantalla de abajo está bloqueada)
                error("El ticket cambió mientras cobrabas. Cierra y vuelve a abrir el cobro.");
                return;
            }
            cobrada = Contenedor.ventas().cobrar(ticket, List.copyOf(pagos), cliente == null ? null : cliente.clienteId(),
                    sobreLimite);
        } catch (FiadoService.LimiteFiadoException e) {
            // Se le pasa del límite: el jefe decide aquí mismo; si no, se cambia el pago
            new AutorizacionDialogo(Operacion.FIAR_DE_MAS, e.getMessage()).mostrar(capas(), this::cobrar);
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
        aceptar(cobrada); // fuera del try: la venta ya quedó registrada, lo que siga no es un fallo al cobrar
    }

    @Override
    protected Node enfoqueInicial() {
        return monto;
    }
}
