package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.DiasVisita;
import com.pos.core.model.Finanzas.Compra;
import com.pos.core.model.Finanzas.Concepto;
import com.pos.core.model.Finanzas.Pago;
import com.pos.core.model.Finanzas.TipoDinero;
import com.pos.core.model.Inventario.Proveedor;
import com.pos.core.service.DineroService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.modulos.administrador.dialogos.Campos.CampoInvalido;
import com.pos.modulos.administrador.dialogos.Campos;
import com.pos.modulos.comun.BotonTecla;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Elegible;
import com.pos.modulos.comun.Impresion;
import java.time.LocalDate;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/**
 * Entrada o salida de dinero que no es una venta: pagar a un proveedor, un gasto, lo que se lleva el jefe, el cambio
 * que mete… Desde Caja siempre es del cajón; desde Dinero, el jefe elige si fue de la caja o con otro dinero.
 *
 * <p>Entrega el aviso con lo que se registró.
 */
public class DineroDialogo extends Dialogo<String> {

    /** Gastos que se ofrecen con un toque; los demás se escriben. */
    private static final int MAX_SUGERENCIAS = 6;

    private final boolean desdeCaja;
    private final ToggleGroup tipo = new ToggleGroup();
    private final ToggleGroup motivo = new ToggleGroup();
    private final FlowPane motivos = opciones();
    private final ToggleGroup origen = new ToggleGroup();
    private final ComboBox<Elegible> proveedor = new ComboBox<>();
    private final ComboBox<Elegible> quePaga = new ComboBox<>();
    private final TextField monto = new TextField();
    private final TextField detalle = new TextField();
    private final Label etiquetaDetalle = new Label();
    private final FlowPane sugerencias = opciones();
    private final Label saldo = new Label();
    private final VBox campoProveedor;
    private final VBox campoQuePaga;
    private final BotonTecla registrar;
    private List<Compra> porPagar = List.of();
    /** Efectivo que hay en la caja, o null si está cerrada. */
    private Long enCaja;

    /** @param desdeCaja true en Caja (siempre del cajón); false en el panel del jefe, que elige de dónde */
    public DineroDialogo(boolean desdeCaja) {
        this(desdeCaja, TipoDinero.SALIDA);
    }

