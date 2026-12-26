package com.pos.core.util;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Ayudas reutilizables para controles JavaFX. */
public final class Controles {

    private Controles() {
    }

    /** Formateador que solo acepta dígitos, hasta {@code maximo} caracteres (para PIN). */
    public static TextFormatter<String> soloDigitos(int maximo) {
        String patron = "\\d{0," + maximo + "}";
        return new TextFormatter<>(cambio -> cambio.getControlNewText().matches(patron) ? cambio : null);
    }

    /** Muestra un mensaje en su etiqueta (y la hace ocupar espacio), o la oculta si el texto es null. */
    public static void mostrarMensaje(Label etiqueta, String texto) {
        boolean hay = texto != null;
        etiqueta.setText(hay ? texto : "");
        etiqueta.setVisible(hay);
        etiqueta.setManaged(hay);
    }

    /**
     * Pone el cursor en ese control. Lo que va dentro de un {@link ScrollPane} no es parte de la ventana hasta que JavaFX
     * aplica los estilos, y pedir el foco antes no hace nada: quien atiende tendría que ir por el ratón.
     *
     * @param pantalla algo de la misma pantalla que no vaya dentro del desplazable
     */
    public static void enfocar(Node pantalla, Node control) {
        if (control.getScene() == null && pantalla.getScene() != null) {
            pantalla.getScene().getRoot().applyCss();
        }
        control.requestFocus();
    }

    /** Cuánto sobresale de un control su anillo de foco (base.css), con un pixel de holgura. */
    private static final double ANILLO = 6;

    /**
     * El anillo del control elegido se dibuja por fuera de él, y lo que se desplaza recorta lo que se sale. Se le deja su lugar
     * sin mover nada de sitio: lo que el contenido se recorre hacia adentro, el desplazable lo crece hacia afuera.
     *
     * @param desplazable va dentro de un {@link VBox}, con espacio alrededor
     */
    public static void lugarParaElAnillo(ScrollPane desplazable, Region contenido) {
        contenido.setPadding(new Insets(ANILLO));
        VBox.setMargin(desplazable, new Insets(-ANILLO));
    }

    /** Desplaza el {@link ScrollPane} para que {@code nodo} quede a la vista (ScrollPane no lo hace solo al enfocar). */
    public static void desplazarHasta(ScrollPane desplazable, Node nodo) {
        Node contenido = desplazable.getContent();
        double y = contenido.sceneToLocal(nodo.localToScene(nodo.getBoundsInLocal())).getMinY();
        double sobrante = contenido.getBoundsInLocal().getHeight() - desplazable.getViewportBounds().getHeight();
        if (sobrante > 0) {
            double margen = desplazable.getViewportBounds().getHeight() * 0.15;
            desplazable.setVvalue(Math.max(0, Math.min(1, (y - margen) / sobrante)));
        }
    }

    /** Impide que un grupo de opciones quede sin ninguna elegida al volver a hacer clic en la actual. */
    public static void evitarDeseleccion(ToggleGroup grupo) {
        grupo.selectedToggleProperty().addListener((obs, anterior, nueva) -> {
            if (nueva == null && anterior != null) {
                anterior.setSelected(true);
            }
        });
    }
}
