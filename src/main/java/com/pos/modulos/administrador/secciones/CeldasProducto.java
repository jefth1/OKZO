package com.pos.modulos.administrador.secciones;

import com.pos.core.model.Producto;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

/** Columnas de producto con sus marcas: "Alcohol" (acento), "Por aprobar" y "Bajo" (aviso) y "Desactivado". */
final class CeldasProducto {

    private CeldasProducto() {
    }

    /** Nombre con las marcas "Alcohol", "Por aprobar" y "Desactivado". */
    static TableColumn<Producto, Producto> nombre() {
        TableColumn<Producto, Producto> c = new TableColumn<>("Producto");
        c.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue()));
        c.setSortable(false);
        c.setReorderable(false);
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Producto p, boolean vacia) {
                super.updateItem(p, vacia);
                if (vacia || p == null) {
                    setGraphic(null);
                    return;
                }
                HBox caja = new HBox(new Label(p.nombre()));
                caja.getStyleClass().add("fila");
                caja.setAlignment(Pos.CENTER_LEFT);
                if (p.esAlcohol()) {
                    caja.getChildren().add(entero(marca("Alcohol", "etiqueta-alcohol")));
                }
                if (p.porAprobar()) {
                    caja.getChildren().add(entero(marca("Por aprobar", "etiqueta-stock-bajo")));
                }
                if (!p.activo()) {
                    caja.getChildren().add(entero(marca("Desactivado", "etiqueta-inactivo")));
                }
                setGraphic(caja);
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            }
        });
        return c;
    }

    /** Existencia alineada a la derecha, con la marca "Negativo", "Agotado" o "Bajo" si hay que resurtir. */
    static TableColumn<Producto, Producto> existencia() {
        TableColumn<Producto, Producto> c = new TableColumn<>("Existencia");
        c.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue()));
        c.setSortable(false);
        c.setReorderable(false);
        c.getStyleClass().add("numero");
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Producto p, boolean vacia) {
                super.updateItem(p, vacia);
                if (vacia || p == null) {
                    setGraphic(null);
                    return;
                }
                HBox caja = new HBox();
                caja.getStyleClass().add("fila");
                caja.setAlignment(Pos.CENTER_RIGHT);
                if (p.requiereResurtir()) {
                    caja.getChildren().add(marca(p.marcaResurtir(), "etiqueta-stock-bajo"));
                }
                caja.getChildren().add(entero(new Label(p.unidad().formato(p.existencia()))));
                setGraphic(caja);
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            }
        });
        return c;
    }

    private static Label marca(String texto, String clase) {
        Label l = new Label(texto);
        l.getStyleClass().add(clase);
        return l;
    }

    /** Si falta lugar, se recorta lo de al lado y no esto. */
    private static Label entero(Label l) {
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }
}
