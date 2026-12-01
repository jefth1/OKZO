package com.pos.modulos.comun;

import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Diálogo modal que se muestra como capa dentro de la misma ventana (hereda tema, letra y
 * densidad del usuario). Esc lo cierra; cada diálogo decide qué hace Enter.
 *
 * <p>Uso: {@code new MiDialogo(...).mostrar(capas, resultado -> ...)}. Las subclases arman
 * {@link #cuerpo} y {@link #botones}, indican el control con el foco inicial y llaman
 * {@link #aceptar} con su resultado.
 *
 * @param <T> lo que devuelve el diálogo al aceptarse
 */
public abstract class Dialogo<T> {

    protected final VBox tarjeta = new VBox();
    protected final VBox cuerpo = new VBox();
    protected final HBox botones = new HBox();
    private final Label mensaje = new Label();
    private final StackPane capa = new StackPane();
    private StackPane capas;
    private Consumer<T> alAceptar;
    private Runnable alCerrar = () -> { };
    private Consumer<String> alAviso = texto -> { };
    /** Diálogo que estaba arriba cuando se abrió este (al cerrar, el foco vuelve a él). */
    private Dialogo<?> debajo;
    /** Lo que se deshabilitó al abrir este diálogo (para que Tab y Enter no lleguen a la pantalla de abajo). */
    private final List<Node> deshabilitados = new ArrayList<>();

    /** Clave en las propiedades de las capas para saber qué diálogo está arriba. */
    private static final String ACTIVO = "okzo.dialogoActivo";

    protected Dialogo(String titulo) {
        Label etiqueta = new Label(titulo);
        etiqueta.getStyleClass().add("dialogo-titulo");
        cuerpo.getStyleClass().add("grupo");
        botones.getStyleClass().add("dialogo-botones");
        mensaje.getStyleClass().add("mensaje-error");
        mensaje.setWrapText(true);
        Controles.mostrarMensaje(mensaje, null);
        tarjeta.getStyleClass().add("dialogo");
        tarjeta.setMaxHeight(Region.USE_PREF_SIZE); // mide lo que su contenido, centrada en la capa
        // Contenido largo (p. ej. una devolución con muchos productos): se desplaza; título y botones siempre visibles
        ScrollPane desplazable = new ScrollPane(cuerpo);
        desplazable.setFitToWidth(true);
        desplazable.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        desplazable.setMinViewportHeight(0);
        desplazable.setMinHeight(0); // si no, su mínimo calculado anula el límite de altura de la tarjeta
        VBox.setVgrow(desplazable, Priority.SOMETIMES);
        tarjeta.getChildren().addAll(etiqueta, desplazable, mensaje, botones);

        capa.getStyleClass().add("capa-base"); // si otro diálogo se abre encima, este no se desvanece
        Region oscuro = new Region();
        oscuro.getStyleClass().add("capa-oscura");
        capa.getChildren().addAll(oscuro, tarjeta);
        StackPane.setAlignment(tarjeta, Pos.CENTER);
        // Esc cierra este diálogo (el de más arriba, que es el que tiene el foco)
        capa.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                e.consume();
                if (cerrablePorEsc()) {
                    cerrar();
                }
            }
        });
    }

    /** Muestra el diálogo sobre las capas de la pantalla. */
    public void mostrar(StackPane capas, Consumer<T> alAceptar) {
        this.capas = capas;
        this.alAceptar = alAceptar;
        this.debajo = (Dialogo<?>) capas.getProperties().get(ACTIVO);
        capas.getProperties().put(ACTIVO, this);
        // El foco y las acciones quedan confinados a este diálogo: todo lo de abajo se deshabilita
        for (Node n : capas.getChildren()) {
            if (!n.isDisabled()) {
                n.setDisable(true);
                deshabilitados.add(n);
            }
        }
        // Nunca más alto que la pantalla: el cuerpo se desplaza
        tarjeta.maxHeightProperty().bind(capas.heightProperty().multiply(0.92));
        capas.getChildren().add(capa);
        alAbrir();
        Platform.runLater(() -> enfoqueInicial().requestFocus());
    }

    /** Dónde mostrar un aviso cuando el diálogo se cierra por algo que la pantalla debe explicar. */
    public Dialogo<T> alAviso(Consumer<String> mostrar) {
        this.alAviso = mostrar;
        return this;
    }

    /** false para diálogos obligatorios (p. ej. abrir caja): Esc no los cierra. */
    protected boolean cerrablePorEsc() {
        return true;
    }

    /** Cierra el diálogo y deja el aviso en la pantalla de abajo (p. ej. la venta ya no es de esta ventana). */
    protected void cerrarConAviso(String texto) {
        cerrar();
        alAviso.accept(texto);
    }

    /** Acción adicional al cerrarse el diálogo (aceptado o no). */
    public Dialogo<T> alCerrar(Runnable accion) {
        this.alCerrar = accion;
        return this;
    }

    /** Control que recibe el foco al abrir. */
    protected abstract Node enfoqueInicial();

    /** Se llama justo después de mostrarse (p. ej. para cargar datos). */
    protected void alAbrir() {
    }

    /** Cierra y entrega el resultado. */
    protected void aceptar(T resultado) {
        cerrar();
        alAceptar.accept(resultado);
    }

    public void cerrar() {
        if (capas != null) {
            capas.getChildren().remove(capa);
            deshabilitados.forEach(n -> n.setDisable(false));
            deshabilitados.clear();
            capas.getProperties().put(ACTIVO, debajo);
            capas = null;
            alCerrar.run();
            // Si este diálogo estaba encima de otro (p. ej. la autorización sobre Ventas en pausa),
            // el teclado vuelve al de abajo, nunca a la barra superior
            if (debajo != null) {
                Dialogo<?> anterior = debajo;
                Platform.runLater(() -> anterior.enfoqueInicial().requestFocus());
            }
        }
    }

    /** Capas de la pantalla, para abrir un diálogo encima de este (p. ej. la autorización del jefe). */
    protected StackPane capas() {
        return capas;
    }

    protected void error(String texto) {
        Controles.mostrarMensaje(mensaje, texto);
    }

    protected void limpiarError() {
        Controles.mostrarMensaje(mensaje, null);
    }

    /** Ejecuta una acción del diálogo; un error de negocio se muestra en el diálogo sin cerrarlo. */
    protected void intentar(Runnable accion) {
        try {
            limpiarError();
            accion.run();
        } catch (ValidacionException e) {
            error(e.getMessage());
        }
    }

    protected Button boton(String texto, boolean primario, Runnable accion) {
        Button b = new Button(texto);
        if (primario) {
            b.getStyleClass().add("primario"); // Enter lo maneja cada campo (no defaultButton: hay diálogos anidados)
        }
        b.setOnAction(e -> accion.run());
        botones.getChildren().add(b);
        return b;
    }

    /** Botón "Cancelar (Esc)" estándar. */
    protected Button botonCancelar() {
        return boton("Cancelar  Esc", false, this::cerrar);
    }
}
