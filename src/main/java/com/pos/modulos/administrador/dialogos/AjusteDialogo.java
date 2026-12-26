package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Inventario.CambioExistencia;
import com.pos.core.model.Inventario.MotivoAjuste;
import com.pos.core.model.Inventario.Referencia;
import com.pos.core.model.Producto;
import com.pos.core.service.InventarioService;
import com.pos.core.service.InventarioService.InventarioDesactualizadoException;
import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import com.pos.modulos.administrador.dialogos.Campos.CampoInvalido;
import com.pos.modulos.comun.BotonTecla;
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
 * en qué cifra quedará antes de guardar; el ajuste queda en la bitácora. Una merma que dejaría la
 * existencia en negativo se confirma con un segundo Enter.
 *
 * <p>La existencia y el último movimiento se leen al abrir ({@link Referencia}): si al guardar
 * cambiaron, el servicio avisa y el diálogo se pone al día.
 */
public class AjusteDialogo extends Dialogo<CambioExistencia> {

    private Producto producto;
    private Referencia referencia;
    private final Label que = new Label();
    private final ToggleGroup motivo = new ToggleGroup();
    private final TextField valor = new TextField();
    private final Label etiquetaValor = new Label();
    private final Label queda = new Label();
    private final TextField nota = new TextField();

    /** @throws ValidacionException si no se puede leer el producto (el panel lo muestra) */
    public AjusteDialogo(Producto producto) {
        super("Ajustar existencia");
        que.getStyleClass().add("subtitulo");
        que.setWrapText(true);

        HBox chips = new HBox();
        chips.getStyleClass().add("fila");
        int tecla = 5; // F5, F6: como las opciones de las otras ventanas
        for (MotivoAjuste m : MotivoAjuste.values()) {
            ToggleButton b = BotonTecla.ponerEn(new ToggleButton(m.etiqueta()), "F" + tecla++);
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

        valor.textProperty().addListener((o, a, n) -> actualizarQueda());
        etiquetaValor.setLabelFor(valor);
        nota.setPromptText("Por ejemplo: caducado, roto (opcional)");
        nota.setTextFormatter(new javafx.scene.control.TextFormatter<String>(c ->
                c.getControlNewText().length() <= InventarioService.MAX_NOTA ? c : null));
        for (TextField campo : List.of(valor, nota)) {
            campo.setOnAction(e -> guardar());
        }
        VBox campoValor = new VBox(etiquetaValor, valor, queda);
        campoValor.getStyleClass().add("campo-formulario");
        cuerpo.getChildren().addAll(que, Campos.campo("Motivo", chips), campoValor, Campos.campo("Nota", nota));
        mostrar(producto, Contenedor.inventario().referencia(producto.id()));
        botonCancelar();
        boton("Guardar ajuste  Enter", true, this::guardar);
    }

    /** Pone en pantalla el producto con su existencia de este momento (al abrir o al refrescar). */
    private void mostrar(Producto p, Referencia r) {
        if (producto != null && producto.unidad() != p.unidad()) {
            valor.clear(); // lo capturado estaba en otra unidad: se vuelve a capturar
        }
        this.producto = p;
        this.referencia = r;
        que.setText(p.nombre() + " · existencia actual: " + p.unidad().formato(r.existencia()));
        valor.setPromptText(Campos.ejemploCantidad(p.unidad()));
        actualizarTextos();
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
            long despues = motivoElegido() == MotivoAjuste.MERMA ? referencia.existencia() - v : v;
            queda.getStyleClass().setAll("label", despues < 0 ? "mensaje-error" : "texto-suave");
            queda.setText("Quedará en " + producto.unidad().formato(despues) + (despues < 0 ? " (en negativo)." : "."));
        } catch (IllegalArgumentException e) {
            queda.getStyleClass().setAll("label", "texto-suave");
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
            if (!confirmado(rareza(v), valor)) {
                return;
            }
            aceptar(Contenedor.inventario().ajustar(producto.id(), producto.unidad(), motivoElegido(), v,
                    referencia, nota.getText()));
        } catch (CampoInvalido e) {
            error(e.getMessage());
            e.campo.requestFocus();
            e.campo.selectAll();
        } catch (InventarioDesactualizadoException e) {
            // Cambió la unidad o hubo movimientos: se muestra al día; el siguiente Enter confirma sobre lo nuevo
            // Con el producto y la referencia que comparó el servicio (no con una lectura posterior): si llega
            // otro movimiento antes de reintentar, se vuelve a detectar
            mostrar(e.producto(), e.referencia());
            error(e.getMessage());
            valor.requestFocus();
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
    }

    /** Un dedazo (100 en vez de 10) quedaría registrado como pérdida real o como mercancía que no existe. */
    private String rareza(long v) {
        long hay = referencia.existencia();
        if (motivoElegido() == MotivoAjuste.MERMA) {
            return hay - v >= 0 ? null : "La merma es mayor que la existencia: quedaría en "
                    + producto.unidad().formato(hay - v) + ". Revisa la cantidad.";
        }
        return EntradaDialogo.esMucho(producto.unidad(), v) && v > hay * 3 ? "Contaste " + producto.unidad().formato(v)
                + " y OKZO esperaba " + producto.unidad().formato(hay) + "." : null;
    }

    @Override
    protected Node enfoqueInicial() {
        return valor;
    }
}
