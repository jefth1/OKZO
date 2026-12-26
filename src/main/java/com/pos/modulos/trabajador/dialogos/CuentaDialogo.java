package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Fiado.Abono;
import com.pos.core.model.Fiado.Cuenta;
import com.pos.core.model.Fiado.Movimiento;
import com.pos.core.model.Fiado.Tipo;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.session.Sesion;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Impresion;
import com.pos.modulos.comun.Tablas;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;

/** Cuenta de un cliente: lo que debe, lo que se ha llevado y abonado, y desde aquí se le recibe un abono. */
public class CuentaDialogo extends Dialogo<Void> {

    private final long clienteId;
    private final Label debe = new Label();
    private final Label limite = new Label();
    private final Label hecho = new Label();
    private final TableView<Movimiento> tabla = Tablas.nueva("Todavía no se le ha fiado nada.");
    private final Button abonar;
    private final Button anular = BotonTecla.de("Anular el abono elegido  Del");
    private final Button recibo = BotonTecla.de("Imprimir recibo  Ctrl+R");
    private final boolean hayImpresora = Impresion.hayImpresora();
    private Cuenta cuenta;

    public CuentaDialogo(long clienteId) {
        super("Cuenta de " + Contenedor.fiado().cuenta(clienteId).nombre());
        this.clienteId = clienteId;
        tarjeta.getStyleClass().add("dialogo-ancho");
        debe.getStyleClass().add("cifra-grande");
        limite.getStyleClass().add("texto-suave");
        limite.setWrapText(true);
        tabla.getStyleClass().add("tabla-importacion");
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Fecha", m -> Fechas.diaYHora(m.fecha()), false), 7.7));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Qué", CuentaDialogo::que, false), 11.5));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Monto", CuentaDialogo::monto, true), 6.5));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Quedó debiendo",
                m -> m.anulado() ? "" : Dinero.formato(m.quedoCentavos()), true), 7.5));
        tabla.getColumns().add(Tablas.anchoMinimo(Tablas.columna("Quién", Movimiento::usuario, false), 6));
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> actualizarBotones());

        anular.setOnAction(e -> anular());
        recibo.setOnAction(e -> imprimirRecibo());
        FlowPane acciones = new FlowPane(anular);
        acciones.getStyleClass().add("opciones");
        if (hayImpresora) {
            acciones.getChildren().add(recibo);
        }
        if (Sesion.vigente().map(s -> s.usuario().esJefe()).orElse(false)) {
            Button corregir = BotonTecla.de("Corregir lo que debe  F4");
            corregir.setOnAction(e -> new AjusteFiadoDialogo(cuenta).mostrar(capas(), c -> {
                cargar();
                decir("Listo: ahora debe " + Dinero.formato(c.debeCentavos()) + ".");
            }));
            acciones.getChildren().add(corregir);
        }
        Controles.mostrarMensaje(hecho, null);
        hecho.getStyleClass().add("mensaje-aviso");
        hecho.setWrapText(true);
        cuerpo.getChildren().addAll(debe, limite, hecho, tabla, acciones);
        boton("Cerrar  Esc", false, this::cerrar);
        abonar = boton("Recibir abono  Enter", true, this::abonar);
        // El foco vive en la tabla: las flechas eligen un movimiento y Enter siempre recibe un abono
        tabla.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                e.consume();
                abonar();
            }
        });
        cargar();
    }

    private void decir(String texto) {
        Controles.mostrarMensaje(hecho, texto);
    }

    private void cargar() {
        cuenta = Contenedor.fiado().cuenta(clienteId);
        debe.setText(cuenta.debeCentavos() == 0 ? "No debe nada" : "Debe " + Dinero.formato(cuenta.debeCentavos()));
        limite.setText(!cuenta.sePuedeFiar() ? "Ya no se le fía: solo se le reciben abonos."
                : cuenta.limiteCentavos() == null ? "Se le fía sin límite."
                : "Se le fía hasta " + Dinero.formato(cuenta.limiteCentavos()) + ". Todavía puede llevarse "
                        + Dinero.formato(cuenta.disponibleCentavos()) + ".");
        tabla.getItems().setAll(Contenedor.fiado().movimientos(clienteId));
        abonar.setDisable(cuenta.debeCentavos() == 0);
        actualizarBotones();
    }

    private void actualizarBotones() {
        Movimiento m = tabla.getSelectionModel().getSelectedItem();
        boolean abono = m != null && m.tipo() == Tipo.ABONO && !m.anulado();
        anular.setDisable(!abono);
        recibo.setDisable(!abono);
    }

    private void abonar() {
        if (cuenta.debeCentavos() == 0) {
            return;
        }
        limpiarError();
        new AbonoDialogo(cuenta).mostrar(capas(), (Abono a) -> {
            cargar();
            decir("Abonó " + Dinero.formato(a.montoCentavos()) + (a.debeCentavos() == 0 ? ". Ya no debe nada."
                    : ". Queda debiendo " + Dinero.formato(a.debeCentavos()) + "."));
            Impresion.mandar(() -> Contenedor.tickets().alAbonar(a.movimientoId()), () -> { },
                    texto -> error("El abono sí quedó anotado. " + texto));
        });
    }

    private void anular() {
        Movimiento m = tabla.getSelectionModel().getSelectedItem();
        new AutorizacionDialogo(Operacion.ANULAR_DINERO, "Anular el abono de " + Dinero.formato(-m.montoCentavos()) + " de "
                + cuenta.nombre() + ". Vuelve a deberlo" + (m.metodo() == MetodoPago.EFECTIVO
                        ? " y el dinero sale de la cuenta de la caja." : ".")).mostrar(capas(), a -> intentar(() -> {
                            Contenedor.fiado().anularAbono(m.dineroId(), a);
                            cargar();
                            decir("Abono anulado.");
                        }));
    }

    private void imprimirRecibo() {
        limpiarError();
        long id = tabla.getSelectionModel().getSelectedItem().id();
        Impresion.mandar(() -> Contenedor.tickets().imprimirAbono(id), () -> { }, this::error);
    }

    private static String que(Movimiento m) {
        String texto = switch (m.tipo()) {
            case VENTA, DEVOLUCION -> m.tipo().etiqueta() + " · folio " + m.folio();
            case ABONO -> m.tipo().etiqueta() + (m.metodo() == null || m.metodo() == MetodoPago.EFECTIVO ? ""
                    : " · " + m.metodo().etiqueta().toLowerCase());
            case AJUSTE -> m.tipo().etiqueta() + ": " + m.detalle();
        };
        return texto + (m.anulado() ? " (anulado)" : "");
    }

    private static String monto(Movimiento m) {
        return (m.montoCentavos() < 0 ? "−" : "+") + Dinero.formato(Math.abs(m.montoCentavos()));
    }

    @Override
    protected Node enfoqueInicial() {
        return tabla;
    }
}
