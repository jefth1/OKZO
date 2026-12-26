package com.pos.modulos.comun;

import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.beans.value.ChangeListener;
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

    /** Altura máxima permitida (92 % de la pantalla); hasta entonces la tarjeta mide lo que su contenido. */
    private double alturaMaxima = Double.MAX_VALUE;

    /**
     * La tarjeta mide lo que su contenido pide y nunca más que {@link #alturaMaxima}. (Un StackPane
     * estira a sus hijos hasta su altura máxima: por eso el máximo se calcula, no se fija.)
     */
    protected final VBox tarjeta = new VBox() {
        @Override
        protected double computeMaxHeight(double ancho) {
            return Math.min(computePrefHeight(ancho), alturaMaxima);
        }
    };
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
    private ScrollPane desplazable; // se asigna en el constructor (lo usa el listener seguirFoco)
    /** Escena donde se mostró (para retirar de ella el listener de foco al cerrar). */
    private javafx.scene.Scene escena;
    /**
     * Cuando el foco entra a un campo del cuerpo (Tab, foco por código), la vista se desplaza hasta él:
     * nunca se captura una cantidad en un campo que no se ve.
     */
    private final ChangeListener<Number> seguirAltura =
            (o, antes, ahora) -> actualizarAlturaMaxima(ahora.doubleValue());
    private final ChangeListener<Node> seguirFoco = (o, antes, ahora) -> {
        if (ahora != null && dentroDelCuerpo(ahora)) {
            Platform.runLater(() -> {
                if (!visibleEnLaVista(ahora)) {
                    Controles.desplazarHasta(desplazable, ahora);
                }
            });
        }
    };

    /** Clave en las propiedades de las capas para saber qué diálogo está arriba. */
    private static final String ACTIVO = "okzo.dialogoActivo";

    protected Dialogo(String titulo) {
        Label etiqueta = new Label(titulo);
        etiqueta.getStyleClass().add("dialogo-titulo");
        cuerpo.getStyleClass().add("grupo");
        botones.getStyleClass().add("dialogo-botones");
        mensaje.getStyleClass().add("mensaje-error");
        mensaje.setWrapText(true);
        // Nunca se recorta: si falta alto, cede el cuerpo desplazable, no el mensaje
        mensaje.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        Controles.mostrarMensaje(mensaje, null);
        tarjeta.getStyleClass().add("dialogo");
        // Contenido largo (p. ej. una devolución con muchos productos): se desplaza; título y botones siempre visibles
        desplazable = new ScrollPane(cuerpo);
        desplazable.setFitToWidth(true);
        desplazable.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        desplazable.setMinViewportHeight(0);
        desplazable.setMinHeight(0); // si no, su mínimo calculado anula el límite de altura de la tarjeta
        // El ScrollPane calcula su altura preferida sin ancho (los textos con salto de línea cuentan como una
        // sola línea) y recortaría diálogos cortos. Se le da la altura real del contenido ya acomodado.
        cuerpo.heightProperty().addListener((o, antes, ahora) -> {
            desplazable.setPrefViewportHeight(ahora.doubleValue());
            // Si el cuerpo creció a mitad de un acomodo (aparecieron campos), la tarjeta no se entera: se acomoda otra vez
            javafx.application.Platform.runLater(tarjeta::requestLayout);
        });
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
        // Nunca más alto que la pantalla: el cuerpo se desplaza solo si hace falta
        actualizarAlturaMaxima(capas.getHeight());
        capas.heightProperty().addListener(seguirAltura);
        capas.getChildren().add(capa);
        // Se guarda la escena: al cerrar, el listener se retira de ella aunque la raíz ya haya cambiado
        // (p. ej. "Cerrar sesión" desde la apertura pone el login antes de cerrar este diálogo)
        escena = capas.getScene();
        if (escena != null) {
            escena.focusOwnerProperty().addListener(seguirFoco);
        }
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

    /** Si el nodo ya se ve completo, no se mueve la vista (el cajero no pierde de vista lo de arriba). */
    private boolean visibleEnLaVista(Node nodo) {
        var enCuerpo = cuerpo.sceneToLocal(nodo.localToScene(nodo.getBoundsInLocal()));
        double alto = desplazable.getViewportBounds().getHeight();
        double sobrante = Math.max(0, cuerpo.getLayoutBounds().getHeight() - alto);
        double arriba = desplazable.getVvalue() * sobrante;
        return enCuerpo.getMinY() >= arriba && enCuerpo.getMaxY() <= arriba + alto;
    }

    private boolean dentroDelCuerpo(Node nodo) {
        for (Node n = nodo; n != null; n = n.getParent()) {
            if (n == cuerpo) {
                return true;
            }
        }
        return false;
    }

    private void actualizarAlturaMaxima(double altoCapas) {
        alturaMaxima = altoCapas > 0 ? altoCapas * 0.92 : Double.MAX_VALUE;
        tarjeta.requestLayout();
    }

    /** Acción adicional al cerrarse el diálogo (aceptado o no). */
    public Dialogo<T> alCerrar(Runnable accion) {
        this.alCerrar = accion;
        return this;
    }

    /**
     * Limpieza del propio diálogo al cerrarse (p. ej. borrar una contraseña). A diferencia de
     * {@link #alCerrar}, que registra la pantalla que lo abre, este gancho siempre corre.
     */
    protected void alCerrarPropio() {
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
            if (escena != null) {
                escena.focusOwnerProperty().removeListener(seguirFoco);
            }
            // Sin listeners en las capas, el diálogo cerrado (y lo que se escribió en él) se libera
            capas.heightProperty().removeListener(seguirAltura);
            capas.getChildren().remove(capa);
            deshabilitados.forEach(n -> n.setDisable(false));
            deshabilitados.clear();
            capas.getProperties().put(ACTIVO, debajo);
            capas = null;
            alCerrarPropio();
            alCerrar.run();
            this.escena = null;
            // Si este diálogo estaba encima de otro (p. ej. la autorización sobre Ventas en pausa),
            // el teclado vuelve al de abajo, nunca a la barra superior. Cada diálogo decide en
            // enfoqueInicial() dónde (p. ej. la devolución, en el renglón que hay que corregir).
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

    /** Lleva el cuerpo desplazable hasta {@code nodo} (después de acomodar la pantalla). */
    protected void desplazarHasta(Node nodo) {
        javafx.application.Platform.runLater(() -> {
            tarjeta.applyCss();
            tarjeta.layout();
            Controles.desplazarHasta(desplazable, nodo);
        });
    }

    protected void error(String texto) {
        Controles.mostrarMensaje(mensaje, texto);
    }

    /**
     * Muestra un error en este diálogo sin cerrarlo, para algo que pasó fuera de él (p. ej. no se pudo guardar la
     * venta al cerrar la ventana con el cobro abierto): así se lee donde el usuario está mirando.
     */
    public void mostrarError(String texto) {
        error(texto);
    }

    /** Devuelve el foco a donde el diálogo lo pone al abrirse (p. ej. al volver a la pantalla que lo tiene). */
    public void reenfocar() {
        Platform.runLater(() -> enfoqueInicial().requestFocus());
    }

    /** El diálogo que está encima en esas capas, si hay uno abierto. */
    public static java.util.Optional<Dialogo<?>> activo(StackPane capas) {
        return java.util.Optional.ofNullable((Dialogo<?>) capas.getProperties().get(ACTIVO));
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
        Button b = Botones.conTecla(texto);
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
