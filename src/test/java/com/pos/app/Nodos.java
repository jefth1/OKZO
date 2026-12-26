package com.pos.app;

import java.util.LinkedHashSet;
import java.util.Set;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;

/** Lo que comparten las revisiones de las pantallas. */
final class Nodos {

    private Nodos() {
    }

    /**
     * Los que tienen alguna de esas clases. Se buscan una por una: {@code lookupAll} no entiende varias separadas por coma, no
     * encuentra nada ni avisa, y la revisión pasa sin haber mirado.
     */
    static Set<Node> todos(Node donde, String... clases) {
        Set<Node> hallados = new LinkedHashSet<>();
        for (String clase : clases) {
            hallados.addAll(donde.lookupAll(clase));
        }
        return hallados;
    }

    /** El desplazable más cercano que contiene a ese control, o null si no va dentro de ninguno. */
    static ScrollPane desplazableDe(Node n) {
        for (Node x = n.getParent(); x != null; x = x.getParent()) {
            if (x instanceof ScrollPane s) {
                return s;
            }
        }
        return null;
    }

    /** Visible de verdad: ni el control ni ninguno de sus contenedores está oculto. */
    static boolean seVe(Node n) {
        for (Node x = n; x != null; x = x.getParent()) {
            if (!x.isVisible()) {
                return false;
            }
        }
        return true;
    }
}
