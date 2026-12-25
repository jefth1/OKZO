package com.pos.modulos.administrador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/** El precio de mayoreo de un producto: Caja lo aplica al renglón elegido con «Mayoreo» (F11). Entrega el aviso. */
public class MayoreoDialogo extends Dialogo<String> {

    private final Producto producto;
    private final TextField precio = new TextField();

    public MayoreoDialogo(Producto producto) {
        super("Mayoreo de " + producto.nombre());
        this.producto = producto;
        String por = producto.unidad() == Unidad.KG ? " por kilo" : " por pieza";
        Label explicacion = new Label("Su precio normal es " + Dinero.formato(producto.precioCentavos()) + por
                + ". En Caja se cobra a este otro precio al presionar F11 en su renglón.");
        explicacion.setWrapText(true);
        explicacion.getStyleClass().add("texto-suave");
        Long actual = Contenedor.productos().precioMayoreo(producto.id());
        if (actual != null) {
            precio.setText(Dinero.formato(actual).replace("$", "").replace(",", ""));
            precio.selectAll();
        }
        precio.setPromptText("En pesos, por ejemplo 18.50");
        precio.setOnAction(e -> guardar());
        cuerpo.getChildren().addAll(explicacion, Campos.campo("Precio de mayoreo" + por, precio));
        botonCancelar();
        if (actual != null) {
            boton("Quitar mayoreo", false, () -> cambiar(null, "«" + producto.nombre() + "» ya no tiene precio de mayoreo."));
        }
        boton("Guardar  Enter", true, this::guardar);
    }

    private void guardar() {
        long centavos;
        try {
            centavos = Dinero.aCentavos(precio.getText());
        } catch (IllegalArgumentException e) {
            error("Escribe el precio en pesos, por ejemplo 18.50.");
            precio.requestFocus();
            return;
        }
        cambiar(centavos, "Mayoreo de «" + producto.nombre() + "»: " + Dinero.formato(centavos)
                + ". En Caja se aplica con F11.");
    }

    private void cambiar(Long centavos, String aviso) {
        intentar(() -> {
            Contenedor.productos().cambiarPrecioMayoreo(producto.id(), centavos);
            aceptar(aviso);
        });
    }

    @Override
    protected Node enfoqueInicial() {
        return precio;
    }
}
