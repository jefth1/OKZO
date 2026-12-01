package com.pos.modulos.comun;

import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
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

    protected Dialogo(String titulo) {
        Label etiqueta = new Label(titulo);
        etiqueta.getStyleClass().add("dialogo-titulo");
        cuerpo.getStyleClass().add("grupo");
        botones.getStyleClass().add("dialogo-botones");
        mensaje.getStyleClass().add("mensaje-error");
        mensaje.setWrapText(true);
        Controles.mostrarMensaje(mensaje, null);
        tarjeta.getStyleClass().add("dialogo");
        tarjeta.setMaxHeight(Region.USE_PREF_SIZE); // la tarjeta mide lo que su contenido, centrada en la capa
        tarjeta.getChildren().addAll(etiqueta, cuerpo, mensaje, botones);

        Region oscuro = new Region();
        oscuro.getStyleClass().add("capa-oscura");
        capa.getChildren().addAll(oscuro, tarjeta);
        StackPane.setAlignment(tarjeta, Pos.CENTER);
        // Esc cierra este diálogo (el de más arriba, que es el que tiene el foco)
        capa.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                e.consume();
                cerrar();
            }
        });
    }

    /** Muestra el diálogo sobre las capas de la pantalla. */
    public void mostrar(StackPane capas, Consumer<T> alAceptar) {
        this.capas = capas;
        this.alAceptar = alAceptar;
        capas.getChildren().add(capa);
        alAbrir();
        Platform.runLater(() -> enfoqueInicial().requestFocus());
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
            capas = null;
            alCerrar.run();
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
