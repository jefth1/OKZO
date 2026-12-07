package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import javafx.animation.PauseTransition;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.util.Duration;

/**
 * Búsqueda de producto por nombre o código (F2). Flechas para elegir, Enter para agregar.
 *
 * <p>La lista se actualiza {@link #ESPERA} después de la última tecla (no en cada letra). Mientras tanto la lista que
 * se ve es de un texto anterior y no vale: Enter, la flecha abajo o «Agregar» primero buscan el texto actual en el
 * acto, así nunca se agrega un producto de una búsqueda vieja.
 */
public class BusquedaDialogo extends Dialogo<Producto> {

    /** Pausa tras la última tecla antes de buscar. */
    static final Duration ESPERA = Duration.millis(150);

    private final TextField texto = new TextField();
    private final ListView<Producto> resultados = new ListView<>();
    private final PauseTransition espera = new PauseTransition(ESPERA);
    /** Texto con el que se llenó la lista; si no es el del campo, la lista no vale. */
    private String buscado = "";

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
        espera.setOnFinished(e -> asegurarVigente());
        texto.textProperty().addListener((obs, antes, ahora) -> espera.playFromStart());
        // Flecha abajo pasa a la lista; Enter en el texto toma el primero (de la búsqueda del texto actual)
        texto.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN) {
                asegurarVigente();
                if (!resultados.getItems().isEmpty()) {
                    resultados.requestFocus();
                    resultados.getSelectionModel().selectFirst();
                }
                e.consume();
            }
        });
        texto.setOnAction(e -> {
            asegurarVigente();
            if (!texto.getText().equals(buscado)) {
                return; // la búsqueda falló: su error ya está a la vista, no se tapa con «Elige un producto»
            }
            elegir(resultados.getItems().isEmpty() ? null : resultados.getItems().get(0));
        });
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
        boton("Agregar  Enter", true, () -> {
            boolean cambio = asegurarVigente();
            if (!texto.getText().equals(buscado)) {
                return; // la búsqueda falló: su error ya está a la vista
            }
            // Si la lista se acaba de renovar, lo que estaba elegido ya no está: se toma el primero del texto actual
            elegir(cambio && !resultados.getItems().isEmpty() ? resultados.getItems().get(0)
                    : resultados.getSelectionModel().getSelectedItem());
        });
    }

    /**
     * Si la lista no es del texto actual, busca en el acto (cancela la espera).
     *
     * @return true si la lista se renovó
     */
    private boolean asegurarVigente() {
        espera.stop();
        String consulta = texto.getText() == null ? "" : texto.getText();
        if (consulta.equals(buscado)) {
            return false;
        }
        resultados.getItems().clear(); // lo de antes ya no vale, aunque la búsqueda falle
        buscado = null; // y la lista vacía no es de ningún texto: volver al anterior también busca
        intentar(() -> {
            resultados.getItems().setAll(Contenedor.catalogo().buscar(consulta));
            resultados.setPlaceholder(new Label(consulta.trim().length() < 2
                    ? "Escribe para buscar" : "Sin resultados para «" + consulta.trim() + "»"));
            buscado = consulta; // solo si funcionó: tras un fallo, Enter vuelve a intentar
        });
        return true;
    }

    @Override
    protected void alCerrarPropio() {
        espera.stop(); // una búsqueda pendiente no corre con el diálogo ya cerrado
    }

    /** Para las pruebas: ¿hay una búsqueda esperando a que pase la pausa? */
    boolean esperando() {
        return espera.getStatus() == javafx.animation.Animation.Status.RUNNING;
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