    /** @param inicial con qué abre: Caja tiene un botón para las entradas y otro para las salidas */
    public DineroDialogo(boolean desdeCaja, TipoDinero inicial) {
        super(!desdeCaja ? "Entrada o salida de dinero" : inicial == TipoDinero.ENTRADA ? "Entrada de dinero"
                : "Salida de dinero");
        this.desdeCaja = desdeCaja;
        tarjeta.getStyleClass().add("dialogo-ancho");
        leerCaja();

        FlowPane tipos = opciones();
        for (TipoDinero t : List.of(TipoDinero.SALIDA, TipoDinero.ENTRADA)) {
            tipos.getChildren().add(opcion(t == TipoDinero.SALIDA ? "Salida: sale dinero" : "Entrada: entra dinero", t, tipo));
        }
        ver(tipos, !desdeCaja); // en Caja ya se eligió con F7 o F8
        Controles.evitarDeseleccion(tipo);
        Controles.evitarDeseleccion(motivo);
        Controles.evitarDeseleccion(origen);

        List<Proveedor> lista = Contenedor.compras().paraPagar();
        LocalDate hoy = LocalDate.now(Contenedor.reloj());
        lista.forEach(p -> proveedor.getItems().add(new Elegible(p.id(),
                p.nombre() + (DiasVisita.viene(p.diasVisita(), hoy) ? "  ·  viene hoy" : ""))));
        proveedor.setPromptText(lista.isEmpty() ? "Aún no hay proveedores" : "Elige a quién se le paga");
        proveedor.setMaxWidth(Double.MAX_VALUE);
        quePaga.setMaxWidth(Double.MAX_VALUE);
        campoProveedor = Campos.campo("Proveedor", proveedor);
        campoQuePaga = Campos.campo("¿Qué se paga?", quePaga);
        proveedor.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> cargarPorPagar());
        quePaga.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> ponerMontoDeLoPendiente());

        monto.setPromptText("En pesos, por ejemplo 350");
        monto.textProperty().addListener((o, a, n) -> mostrarSaldo());
        monto.setOnAction(e -> guardar());
        detalle.setOnAction(e -> guardar());
        detalle.setTextFormatter(new TextFormatter<String>(c ->
                c.getControlNewText().length() <= DineroService.MAX_DETALLE ? c : null));
        etiquetaDetalle.setLabelFor(detalle);
        VBox campoDetalle = new VBox(etiquetaDetalle, sugerencias, detalle);
        campoDetalle.getStyleClass().add("campo-formulario");
        for (String g : Contenedor.dinero().gastosSugeridos().stream().limit(MAX_SUGERENCIAS).toList()) {
            Button b = new Button(g);
            b.getStyleClass().add("chip");
            b.setOnAction(e -> {
                detalle.setText(g);
                (monto.getText().isBlank() ? monto : detalle).requestFocus();
            });
            sugerencias.getChildren().add(b);
        }

        FlowPane origenes = opciones();
        ToggleButton deCaja = opcion("De la caja", true, origen);
        ToggleButton otro = opcion("Con otro dinero", false, origen);
        origenes.getChildren().addAll(deCaja, otro);
        deCaja.setDisable(enCaja == null);
        origen.selectToggle(desdeCaja || enCaja != null ? deCaja : otro);
        origen.selectedToggleProperty().addListener((o, a, n) -> mostrarSaldo());
        VBox campoOrigen = Campos.campo("¿De dónde?", origenes, new Label(enCaja == null
                ? "La caja está cerrada: se anota como dinero que no pasó por el cajón."
                : "«Con otro dinero» es lo que pagas de tu bolsa o por transferencia: queda anotado, pero no cambia el corte."));
        ver(campoOrigen, !desdeCaja);

        saldo.getStyleClass().add("texto-suave");
        saldo.setWrapText(true);
        cuerpo.getChildren().addAll(tipos, Campos.campo("Motivo", motivos), campoProveedor, campoQuePaga, campoOrigen,
                Campos.campo("Monto", monto, saldo), campoDetalle);
        tipo.selectedToggleProperty().addListener((o, a, n) -> mostrarMotivos());
        motivo.selectedToggleProperty().addListener((o, a, n) -> acomodar());
        tipo.getToggles().stream().filter(t -> t.getUserData() == inicial).findFirst().ifPresent(tipo::selectToggle);

        botonCancelar();
        if (desdeCaja) {
            boton("Ver los de este turno  F9", false, () ->
                    intentar(() -> new MovimientosTurnoDialogo().alCerrar(this::refrescarCaja).mostrar(capas(), x -> { })));
        }
        registrar = boton("Registrar  Enter", true, this::guardar);
    }

    private static FlowPane opciones() {
        FlowPane f = new FlowPane();
        f.getStyleClass().add("opciones");
        return f;
    }

    private static ToggleButton opcion(String texto, Object valor, ToggleGroup grupo) {
        ToggleButton b = new ToggleButton(texto);
        b.getStyleClass().add("chip");
        b.setUserData(valor);
        b.setToggleGroup(grupo);
        return b;
    }

    private static void ver(Node nodo, boolean visible) {
        nodo.setVisible(visible);
        nodo.setManaged(visible);
    }

    /** En Caja debe haber turno abierto (si no, lo dice y no se abre); en el panel puede estar cerrada. */
    private void leerCaja() {
        if (desdeCaja || Contenedor.turnos().abierto().isPresent()) {
            enCaja = Contenedor.dinero().efectivoEnCaja();
        }
    }

    private void refrescarCaja() {
        try {
            leerCaja(); // pudo anularse un movimiento: hay otro efectivo
            mostrarSaldo();
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
    }

    private Concepto concepto() {
        Toggle t = motivo.getSelectedToggle();
        return t == null ? null : (Concepto) t.getUserData();
    }

    private void mostrarMotivos() {
        motivo.getToggles().clear();
        motivos.getChildren().clear();
        int tecla = 5; // F5, F6, F7: como las formas de pago al cobrar
        for (Concepto c : Concepto.de((TipoDinero) tipo.getSelectedToggle().getUserData())) {
            motivos.getChildren().add(BotonTecla.ponerEn(opcion(c.etiqueta(), c, motivo), "F" + tecla++));
        }
        motivo.selectToggle(motivo.getToggles().get(0));
    }

    /** Cada motivo pide lo suyo: el proveedor, en qué se gastó… */
    private void acomodar() {
        Concepto c = concepto();
        if (c == null) {
            return;
        }
        boolean deProveedor = c == Concepto.PROVEEDOR;
        ver(campoProveedor, deProveedor);
        ver(campoQuePaga, deProveedor && !porPagar.isEmpty());
        ver(sugerencias, c == Concepto.GASTO);
        if (!deProveedor) {
            monto.setDisable(false);
        } else {
            ponerMontoDeLoPendiente();
        }
        etiquetaDetalle.setText(switch (c) {
            case GASTO -> "¿En qué se gastó?";
            case OTRO_INGRESO -> "¿De qué es?";
            default -> "Nota (opcional)";
        });
        detalle.setPromptText(switch (c) {
            case PROVEEDOR -> "Por ejemplo: nota 1234";
            case GASTO -> "Elige uno de arriba o escríbelo";
            case RETIRO -> "Por ejemplo: para depositar al banco";
            case CAMBIO -> "Por ejemplo: monedas para cambio";
            case OTRO_INGRESO -> "Por ejemplo: venta de cartón";
            case ABONO -> ""; // no se ofrece aquí: se recibe desde la cuenta del cliente
        });
        mostrarSaldo();
        // Al cambiar de motivo con su tecla se sigue en lo que pide; con el ratón o las flechas el foco no se mueve
        if (foco() != null && !(foco() instanceof ToggleButton)) {
            primerCampo().requestFocus();
        }
    }

    /** Dónde está el cursor; null mientras se arma la ventana. */
    private Node foco() {
        return tarjeta.getScene() == null ? null : tarjeta.getScene().getFocusOwner();
    }

    private Node primerCampo() {
        return concepto() == Concepto.PROVEEDOR && proveedor.getValue() == null && !proveedor.getItems().isEmpty()
                ? proveedor : monto;
    }

    /** Lo que falta escribir según el motivo, o null si está completo. */
    private TextField falta() {
        return monto.getText().isBlank() ? monto
                : concepto().exigeDetalle() && detalle.getText().isBlank() ? detalle : null;
    }

    private void cargarPorPagar() {
        quePaga.getItems().clear();
        porPagar = List.of();
        Elegible p = proveedor.getValue();
        if (p != null) {
            intentar(() -> porPagar = Contenedor.compras().porPagar(p.id()));
        }
        if (!porPagar.isEmpty()) {
            quePaga.getItems().add(new Elegible(null, "Lo que trajo hoy"));
            porPagar.forEach(c -> quePaga.getItems().add(new Elegible(c.id(), "Lo que se debe del " + Fechas.dia(c.fecha())
                    + ": " + Dinero.formato(c.totalCentavos()))));
            quePaga.getSelectionModel().select(0);
        }
        ver(campoQuePaga, !porPagar.isEmpty());
        ponerMontoDeLoPendiente();
    }

    /** Lo que se debe se paga completo: el monto es el de esa compra. */
    private void ponerMontoDeLoPendiente() {
        Compra c = pendienteElegida();
        if (c != null) {
            monto.setText(Campos.montoParaEditar(c.totalCentavos()));
        } else if (monto.isDisabled()) {
            monto.clear();
        }
        monto.setDisable(c != null);
    }

    private Compra pendienteElegida() {
        Elegible e = quePaga.getValue();
        return concepto() != Concepto.PROVEEDOR || e == null || e.id() == null ? null
                : porPagar.stream().filter(c -> c.id().equals(e.id())).findFirst().orElse(null);
    }

    private boolean deLaCaja() {
        return desdeCaja || (boolean) origen.getSelectedToggle().getUserData();
    }

    private void mostrarSaldo() {
        Concepto c = concepto();
        if (c == null || !deLaCaja() || enCaja == null) {
            saldo.setText("");
            return;
        }
        String texto = "En la caja hay " + Dinero.formato(enCaja);
        try {
            long m = Dinero.aCentavos(monto.getText());
            long queda = enCaja + (c.tipo() == TipoDinero.SALIDA ? -m : m);
            texto += queda < 0 ? ": no alcanza." : "; quedarán " + Dinero.formato(queda) + ".";
        } catch (IllegalArgumentException e) {
            texto += ".";
        }
        saldo.setText(texto);
    }

    /** Enter avanza por lo que falta y, con todo escrito, registra. */
    private void guardar() {
        TextField falta = falta();
        if (falta != null && foco() != falta && foco() != registrar
                && !(concepto() == Concepto.PROVEEDOR && proveedor.getValue() == null)) {
            falta.requestFocus();
            return;
        }
        String aviso;
        try {
            limpiarError();
            Concepto c = concepto();
            Elegible p = proveedor.getValue();
            if (c == Concepto.PROVEEDOR && p == null) {
                proveedor.requestFocus();
                throw new ValidacionException(proveedor.getItems().isEmpty()
                        ? "Primero agrega al proveedor en la sección Proveedores, o anótalo como gasto."
                        : "Elige a qué proveedor se le paga.");
            }
            long m = Campos.leerMonto(monto, "el monto", null);
            boolean caja = deLaCaja();
            if (c == Concepto.PROVEEDOR) {
                Pago pago = caja ? Pago.CAJA : Pago.FUERA;
                Compra pendiente = pendienteElegida();
                Compra hecha = pendiente != null ? Contenedor.compras().pagar(pendiente.id(), pago)
                        : Contenedor.compras().registrar(p.id(), List.of(), m, pago, detalle.getText());
                aviso = "Se pagaron " + Dinero.formato(m) + " a " + hecha.proveedor() + "."
                        + (hecha.sinProductos() ? " Lo que trajo se agrega en Proveedores." : "");
            } else {
                var hecho = Contenedor.dinero().registrar(c, m, detalle.getText(), caja);
                aviso = (c.tipo() == TipoDinero.SALIDA ? "Salida de " : "Entrada de ") + Dinero.formato(m) + ": "
                        + (hecho.detalle().isEmpty() ? c.etiqueta().toLowerCase() : hecho.detalle()) + ".";
            }
        } catch (CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
            return;
        } catch (ValidacionException e) {
            error(e.getMessage());
            return;
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola
            error("No se pudo registrar por un problema técnico; no se cambió nada. Vuelve a intentarlo.");
            return;
        }
        if (deLaCaja()) {
            Impresion.abrirCajon();
        }
        aceptar(aviso); // fuera del try: ya quedó registrado
    }

    @Override
    protected Node enfoqueInicial() {
        return primerCampo();
    }
}
