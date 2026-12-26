package com.pos.modulos.administrador.dialogos;

import com.pos.core.model.Unidad;
import com.pos.core.util.Codigos;
import com.pos.core.util.Dinero;
import java.math.BigDecimal;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Ayudas de los formularios: etiqueta sobre el campo, lectura de montos y cantidades. */
public final class Campos {

    private Campos() {
    }

    /** Un dato del formulario: etiqueta arriba, control abajo (y una ayuda opcional debajo). */
    public static VBox campo(String etiqueta, Node control, Label ayuda) {
        Label titulo = new Label(etiqueta);
        titulo.setLabelFor(control);
        VBox caja = new VBox(titulo, control);
        caja.getStyleClass().add("campo-formulario");
        if (ayuda != null) {
            ayuda.getStyleClass().add("texto-suave");
            ayuda.setWrapText(true);
            caja.getChildren().add(ayuda);
        }
        return caja;
    }

    public static VBox campo(String etiqueta, Node control) {
        return campo(etiqueta, control, null);
    }

    /** "12.50" (sin signo de pesos ni comas): cómodo para editar y se vuelve a leer igual. */
    public static String montoParaEditar(long centavos) {
        return BigDecimal.valueOf(centavos, 2).toPlainString();
    }

    /** "12" en piezas o "2.5" en kilos, sin la abreviatura (se vuelve a leer con {@link Unidad#leer}). */
    public static String cantidadParaEditar(Unidad unidad, long milesimas) {
        return BigDecimal.valueOf(milesimas, 3).stripTrailingZeros().toPlainString();
    }

    /** Ejemplo para el campo según la unidad. */
    public static String ejemploCantidad(Unidad unidad) {
        return unidad == Unidad.PIEZA ? "Piezas: 12, o 3x24 si son cajas" : "Kilos, por ejemplo 2.5";
    }

    /**
     * Monto en centavos; vacío = {@code siVacio} (null si es obligatorio).
     *
     * @throws CampoInvalido con qué escribir, para señalar el campo
     */
    public static long leerMonto(TextField campo, String que, Long siVacio) {
        String texto = campo.getText().trim();
        if (texto.isEmpty()) {
            if (siVacio == null) {
                throw new CampoInvalido(campo, "Escribe " + que + ".");
            }
            return siVacio;
        }
        try {
            return Dinero.aCentavos(texto);
        } catch (IllegalArgumentException e) {
            throw new CampoInvalido(campo, "Revisa " + que + ": en pesos, con punto para los centavos (por ejemplo 18.50).");
        }
    }

    /** Cantidad en milésimas; vacío = 0. @throws CampoInvalido si no se entiende */
    public static long leerCantidad(TextField campo, Unidad unidad, String que) {
        String texto = campo.getText().trim();
        if (texto.isEmpty()) {
            return 0;
        }
        try {
            return unidad.leer(texto);
        } catch (IllegalArgumentException e) {
            throw new CampoInvalido(campo, "Revisa " + que + ": " + (unidad == Unidad.PIEZA
                    ? "piezas enteras, por ejemplo 12." : "kilos con punto, por ejemplo 2.5."));
        }
    }

    /** Con un número mal tecleado el lector nunca encontraría el producto. Null si el código está bien o es el de antes. */
    public static String dudaDeCodigo(TextField campo, String antes) {
        String codigo = campo.getText().trim();
        return codigo.equals(antes) || Codigos.cuadra(codigo) ? null
                : "El código no cuadra: quizá se tecleó mal un número. Escanéalo o revísalo.";
    }

    /** Un campo con un valor que no se entiende: el diálogo lo señala y le pone el foco. */
    public static final class CampoInvalido extends RuntimeException {

        public final TextField campo;

        public CampoInvalido(TextField campo, String mensaje) {
            super(mensaje, null, false, false);
            this.campo = campo;
        }
    }
}
