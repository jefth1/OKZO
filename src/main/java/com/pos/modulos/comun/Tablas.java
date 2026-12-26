package com.pos.modulos.comun;

import com.pos.core.session.Sesion;
import com.pos.core.tema.Opciones.TamanoLetra;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/** Ayudas para armar tablas con el mismo estilo en todas las pantallas. */
public final class Tablas {

    private Tablas() {
    }

    /**
     * Columna de texto calculado; {@code numero} la alinea a la derecha con cifras tabulares
     * (montos y cantidades, regla 5 de la interfaz).
     */
    public static <T> TableColumn<T, String> columna(String titulo, Function<T, String> valor, boolean numero) {
        TableColumn<T, String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(d -> new SimpleStringProperty(valor.apply(d.getValue())));
        c.setSortable(false);
        c.setReorderable(false);
        if (numero) {
            c.getStyleClass().add("numero");
        }
        return c;
    }

    /** Tabla sin columna vacía al final y con un mensaje útil cuando no hay renglones (regla 6). */
    public static <T> TableView<T> nueva(String vacio) {
        TableView<T> tabla = new TableView<>();
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        // Si los anchos mínimos (ver anchoMinimo) no caben, se pasa a ancho libre: aparece la barra
        // horizontal y ninguna columna queda fuera de alcance. Si caben, las columnas llenan el ancho.
        Runnable acomodar = () -> {
            double minimos = tabla.getVisibleLeafColumns().stream().mapToDouble(TableColumn::getMinWidth).sum();
            boolean caben = minimos + 24 <= tabla.getWidth(); // 24: barra vertical y bordes
            tabla.setColumnResizePolicy(caben ? TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN : TableView.UNCONSTRAINED_RESIZE_POLICY);
        };
        tabla.widthProperty().addListener((o, antes, ancho) -> acomodar.run());
        // «Ver más» agrega o quita columnas
        tabla.getVisibleLeafColumns().addListener((javafx.collections.ListChangeListener<TableColumn<T, ?>>) c -> acomodar.run());
        Label mensaje = new Label(vacio);
        mensaje.setWrapText(true);
        mensaje.getStyleClass().add("estado-vacio");
        tabla.setPlaceholder(mensaje);
        return tabla;
    }

    /** Lo que ocupa el aire a los lados de cada celda (base.css), en em. */
    private static final double RELLENO = 1.2;

    /**
     * Ancho mínimo de una columna en {@code em} (según la letra que eligió el usuario). Si las columnas
     * no caben, la tabla se desplaza a lo ancho en vez de cortar cifras con "…".
     */
    public static <T, C extends TableColumn<T, ?>> C anchoMinimo(C columna, double em) {
        int px = Sesion.activa() && Sesion.apariencia() != null
                ? Sesion.apariencia().letra().px() : TamanoLetra.NORMAL.px();
        double ancho = Math.ceil((em + RELLENO) * px);
        columna.setMinWidth(ancho);
        columna.setPrefWidth(ancho);
        return columna;
    }

    /**
     * Lleva el renglón a la vista con un renglón de margen arriba, después de acomodar la pantalla (un aviso
     * que aparece al guardar cambia el alto de la tabla; sin margen el encabezado taparía parte del renglón).
     * Llamar con {@code Platform.runLater}.
     */
    public static <T> void desplazarA(TableView<T> tabla, T renglon) {
        if (tabla.getScene() != null) {
            tabla.getScene().getRoot().applyCss();
            tabla.getScene().getRoot().layout();
        }
        tabla.scrollTo(Math.max(0, tabla.getItems().indexOf(renglon) - 1));
    }

    /** Cambia el mensaje de la tabla vacía (p. ej. "no hay coincidencias" en vez de "aún no hay"). */
    public static void mensajeVacio(TableView<?> tabla, String texto) {
        ((Label) tabla.getPlaceholder()).setText(texto);
    }
}
