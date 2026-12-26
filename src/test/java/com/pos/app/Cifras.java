package com.pos.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Labeled;
import javafx.scene.control.TableCell;
import javafx.scene.text.Text;

/** En las tablas, un nombre largo puede terminar en «…», pero una cifra o un código de barras cortados engañan a quien los lee. */
final class Cifras {

    private Cifras() {
    }

    /** Todas las cifras y los códigos de las tablas que se ven salen completos. */
    static void completas(Parent raiz) {
        for (Node n : raiz.lookupAll(".table-cell")) {
            if (n instanceof TableCell<?, ?> celda && !celda.isEmpty() && celda.getTableColumn() != null && seVe(celda)
                    && (celda.getTableColumn().getStyleClass().contains("numero")
                    || celda.getTableColumn().getText().startsWith("Código"))) {
                completo(celda, celda);
                celda.lookupAll(".label").forEach(l -> completo((Labeled) l, celda));
            }
        }
    }

    private static void completo(Labeled l, TableCell<?, ?> celda) {
        if (l.getText() != null && !l.getText().isEmpty() && l.lookup(".text") instanceof Text visto) {
            assertEquals(l.getText(), visto.getText(), "Cortado en la columna «" + celda.getTableColumn().getText() + "»");
        }
    }

    private static boolean seVe(Node n) {
        for (Node x = n; x != null; x = x.getParent()) {
            if (!x.isVisible()) {
                return false;
            }
        }
        return true;
    }
}
