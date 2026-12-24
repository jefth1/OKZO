package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Fiado.Cuenta;
import com.pos.core.service.DineroService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.dialogos.Campos;
import com.pos.modulos.administrador.dialogos.Campos.CampoInvalido;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

/** El jefe corrige lo que debe un cliente: lo que ya debía en la libreta, un error o una parte que perdona. */
public class AjusteFiadoDialogo extends Dialogo<Cuenta> {

    private final Cuenta cuenta;
    private final TextField debe = new TextField();
    private final TextField motivo = new TextField();

    public AjusteFiadoDialogo(Cuenta cuenta) {
        super("Corregir lo que debe " + cuenta.nombre());
        this.cuenta = cuenta;
        Label ayuda = new Label("Úsalo para pasar lo que ya debía en tu libreta, arreglar un error o perdonar una parte. "
                + "No mete ni saca dinero de la caja. Si te está pagando, usa «Recibir abono».");
        ayuda.setWrapText(true);
        ayuda.getStyleClass().add("texto-suave");
        debe.setText(cuenta.debeCentavos() == 0 ? "" : Campos.montoParaEditar(cuenta.debeCentavos()));
        debe.setPromptText("En pesos, por ejemplo 250");
        motivo.setPromptText("Por ejemplo: lo que debía en la libreta");
        motivo.setTextFormatter(new TextFormatter<String>(c ->
                c.getControlNewText().length() <= DineroService.MAX_DETALLE ? c : null));
        debe.setOnAction(e -> motivo.requestFocus());
        motivo.setOnAction(e -> guardar());
        cuerpo.getChildren().addAll(ayuda, new Label("Hoy OKZO dice que debe " + Dinero.formato(cuenta.debeCentavos()) + "."),
                Campos.campo("¿Cuánto debe en realidad?", debe), Campos.campo("¿Por qué cambia?", motivo));
        botonCancelar();
        boton("Guardar  Enter", true, this::guardar);
    }

    private void guardar() {
        Cuenta hecha;
        try {
            limpiarError();
            hecha = Contenedor.fiado().ajustar(cuenta.clienteId(), cuenta.debeCentavos(),
                    Campos.leerMonto(debe, "cuánto debe", null), motivo.getText());
        } catch (CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
            return;
        } catch (ValidacionException e) {
            error(e.getMessage());
            return;
        } catch (RuntimeException e) {
            e.printStackTrace();
            error("No se pudo guardar por un problema técnico; no se cambió nada. Vuelve a intentarlo.");
            return;
        }
        aceptar(hecha);
    }

    @Override
    protected Node enfoqueInicial() {
        return debe;
    }
}
