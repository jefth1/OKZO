package com.pos.modulos.trabajador.dialogos;

import com.pos.core.model.Unidad;
import com.pos.core.service.ProductoService;
import com.pos.core.service.TurnoService;
import com.pos.core.service.ValidacionException;
import com.pos.core.service.VentaService;
import com.pos.core.util.Dinero;
import com.pos.modulos.administrador.dialogos.Campos;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

/** Artículo común (Ctrl+P): algo que no está en el catálogo, con su descripción, cuántos y su precio. */
public class ArticuloComunDialogo extends Dialogo<Void> {

    /** Agrega el artículo; puede lanzar {@link ValidacionException} y el diálogo sigue abierto. */
    public interface Agregar {
        void agregar(String descripcion, long cantidad, long precioCentavos);
    }

    /** Desde $1,000 lo suelto casi siempre es un punto que faltó (1250 por 12.50): se pregunta. */
    private static final long PRECIO_ALTO = 100_000;

    private final TextField descripcion = new TextField();
    private final TextField cantidad = new TextField("1");
    private final TextField precio = new TextField();
    private final Agregar agregar;

    public ArticuloComunDialogo(Agregar agregar) {
        super("Artículo común");
        this.agregar = agregar;
        Label ayuda = new Label("Para lo que no está dado de alta. Se cobra y sale en el ticket, pero no lleva existencia.");
        ayuda.setWrapText(true);
        ayuda.getStyleClass().add("texto-suave");
        descripcion.setPromptText("Por ejemplo: Dulces sueltos");
        descripcion.setTextFormatter(new TextFormatter<String>(c ->
                c.getControlNewText().length() <= ProductoService.MAX_NOMBRE ? c : null));
        precio.setPromptText("En pesos, por ejemplo 12.50");
        descripcion.setOnAction(e -> cantidad.requestFocus());
        cantidad.setOnAction(e -> precio.requestFocus());
        precio.setOnAction(e -> confirmar());
        cuerpo.getChildren().addAll(ayuda, Campos.campo("Descripción", descripcion), Campos.campo("Cantidad", cantidad),
                Campos.campo("Precio de cada uno", precio));
        botonCancelar();
        boton("Agregar  Enter", true, this::confirmar);
    }

    private void confirmar() {
        long cuantos;
        try {
            cuantos = Unidad.PIEZA.leer(cantidad.getText());
        } catch (IllegalArgumentException e) {
            error("Escribe cuántos son con un número entero.");
            cantidad.requestFocus();
            return;
        }
        long centavos;
        try {
            centavos = Dinero.aCentavos(precio.getText());
        } catch (IllegalArgumentException e) {
            error("Escribe el precio en pesos, por ejemplo 12.50.");
            precio.requestFocus();
            return;
        }
        if (!confirmado(centavos < PRECIO_ALTO ? null : "Cada uno se cobrará en " + Dinero.formato(centavos) + ".",
                precio)) {
            return;
        }
        try {
            limpiarError();
            agregar.agregar(descripcion.getText(), cuantos, centavos);
            aceptar(null);
        } catch (VentaService.TomaPerdidaException | TurnoService.SinTurnoException e) {
            cerrarConAviso(e.getMessage());
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
    }

    @Override
    protected Node enfoqueInicial() {
        return descripcion;
    }
}
