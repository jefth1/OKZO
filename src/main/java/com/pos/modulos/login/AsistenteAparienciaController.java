package com.pos.modulos.login;

import com.pos.app.Contenedor;
import com.pos.app.Navegador;
import com.pos.core.model.Usuario;
import com.pos.core.session.Sesion;
import com.pos.core.tema.Apariencia;
import com.pos.core.tema.EscenaOcaso;
import com.pos.core.tema.Estacion;
import com.pos.core.tema.Opcion;
import com.pos.core.tema.Opciones.Densidad;
import com.pos.core.tema.Opciones.ModoColor;
import com.pos.core.tema.Opciones.ModoPantalla;
import com.pos.core.tema.Opciones.Navegacion;
import com.pos.core.tema.Opciones.TamanoLetra;
import com.pos.core.util.Controles;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/**
 * Asistente de apariencia personal. Trabaja sobre una copia ({@link #actual}) que se
 * previsualiza en vivo y solo se guarda al presionar "Guardar y entrar".
 */
public class AsistenteAparienciaController {

    private static final double ANCHO_MINIATURA = 210;
    private static final double ALTO_MINIATURA = 110;

    @FXML private Label titulo;
    @FXML private FlowPane estaciones;
    @FXML private FlowPane opcionesModo;
    @FXML private FlowPane opcionesLetra;
    @FXML private FlowPane opcionesDensidad;
    @FXML private FlowPane opcionesPantalla;
    @FXML private FlowPane opcionesNavegacion;
    @FXML private VBox seccionNavegacion;

    /** Miniaturas de las estaciones: se re-tiñen al cambiar entre claro y oscuro. */
    private final List<EscenaOcaso> miniaturas = new ArrayList<>();
    private Usuario usuario;
    private Apariencia actual;

    @FXML
    private void initialize() {
        usuario = Sesion.usuario();
        actual = Sesion.apariencia();
        titulo.setText(usuario.nombre() + ", ajusta OKZO a tu gusto");
        seccionNavegacion.setVisible(usuario.esJefe());
        seccionNavegacion.setManaged(usuario.esJefe());
        construirOpciones();
    }

    /** (Re)crea todas las opciones marcando las de {@link #actual}. */
    private void construirOpciones() {
        construirEstaciones();
        elegir(opcionesModo, ModoColor.values(), actual.modo(), m -> cambiar(actual.conModo(m)));
        elegir(opcionesLetra, TamanoLetra.values(), actual.letra(), l -> cambiar(actual.conLetra(l)));
        elegir(opcionesDensidad, Densidad.values(), actual.densidad(), d -> cambiar(actual.conDensidad(d)));
        elegir(opcionesPantalla, ModoPantalla.values(), actual.pantalla(), p -> cambiar(actual.conPantalla(p)));
        elegir(opcionesNavegacion, Navegacion.values(), actual.navegacion(), n -> cambiar(actual.conNavegacion(n)));
    }

    private void construirEstaciones() {
        ToggleGroup grupo = new ToggleGroup();
        Controles.evitarDeseleccion(grupo);
        miniaturas.clear();
        estaciones.getChildren().clear();

        for (Estacion e : Estacion.values()) {
            EscenaOcaso miniatura = new EscenaOcaso(e, actual.modo());
            miniatura.setMinSize(ANCHO_MINIATURA, ALTO_MINIATURA);
            miniatura.setPrefSize(ANCHO_MINIATURA, ALTO_MINIATURA);
            miniaturas.add(miniatura);

            Label nombre = new Label(e.etiqueta());
            nombre.getStyleClass().add("subtitulo");
            Label descripcion = new Label(e.descripcion());
            descripcion.getStyleClass().add("texto-suave");
            VBox textos = new VBox(2, nombre, descripcion);
            textos.getStyleClass().add("contenido");

            ToggleButton tarjeta = new ToggleButton();
            tarjeta.setGraphic(new VBox(miniatura, textos));
            tarjeta.getStyleClass().add("tarjeta-estacion");
            tarjeta.setToggleGroup(grupo);
            tarjeta.setSelected(e == actual.estacion());
            tarjeta.setOnAction(ev -> cambiar(actual.conEstacion(e)));
            estaciones.getChildren().add(tarjeta);
        }
    }

    /** Llena una fila de botones de elección (uno por valor del enum). */
    private <E extends Enum<E> & Opcion> void elegir(FlowPane caja, E[] valores, E elegido, Consumer<E> alElegir) {
        ToggleGroup grupo = new ToggleGroup();
        Controles.evitarDeseleccion(grupo);
        caja.getChildren().clear();
        for (E valor : valores) {
            ToggleButton boton = new ToggleButton(valor.etiqueta());
            boton.getStyleClass().add("chip");
            boton.setToggleGroup(grupo);
            boton.setSelected(valor == elegido);
            boton.setOnAction(e -> alElegir.accept(valor));
            caja.getChildren().add(boton);
        }
    }

    /** Aplica el cambio a la vista previa (toda la pantalla) sin guardarlo todavía. */
    private void cambiar(Apariencia nueva) {
        boolean cambioDeModo = nueva.modo() != actual.modo();
        actual = nueva;
        Navegador.previsualizar(actual);
        if (cambioDeModo) {
            miniaturas.forEach(m -> m.setModo(actual.modo()));
        }
    }

    @FXML
    private void restablecer() {
        cambiar(Apariencia.PREDETERMINADA);
        construirOpciones();
    }

    @FXML
    private void guardar() {
        Contenedor.apariencia().guardar(usuario.id(), actual);
        Sesion.actualizarApariencia(actual);
        Navegador.entrarAlPanel();
    }
}
