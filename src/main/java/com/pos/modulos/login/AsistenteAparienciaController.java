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
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/**
 * Asistente de apariencia personal. Trabaja sobre una copia ({@link #actual}) que se
 * previsualiza en vivo y solo se guarda al presionar "Guardar".
 *
 * <p>Dos modos: la <b>primera vez</b> que entra el usuario (Cancelar = volver al login) y
 * <b>edición</b> desde el menú con su nombre (Cancelar = volver al panel tal como estaba).
 *
 * <p>Empieza en «Guardar»: el PIN entra solo con el cuarto dígito, y el Enter que se da por costumbre después lleva a
 * trabajar con la apariencia de la tienda, no de regreso al inicio de sesión.
 */
public class AsistenteAparienciaController {

    @FXML private Label titulo;
    @FXML private FlowPane estaciones;
    @FXML private FlowPane opcionesModo;
    @FXML private FlowPane opcionesLetra;
    @FXML private FlowPane opcionesDensidad;
    @FXML private FlowPane opcionesPantalla;
    @FXML private FlowPane opcionesNavegacion;
    @FXML private VBox seccionNavegacion;
    @FXML private Button botonCancelar;
    @FXML private Button botonGuardar;

    /** Miniaturas de las estaciones: se re-tiñen al cambiar entre claro y oscuro. */
    private final List<EscenaOcaso> miniaturas = new ArrayList<>();
    private Usuario usuario;
    private Apariencia actual;
    private boolean primeraVez;

    @FXML
    private void initialize() {
        usuario = Sesion.usuario();
        actual = Sesion.apariencia();
        primeraVez = Sesion.requiereAsistente();

        titulo.setText(usuario.nombre() + ", ajusta OKZO a tu gusto");
        seccionNavegacion.setVisible(usuario.esJefe());
        seccionNavegacion.setManaged(usuario.esJefe());
        botonCancelar.setText(primeraVez ? "Volver al inicio de sesión" : "Cancelar");
        botonGuardar.setText(primeraVez ? "Guardar y entrar" : "Guardar");
        construirOpciones();
        Platform.runLater(botonGuardar::requestFocus);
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
        miniaturas.clear();
        estaciones.getChildren().clear();
        List<ToggleButton> tarjetas = new ArrayList<>();

        for (Estacion e : Estacion.values()) {
            EscenaOcaso miniatura = new EscenaOcaso(e, actual.modo());
            miniatura.getStyleClass().add("miniatura-estacion"); // tamaño en em (base.css)
            miniatura.setRadioEsquinas(radioMiniatura());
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
            tarjetas.add(tarjeta);
        }
        estaciones.getChildren().setAll(tarjetas);
        conectar(tarjetas, Estacion.values(), actual.estacion(), e -> cambiar(actual.conEstacion(e)));
    }

    /** Llena una fila de botones de elección (uno por valor del enum). */
    private <E extends Enum<E> & Opcion> void elegir(FlowPane caja, E[] valores, E elegido, Consumer<E> alElegir) {
        List<ToggleButton> botones = new ArrayList<>();
        for (E valor : valores) {
            ToggleButton boton = new ToggleButton(valor.etiqueta());
            boton.getStyleClass().add("chip");
            botones.add(boton);
        }
        caja.getChildren().setAll(botones);
        conectar(botones, valores, elegido, alElegir);
    }

    /**
     * Agrupa los botones, marca el elegido y escucha la selección (no el clic), para que
     * cambiar con las flechas del teclado también actualice la apariencia.
     */
    private <E> void conectar(List<ToggleButton> botones, E[] valores, E elegido, Consumer<E> alElegir) {
        ToggleGroup grupo = new ToggleGroup();
        for (int i = 0; i < botones.size(); i++) {
            ToggleButton boton = botones.get(i);
            boton.setUserData(valores[i]);
            boton.setToggleGroup(grupo);
            boton.setSelected(valores[i] == elegido);
        }
        Controles.evitarDeseleccion(grupo);
        grupo.selectedToggleProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                @SuppressWarnings("unchecked")
                E valor = (E) ahora.getUserData();
                alElegir.accept(valor);
            }
        });
    }

    /** Radio de las esquinas de la miniatura: sigue al tamaño de letra, como el de la tarjeta. */
    private double radioMiniatura() {
        return actual.letra().px() * 0.75;
    }

    /** Aplica el cambio a la vista previa (toda la pantalla) sin guardarlo todavía. */
    private void cambiar(Apariencia nueva) {
        boolean cambioDeModo = nueva.modo() != actual.modo();
        boolean cambioDeLetra = nueva.letra() != actual.letra();
        actual = nueva;
        Navegador.previsualizar(actual);
        if (cambioDeModo) {
            miniaturas.forEach(m -> m.setModo(actual.modo()));
        }
        if (cambioDeLetra) {
            miniaturas.forEach(m -> m.setRadioEsquinas(radioMiniatura()));
        }
    }

    @FXML
    private void teclaPresionada(KeyEvent evento) {
        if (evento.getCode() == KeyCode.ESCAPE) {
            evento.consume();
            cancelar();
        }
    }

    @FXML
    private void restablecer() {
        cambiar(Apariencia.PREDETERMINADA);
        construirOpciones();
    }

    /** Descarta lo previsualizado. */
    @FXML
    private void cancelar() {
        if (primeraVez) {
            Navegador.cerrarSesion(); // aún no tiene apariencia: vuelve a elegir quién atiende
        } else {
            Navegador.volverDeApariencia(); // restaura su apariencia guardada y su panel
        }
    }

    @FXML
    private void guardar() {
        Contenedor.apariencia().guardar(usuario.id(), actual);
        Sesion.actualizarApariencia(actual);
        Navegador.volverDeApariencia();
    }
}
