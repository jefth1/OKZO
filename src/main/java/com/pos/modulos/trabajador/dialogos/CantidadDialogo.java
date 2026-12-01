package com.pos.modulos.trabajador.dialogos;

import com.pos.core.model.Unidad;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/**
 * Cantidad (piezas) o peso (kg con hasta 3 decimales) de un producto. Se usa al escanear un
 * producto a granel y con F3 para cambiar la cantidad del renglón elegido.
 *
 * <p>Devuelve la cantidad en milésimas.
 */
public class CantidadDialogo extends Dialogo<Long> {

    private final TextField campo = new TextField();
    private final Unidad unidad;

    /**
     * @param actual cantidad actual en milésimas (0 si es un producto nuevo)
     */
    public CantidadDialogo(String producto, Unidad unidad, long precioCentavos, long actual) {
        super(unidad == Unidad.KG ? "Peso de " + producto : "Cantidad de " + producto);
        this.unidad = unidad;
        Label precio = new Label(Dinero.formato(precioCentavos) + (unidad == Unidad.KG ? " por kg" : " por pieza"));
        precio.getStyleClass().add("texto-suave");
        campo.setPromptText(unidad == Unidad.KG ? "Kilos, por ejemplo 0.350" : "Piezas, por ejemplo 3");
        if (actual > 0) {
            campo.setText(unidad == Unidad.KG
                    ? unidad.formato(actual).replace(" kg", "")
                    : unidad.formato(actual));
            campo.selectAll();
        }
        campo.setOnAction(e -> confirmar());
        cuerpo.getChildren().addAll(precio, campo);
        botonCancelar();
        boton("Aceptar  Enter", true, this::confirmar);
    }

    private void confirmar() {
        try {
            aceptar(unidad.leer(campo.getText()));
        } catch (IllegalArgumentException e) {
            error(unidad == Unidad.KG
                    ? "Escribe el peso en kilos con punto decimal, por ejemplo 0.350."
                    : "Escribe un número entero de piezas.");
            campo.selectAll();
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return campo;
    }
}
