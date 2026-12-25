package com.pos.modulos.trabajador.dialogos;

import com.pos.core.service.TurnoService;
import com.pos.core.service.ValidacionException;
import com.pos.core.service.VentaService;
import com.pos.modulos.administrador.dialogos.Campos;
import com.pos.modulos.comun.Dialogo;
import java.util.function.BiConsumer;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/** Varios (Ins): el código y cuántas piezas, o kilos, para agregarlas de una vez. */
public class VariosDialogo extends Dialogo<Void> {

    private final TextField codigo = new TextField();
    private final TextField cantidad = new TextField();
    private final BiConsumer<String, String> agregar;

    /**
     * @param escrito lo que ya se había escrito en el código, o vacío
     * @param agregar código y cantidad; puede lanzar {@link ValidacionException} y el diálogo sigue abierto
     */
    public VariosDialogo(String escrito, BiConsumer<String, String> agregar) {
        super("Varios");
        this.agregar = agregar;
        codigo.setText(escrito);
        codigo.setPromptText("Escanea o escribe el código");
        codigo.setOnAction(e -> cantidad.requestFocus()); // el lector termina con Enter: pasa a la cantidad
        cantidad.setPromptText("Por ejemplo 5, o 3x24 para tres cajas de 24");
        cantidad.setOnAction(e -> confirmar());
        Label ayuda = new Label("También sin abrir esta ventana: escribe 5*código donde va el código.");
        ayuda.setWrapText(true);
        ayuda.getStyleClass().add("texto-suave");
        cuerpo.getChildren().addAll(Campos.campo("Código del producto", codigo),
                Campos.campo("Cantidad (kilos si va a granel)", cantidad), ayuda);
        botonCancelar();
        boton("Agregar  Enter", true, this::confirmar);
    }

    private void confirmar() {
        try {
            limpiarError();
            agregar.accept(codigo.getText(), cantidad.getText());
            aceptar(null);
        } catch (VentaService.TomaPerdidaException | TurnoService.SinTurnoException e) {
            cerrarConAviso(e.getMessage()); // ya no hay venta (o turno) donde agregar
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return codigo.getText().isEmpty() ? codigo : cantidad;
    }
}
