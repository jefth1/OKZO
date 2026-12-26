package com.pos.modulos.comun;

import com.pos.core.service.ValidacionException;
import com.pos.core.util.Controles;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.event.EventTarget;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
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
                if (tarjeta.getScene() == null) {
                    return; // ya se cerró
                }
                tarjeta.getScene().getRoot().layout(); // recién abierto todavía no tiene medidas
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
        Controles.lugarParaElAnillo(desplazable, cuerpo);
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
        capa.addEventFilter(KeyEvent.KEY_PRESSED, this::sinBloqNum);
        capa.addEventFilter(KeyEvent.KEY_TYPED, this::sentirElLector);
        capa.addEventFilter(KeyEvent.KEY_PRESSED, this::pararAlLector);
        capa.addEventFilter(ComboBoxBase.ON_HIDDEN, e -> listaCerrada = System.currentTimeMillis());
        capa.addEventFilter(KeyEvent.KEY_PRESSED, this::presionarSuBoton);
    }

    // ---------- Todo con el teclado ----------

    /** Elegir en una lista desplegable con Enter la cierra, y ese mismo Enter llega después al diálogo. */
    private static final long ENTER_DE_LA_LISTA_MS = 300;
    private long listaCerrada;

    /** La tecla dibujada en un botón siempre funciona: se busca el botón que la enseña y se presiona. */
    private void presionarSuBoton(KeyEvent e) {
        boolean escribiendo = e.getTarget() instanceof TextInputControl;
        if (e.isConsumed() || e.getCode() == KeyCode.DELETE && !e.isShortcutDown() && escribiendo
                || e.getCode() == KeyCode.ENTER && !enterEsDelDialogo(e.getTarget())) {
            return;
        }
        if (BotonTecla.presionar(tarjeta, e)) {
            e.consume();
        }
    }

    /**
     * Un campo, una lista o un botón saben qué hacer con Enter. Sobre una casilla, una opción ya elegida o una lista
     * desplegable cerrada, Enter es el del botón principal (esas se cambian con Espacio o las flechas).
     */
    private boolean enterEsDelDialogo(EventTarget donde) {
        return switch (donde) {
            case TextField campo -> campo.getOnAction() == null;
            case CheckBox casilla -> true;
            case ToggleButton opcion -> opcion.getToggleGroup() != null && opcion.isSelected();
            case ComboBox<?> lista -> !lista.isShowing()
                    && System.currentTimeMillis() - listaCerrada > ENTER_DE_LA_LISTA_MS;
            default -> false;
        };
    }

    private final BloqNum bloqNum = new BloqNum();

    /** Con Bloq Num apagado no se escribe nada, y el Enter aceptaría lo que ya decía el campo («Pagó Con» trae el total). */
    private void sinBloqNum(KeyEvent e) {
        if (e.getTarget() instanceof TextField campo && bloqNum.noEscribio(e, campo)) {
            e.consume();
            if (!BloqNum.AVISO.equals(mensaje.getText())) {
                Sonido.alerta();
            }
            error(BloqNum.AVISO);
        }
    }

    // ---------- El lector de códigos ----------

    /*
     * El lector escribe donde esté el cursor y manda su propio Enter. Si alguien escanea lo siguiente con una ventana abierta,
     * el código quedaría como lo que pagó el cliente, el fondo de la caja o la existencia de un producto, y ese Enter lo
     * guardaría sin que nadie lo viera. Por eso ningún campo recibe códigos, salvo los marcados con recibeCodigos.
     */

    private static final String RECIBE_CODIGOS = "okzo.recibeCodigos";
    /** Con estas teclas de corrido puede ser un código corto o alguien muy rápido: se pregunta en vez de borrar. */
    private static final int CODIGO_CORTO = 3;
    /** Recién abierta la ventana, lo que ya se había tecleado llega junto: eso no es el lector. */
    private static final long AL_ABRIR_MS = 700;

    private final RitmoTeclas ritmo = new RitmoTeclas();
    private long abierto;
    /** Lo que decía el campo antes de que empezara a llegar algo de corrido, y lo que llegó. */
    private String antesDelLector = "";
    private final StringBuilder leido = new StringBuilder();
    /** Lo último que se preguntó: el siguiente Enter, con los mismos datos, lo confirma. */
    private String preguntado;

    /** Un campo donde sí va un código de barras (o su búsqueda). */
    protected static <C extends TextInputControl> C recibeCodigos(C campo) {
        campo.getProperties().put(RECIBE_CODIGOS, true);
        return campo;
    }

    /**
     * Se escaneó un código con el foco en otro lado (lo que cayó en el campo ya se quitó).
     *
     * @return true si el diálogo supo qué hacer con él
     */
    protected boolean alEscanear(String codigo) {
        return false;
    }

    /**
     * Algo poco común, que quizá sea un dedazo: se explica y se pide guardar otra vez. El cursor queda en el campo dudoso
     * con todo seleccionado, así teclear lo corrige. Si los datos cambian, se vuelve a preguntar.
     *
     * @param rareza qué se ve raro, con sus cifras; null si nada
     * @param campo  el que quizá esté mal, o null si no es cosa de un campo
     * @return true si ya se puede guardar
     */
    protected boolean confirmado(String rareza, TextInputControl campo) {
        String tecla = botones.getChildren().stream().filter(b -> b.getStyleClass().contains("primario"))
                .map(BotonTecla::teclaDe).findFirst().orElse("");
        return confirmado(rareza, campo, tecla.isEmpty() || tecla.equals("ENTER") ? "Enter" : tecla);
    }

    /** Algo que quizá es un error, y el campo donde se corrige. */
    public record Duda(String que, TextInputControl campo) {
    }

    /** Varias a la vez: se explican juntas y el cursor queda en el campo de la primera. */
    protected boolean confirmado(List<Duda> dudas) {
        return dudas.isEmpty() ? confirmado(null, null)
                : confirmado(String.join(" ", dudas.stream().map(Duda::que).toList()), dudas.get(0).campo());
    }

    private boolean confirmado(String rareza, TextInputControl campo, String tecla) {
        if (rareza == null || rareza.equals(preguntado)) {
            preguntado = null;
            return true;
        }
        preguntado = rareza;
        error(rareza + " Si está bien, " + tecla + " otra vez.");
        if (campo != null) {
            campo.requestFocus();
            campo.selectAll();
        }
        return false;
    }

    /** El campo que cuidar, o null si el foco está en otro control o en uno que sí recibe códigos. */
    private static TextInputControl campoCuidado(javafx.event.Event e) {
        return e.getTarget() instanceof TextInputControl c && !(c instanceof PasswordField)
                && !c.getProperties().containsKey(RECIBE_CODIGOS) ? c : null;
    }

    private void sentirElLector(KeyEvent e) {
        if (e.getCharacter().length() != 1 || e.getCharacter().charAt(0) < ' ') {
            return;
        }
        if (System.currentTimeMillis() - abierto < AL_ABRIR_MS || !ritmo.sigueDeCorrido()) {
            ritmo.reiniciar();
            leido.setLength(0);
            TextInputControl campo = campoCuidado(e);
            antesDelLector = campo == null ? "" : campo.getText();
        }
        ritmo.tecla();
        leido.append(e.getCharacter());
    }

    private void pararAlLector(KeyEvent e) {
        if (e.getCode() != KeyCode.ENTER || !ritmo.sigueDeCorrido() || ritmo.deCorrido() < CODIGO_CORTO) {
            return;
        }
        boolean seguro = ritmo.deCorrido() >= RitmoTeclas.CODIGO;
        ritmo.reiniciar();
        TextInputControl campo = campoCuidado(e);
        if (campo == null && e.getTarget() instanceof TextInputControl) {
            return; // ahí sí van códigos, o es una contraseña
        }
        if (campo != null && !seguro) {
            if (!confirmado("¿«" + campo.getText() + "» lo escribiste tú o fue el lector?", campo, "Enter")) {
                e.consume();
            }
            return;
        }
        // Con el foco en un botón, el Enter del lector lo habría presionado
        e.consume();
        if (campo != null) {
            campo.setText(antesDelLector);
            campo.end();
        }
        if (alEscanear(leido.toString())) {
            return;
        }
        Sonido.alerta();
        error("Se escaneó un código con esta ventana abierta y no se tomó en cuenta. Termina aquí y vuelve a escanearlo.");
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
        abierto = System.currentTimeMillis();
        Platform.runLater(() -> {
            Controles.enfocar(tarjeta, enfoqueInicial());
            abierto = System.currentTimeMillis(); // hasta aquí la pantalla no atendía el teclado
        });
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
                anterior.reenfocar();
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
        decir(texto, "mensaje-error");
    }

    /** Algo que conviene saber y no detiene nada: en el mismo lugar, sin el rojo de los errores. */
    protected void avisar(String texto) {
        decir(texto, "mensaje-aviso");
    }

    private void decir(String texto, String estilo) {
        mensaje.getStyleClass().setAll("label", estilo);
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
        Platform.runLater(() -> Controles.enfocar(tarjeta, enfoqueInicial()));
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

    /** @param texto la acción y su tecla: «Guardar  Enter» */
    protected BotonTecla boton(String texto, boolean primario, Runnable accion) {
        BotonTecla b = BotonTecla.de(texto);
        if (primario) {
            b.getStyleClass().add("primario"); // sin defaultButton: hay diálogos anidados (ver presionarSuBoton)
        }
        b.setOnAction(e -> accion.run());
        botones.getChildren().add(b);
        return b;
    }

    /** Botón "Cancelar (Esc)" estándar. */
    protected BotonTecla botonCancelar() {
        return boton("Cancelar  Esc", false, this::cerrar);
    }
}
