package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Fiado.Abono;
import com.pos.core.model.Fiado.Cuenta;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.dialogos.Campos;
import com.pos.modulos.administrador.dialogos.Campos.CampoInvalido;
import com.pos.modulos.comun.Dialogo;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;

/** Recibe un abono de un cliente que debe. Entrega el abono ya guardado. */
public class AbonoDialogo extends Dialogo<Abono> {

    private final Cuenta cuenta;
    private final TextField monto = new TextField();
    private final ToggleGroup metodos = new ToggleGroup();
    private final Label queda = new Label();

    public AbonoDialogo(Cuenta cuenta) {
        super("Abono de " + cuenta.nombre());
        this.cuenta = cuenta;
        Label debe = new Label("Debe " + Dinero.formato(cuenta.debeCentavos()));
        debe.getStyleClass().add("cifra");
        FlowPane formas = new FlowPane();
        formas.getStyleClass().add("opciones");
        for (MetodoPago m : List.of(MetodoPago.EFECTIVO, MetodoPago.TARJETA, MetodoPago.TRANSFERENCIA)) {
            ToggleButton b = new ToggleButton(m.etiqueta());
            b.getStyleClass().add("chip");
            b.setUserData(m);
            b.setToggleGroup(metodos);
            formas.getChildren().add(b);
        }
        Controles.evitarDeseleccion(metodos);
        metodos.selectToggle(metodos.getToggles().get(0));
        metodos.selectedToggleProperty().addListener((o, a, n) -> mostrarQueda());
        monto.setPromptText("En pesos, por ejemplo 100");
        monto.textProperty().addListener((o, a, n) -> mostrarQueda());
        monto.setOnAction(e -> guardar());
        Button todo = new Button("Todo lo que debe");
        todo.setOnAction(e -> {
            monto.setText(Campos.montoParaEditar(cuenta.debeCentavos()));
            monto.requestFocus();
            monto.end();
        });
        queda.getStyleClass().add("texto-suave");
        queda.setWrapText(true);
        cuerpo.getChildren().addAll(debe, Campos.campo("¿Cuánto abona?", monto, queda), todo,
                Campos.campo("¿Con qué paga?", formas));
        botonCancelar();
        boton("Recibir  Enter", true, this::guardar);
        mostrarQueda();
    }

    private MetodoPago metodo() {
        return (MetodoPago) metodos.getSelectedToggle().getUserData();
    }

    private void mostrarQueda() {
        String donde = metodo() == MetodoPago.EFECTIVO ? "Entra a la caja y cuenta en el corte."
                : "No entra a la caja: queda anotado aparte.";
        try {
            long resta = cuenta.debeCentavos() - Dinero.aCentavos(monto.getText());
            queda.setText((resta < 0 ? "Es más de lo que debe. " : "Quedará debiendo " + Dinero.formato(resta) + ". ") + donde);
        } catch (IllegalArgumentException e) {
            queda.setText(donde);
        }
    }

    private void guardar() {
        Abono hecho;
        try {
            limpiarError();
            hecho = Contenedor.fiado().abonar(cuenta.clienteId(), Campos.leerMonto(monto, "cuánto abona", null), metodo());
        } catch (CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
            return;
        } catch (ValidacionException e) {
            error(e.getMessage());
            monto.requestFocus();
            return;
        } catch (RuntimeException e) {
            e.printStackTrace(); // detalle técnico a la consola
            error("No se pudo anotar el abono por un problema técnico; no se cambió nada. Vuelve a intentarlo.");
            return;
        }
        aceptar(hecho); // fuera del try: ya quedó guardado
    }

    @Override
    protected Node enfoqueInicial() {
        return monto;
    }
}
