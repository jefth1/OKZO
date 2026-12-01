package com.pos.modulos.trabajador.dialogos;

import com.pos.core.model.Unidad;
import com.pos.core.service.ValidacionException;
import com.pos.core.service.TurnoService;
import com.pos.core.service.VentaService;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import java.util.function.LongConsumer;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/**
 * Cantidad (piezas) o peso (kg con hasta 3 decimales) de un producto: al escanear un granel y con F3.
 *
 * <p>El cambio se <b>aplica con el diálogo abierto</b> ({@code aplicar}, que llama al servicio): si el
 * servicio lo rechaza por algo corregible (peso 0, máximo de piezas…), el diálogo sigue abierto con lo
 * capturado. Solo se cierra al aplicarse, o con aviso si la venta ya no es de esta pantalla.
 * Devuelve la cantidad aplicada en milésimas.
 */
public class CantidadDialogo extends Dialogo<Long> {

    private final TextField campo = new TextField();
    private final Unidad unidad;
    private final LongConsumer aplicar;

    /**
     * @param actual  cantidad actual en milésimas (0 si es un producto nuevo)
     * @param aplicar acción del servicio con la cantidad leída; puede lanzar {@link ValidacionException}
     */
    public CantidadDialogo(String producto, Unidad unidad, long precioCentavos, long actual, LongConsumer aplicar) {
        super(unidad == Unidad.KG ? "Peso de " + producto : "Cantidad de " + producto);
        this.unidad = unidad;
        this.aplicar = aplicar;
        Label precio = new Label(Dinero.formato(precioCentavos) + (unidad == Unidad.KG ? " por kg" : " por pieza"));
        precio.getStyleClass().add("texto-suave");
        campo.setPromptText(unidad == Unidad.KG ? "Kilos, por ejemplo 0.350" : "Piezas, por ejemplo 3");
        if (actual > 0) {
            campo.setText(unidad == Unidad.KG ? unidad.formato(actual).replace(" kg", "") : unidad.formato(actual));
            campo.selectAll();
        }
        campo.setOnAction(e -> confirmar());
        cuerpo.getChildren().addAll(precio, campo);
        botonCancelar();
        boton("Aceptar  Enter", true, this::confirmar);
    }

    private void confirmar() {
        long cantidad;
        try {
            cantidad = unidad.leer(campo.getText());
        } catch (IllegalArgumentException e) {
            error(unidad == Unidad.KG
                    ? "Escribe el peso en kilos con punto decimal, por ejemplo 0.350."
                    : "Escribe un número entero de piezas.");
            campo.selectAll();
            return;
        }
        try {
            limpiarError();
            aplicar.accept(cantidad);
            aceptar(cantidad);
        } catch (VentaService.TomaPerdidaException | TurnoService.SinTurnoException e) {
            cerrarConAviso(e.getMessage()); // ya no hay venta (o turno) en que aplicar el cambio
        } catch (ValidacionException e) {
            error(e.getMessage()); // corregible: se queda abierto con lo capturado
            campo.selectAll();
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return campo;
    }
}
