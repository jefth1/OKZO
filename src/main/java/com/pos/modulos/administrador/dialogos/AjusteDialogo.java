package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Inventario.CambioExistencia;
import com.pos.core.model.Inventario.MotivoAjuste;
import com.pos.core.model.Producto;
import com.pos.core.service.InventarioService;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.modulos.administrador.dialogos.Campos.CampoInvalido;
import com.pos.modulos.comun.Dialogo;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Ajuste de existencia: merma (cuánto se perdió) o conteo físico (cuánto hay realmente). Muestra
 * en qué cifra quedará antes de guardar; el ajuste queda en la bitácora.
 */
public class AjusteDialogo extends Dialogo<CambioExistencia> {

    private final Producto producto;
    private final ToggleGroup motivo = new ToggleGroup();
    private final TextField valor = new TextField();
    private final Label etiquetaValor = new Label();
    private final Label queda = new Label();
    private final TextField nota = new TextField();

    public AjusteDialogo(Producto producto) {
        super("Ajustar existencia");
        this.producto = producto;
        Label que = new Label(producto.nombre() + " · existencia actual: " + producto.unidad().formato(producto.existencia()));
        que.getStyleClass().add("subtitulo");
        que.setWrapText(true);

        HBox chips = new HBox();
        chips.getStyleClass().add("fila");
        for (MotivoAjuste m : MotivoAjuste.values()) {
            ToggleButton b = new ToggleButton(m.etiqueta());
            b.getStyleClass().add("chip");
            b.setUserData(m);
            b.setToggleGroup(motivo);
            chips.getChildren().add(b);
        }
        Controles.evitarDeseleccion(motivo);
        motivo.selectToggle(motivo.getToggles().get(0));
        motivo.selectedToggleProperty().addListener((o, a, n) -> {
            actualizarTextos();
            valor.requestFocus();
        });

        valor.setPromptText(Campos.ejemploCantidad(producto.unidad()));
        valor.textProperty().addListener((o, a, n) -> actualizarQueda());
        etiquetaValor.setLabelFor(valor);
        queda.getStyleClass().add("texto-suave");
        nota.setPromptText("Por ejemplo: caducado, roto (opcional)");
        nota.setTextFormatter(new javafx.scene.control.TextFormatter<String>(c ->
                c.getControlNewText().length() <= InventarioService.MAX_NOTA ? c : null));
        for (TextField campo : List.of(valor, nota)) {
            campo.setOnAction(e -> guardar());
        }
        VBox campoValor = new VBox(etiquetaValor, valor, queda);
        campoValor.getStyleClass().add("campo-formulario");
        cuerpo.getChildren().addAll(que, Campos.campo("Motivo", chips), campoValor, Campos.campo("Nota", nota));
        actualizarTextos();
        botonCancelar();
        boton("Guardar ajuste  Enter", true, this::guardar);
    }

    private MotivoAjuste motivoElegido() {
        return (MotivoAjuste) motivo.getSelectedToggle().getUserData();
    }

    private void actualizarTextos() {
        etiquetaValor.setText(motivoElegido() == MotivoAjuste.MERMA
                ? "¿Cuánto se perdió?" : "¿Cuánto hay en el anaquel? (lo que contaste)");
        actualizarQueda();
    }

    private void actualizarQueda() {
        try {
            long v = producto.unidad().leer(valor.getText());
            long despues = motivoElegido() == MotivoAjuste.MERMA ? producto.existencia() - v : v;
            queda.setText("Quedará en " + producto.unidad().formato(despues) + ".");
        } catch (IllegalArgumentException e) {
            queda.setText(" ");
        }
    }

    private void guardar() {
        try {
            limpiarError();
            if (valor.getText().isBlank()) {
                throw new CampoInvalido(valor, motivoElegido() == MotivoAjuste.MERMA
                        ? "Escribe cuánto se perdió." : "Escribe cuánto contaste (puede ser 0).");
            }
            long v = Campos.leerCantidad(valor, producto.unidad(), "la cantidad");
            aceptar(Contenedor.inventario().ajustar(producto.id(), motivoElegido(), v, nota.getText()));
        } catch (CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return valor;
    }
}
