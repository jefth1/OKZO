package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;

/** Búsqueda de producto por nombre o código (F2). Flechas para elegir, Enter para agregar. */
public class BusquedaDialogo extends Dialogo<Producto> {

    private final TextField texto = new TextField();
    private final ListView<Producto> resultados = new ListView<>();

    public BusquedaDialogo() {
        super("Buscar producto");
        tarjeta.getStyleClass().add("dialogo-ancho");
        texto.setPromptText("Escribe al menos 2 letras del nombre o del código");
        resultados.setPlaceholder(new Label("Escribe para buscar"));
        resultados.getStyleClass().add("lista-corta");
        resultados.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(Producto p, boolean vacio) {
                super.updateItem(p, vacio);
                setText(vacio || p == null ? null : p.nombre() + "   ·   " + Dinero.formato(p.precioCentavos())
                        + (p.unidad() == Unidad.KG ? " / kg" : "")
                        + (p.esAlcohol() ? "   ·   Alcohol" : "")
                        + (p.codigoBarras() == null ? "" : "   ·   " + p.codigoBarras()));
            }
        });
        texto.textProperty().addListener((obs, antes, ahora) -> buscar(ahora));
        // Flecha abajo pasa a la lista; Enter en el texto toma el primero
        texto.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN && !resultados.getItems().isEmpty()) {
                resultados.requestFocus();
                resultados.getSelectionModel().selectFirst();
                e.consume();
            }
        });
        texto.setOnAction(e -> elegir(resultados.getItems().isEmpty() ? null : resultados.getItems().get(0)));
        resultados.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                elegir(resultados.getSelectionModel().getSelectedItem());
            }
        });
        resultados.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                elegir(resultados.getSelectionModel().getSelectedItem());
            }
        });
        cuerpo.getChildren().addAll(texto, resultados);
        botonCancelar();
        boton("Agregar  Enter", true, () -> elegir(resultados.getSelectionModel().getSelectedItem()));
    }

    private void buscar(String consulta) {
        intentar(() -> {
            resultados.getItems().setAll(Contenedor.catalogo().buscar(consulta));
            resultados.setPlaceholder(new Label(consulta.trim().length() < 2
                    ? "Escribe para buscar" : "Sin resultados para «" + consulta.trim() + "»"));
        });
    }

    private void elegir(Producto p) {
        if (p == null) {
            error("Elige un producto de la lista.");
            return;
        }
        aceptar(p);
    }

    @Override
    protected Node enfoqueInicial() {
        return texto;
    }
}
