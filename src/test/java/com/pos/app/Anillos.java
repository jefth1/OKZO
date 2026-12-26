package com.pos.app;

import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ScrollPane;

/**
 * El anillo que marca el control elegido se dibuja por fuera de él, y lo que se desplaza recorta lo que se sale: si no se le deja
 * lugar, a quien trabaja con el teclado le sale cortado justo lo que le dice dónde está.
 */
final class Anillos {

    /** Cuánto sobresale del control (base.css: a 4 px, con una línea de 2). */
    private static final double SOBRESALE = 5;

    private Anillos() {
    }

    /** A cada control que se puede elegir dentro de algo que se desplaza le cabe su anillo. */
    static void completos(Parent raiz) {
        raiz.layout(); // las barras de desplazamiento se acomodan durante el primer acomodo
        for (Node n : raiz.lookupAll(".scroll-pane")) {
            if (n instanceof ScrollPane s && s.getContent() instanceof Parent contenido && Nodos.seVe(s)
                    && s.lookup(".viewport") != null) {
                Bounds vista = enPantalla(s.lookup(".viewport"));
                boolean cabeAlto = contenido.getLayoutBounds().getHeight() <= vista.getHeight() + 0.5;
                boolean cabeAncho = contenido.getLayoutBounds().getWidth() <= vista.getWidth() + 0.5;
                for (Node c : Nodos.todos(contenido, ".button", ".toggle-button", ".text-input", ".combo-box")) {
                    if (c.isFocusTraversable() && Nodos.seVe(c) && Nodos.desplazableDe(c) == s) {
                        Bounds b = enPantalla(c);
                        assertTrue(!cabeAncho || b.getMinX() - SOBRESALE >= vista.getMinX()
                                && b.getMaxX() + SOBRESALE <= vista.getMaxX(), "Anillo cortado a los lados: " + c);
                        assertTrue(!cabeAlto || b.getMinY() - SOBRESALE >= vista.getMinY()
                                && b.getMaxY() + SOBRESALE <= vista.getMaxY(), "Anillo cortado arriba o abajo: " + c);
                    }
                }
            }
        }
    }

    private static Bounds enPantalla(Node n) {
        return n.localToScene(n.getLayoutBounds());
    }
}
