package com.pos.modulos.trabajador.dialogos;

import com.pos.app.Contenedor;
import com.pos.core.model.Articulo;
import com.pos.core.model.Unidad;
import com.pos.core.util.Dinero;
import com.pos.modulos.comun.Dialogo;
import com.pos.modulos.comun.Tablas;
import javafx.animation.PauseTransition;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.util.Duration;

/**
 * Búsqueda de producto por nombre o código (F10). Flechas para elegir, Enter para agregar.
 *
 * <p>La lista se actualiza {@link #ESPERA} después de la última tecla (no en cada letra). Mientras tanto la lista que
 * se ve es de un texto anterior y no vale: Enter, la flecha abajo o «Agregar» primero buscan el texto actual en el
 * acto, así nunca se agrega un producto de una búsqueda vieja.
 */
public class BusquedaDialogo extends Dialogo<Articulo> {

    /** Pausa tras la última tecla antes de buscar. */
    static final Duration ESPERA = Duration.millis(150);

    private final TextField texto = new TextField();
    private final ListView<Articulo> resultados = new ListView<>();
    private final PauseTransition espera = new PauseTransition(ESPERA);
    /** Texto con el que se llenó la lista; si no es el del campo, la lista no vale. */
    private String buscado = "";
    /** Fila que el cajero tenía elegida antes de editar el texto: si vuelve al mismo texto, se le devuelve esa. */
    private Articulo elegidoAntesDeEditar;

    private final boolean conPaquetes;

    /** @param conPaquetes true en Caja: también ofrece el six, la caja…; false donde se elige un producto */
    public BusquedaDialogo(boolean conPaquetes) {
        super("Buscar producto");
        this.conPaquetes = conPaquetes;
        tarjeta.getStyleClass().add("dialogo-ancho");
        recibeCodigos(texto).setPromptText("Escribe al menos 2 letras del nombre o del código");
        resultados.setPlaceholder(new Label("Escribe para buscar"));
        resultados.getStyleClass().add("lista-corta");
        resultados.setCellFactory(l -> new ListCell<>() {
            {
                // Doble clic solo sobre una fila con producto (no en el espacio vacío bajo la lista)
                setOnMouseClicked(e -> {
                    if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY && e.getClickCount() == 2
                            && !isEmpty() && getItem() != null) {
                        resultados.getSelectionModel().select(getItem());
                        elegirDeLaLista();
                    }
                });
            }

            @Override
            protected void updateItem(Articulo a, boolean vacio) {
                super.updateItem(a, vacio);
                setText(vacio || a == null ? null : a.nombre() + (a.paquete() == null ? "" : " (" + a.piezas() + " piezas)")
                        + "   ·   " + Dinero.formato(a.precioCentavos())
                        + (a.producto().unidad() == Unidad.KG ? " / kg" : "")
                        + (a.producto().esAlcohol() ? "   ·   Alcohol" : "")
                        + (a.codigoBarras() == null ? "" : "   ·   " + a.codigoBarras()));
            }
        });
        espera.setOnFinished(e -> asegurarVigente());
        texto.textProperty().addListener((obs, antes, ahora) -> {
            // Lo elegido era de otro texto: ya no vale (la lista se renueva al pasar la pausa). Al empezar a editar la
            // consulta vigente se recuerda lo que había elegido en ese momento, aunque sea nada, por si el cajero
            // vuelve al mismo texto antes de la pausa; las ediciones siguientes no lo cambian
            if (java.util.Objects.equals(antes, buscado)) {
                elegidoAntesDeEditar = resultados.getSelectionModel().getSelectedItem();
            }
            resultados.getSelectionModel().clearSelection();
            espera.playFromStart();
        });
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
        Tablas.escribirBusca(resultados, texto);
        resultados.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                elegirDeLaLista();
            }
        });

        cuerpo.getChildren().addAll(texto, resultados);
        botonCancelar();
        boton("Agregar  Enter", true, this::elegirDeLaLista);
    }

    /**
     * Agregar, Enter en la lista o doble clic: toman la fila elegida solo si la lista es del texto actual. Si no lo
     * era, primero se renueva (con la primera fila elegida) y el cajero confirma otra vez: nunca se agrega un producto
     * que no vio en la lista.
     */
    private void elegirDeLaLista() {
        if (asegurarVigente()) {
            return; // la lista se acaba de renovar (o la búsqueda falló y su aviso está a la vista)
        }
        elegir(resultados.getSelectionModel().getSelectedItem());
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
            // Se escribió y se borró algo antes de la pausa: la lista sigue valiendo. Vuelve a quedar elegida la fila
            // que el cajero había elegido; si no había, la primera se resalta y se espera otra confirmación (true).
            // El recuerdo se usa una sola vez: si después desmarca la fila, no vuelve
            Articulo recordado = elegidoAntesDeEditar;
            elegidoAntesDeEditar = null;
            if (resultados.getSelectionModel().isEmpty() && !resultados.getItems().isEmpty()) {
                if (recordado != null && resultados.getItems().contains(recordado)) {
                    resultados.getSelectionModel().select(recordado);
                } else {
                    resultados.getSelectionModel().selectFirst();
                    return true;
                }
            }
            return false;
        }
        resultados.getItems().clear(); // lo de antes ya no vale, aunque la búsqueda falle
        buscado = null; // y la lista vacía no es de ningún texto: volver al anterior también busca
        try {
            resultados.getItems().setAll(Contenedor.catalogo().buscar(consulta, conPaquetes));
            resultados.setPlaceholder(new Label(consulta.trim().length() < 2
                    ? "Escribe para buscar" : "Sin resultados para «" + consulta.trim() + "»"));
            resultados.getSelectionModel().selectFirst(); // a la vista: es lo que agrega «Agregar»
            elegidoAntesDeEditar = null; // era de otra lista
            buscado = consulta; // solo si funcionó: tras un fallo, Enter vuelve a intentar
            error(null);
        } catch (com.pos.core.service.ValidacionException e) {
            error(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace(); // el detalle técnico, a la consola
            resultados.setPlaceholder(new Label("No se pudo buscar"));
            error("No se pudo buscar por un problema técnico. Presiona Enter para reintentar; si sigue, reinicia "
                    + "la aplicación.");
        }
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

    private void elegir(Articulo p) {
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
