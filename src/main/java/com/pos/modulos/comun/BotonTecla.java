package com.pos.modulos.comun;

import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * Botón que enseña su tecla, dibujada como tecla: «[F10] Buscar». Quien atiende la aprende de verla y casi no usa el ratón.
 * En las ventanas y las secciones la tecla dibujada es la que funciona: {@link #presionar} busca el botón que la enseña y lo presiona.
 *
 * <p>El texto del botón es solo la acción; la tecla va aparte. En FXML: {@code <BotonTecla tecla="F10" text="Buscar"/>}; en
 * Java: {@code BotonTecla.de("Guardar  Enter")}.
 */
public class BotonTecla extends Button {

    /** «Guardar  Enter»: la acción y, separada por dos espacios, su tecla. */
    private static final Pattern CON_TECLA = Pattern.compile("(.+?) {2}(\\S.*)");

    private static final String CON = "con-tecla";
    private static final String TECLA = "okzo.tecla";

    private final Label dibujo = dibujar("");

    public BotonTecla() {
        getStyleClass().add(CON);
    }

    /** Enseña la tecla en otra clase de botón: las secciones del menú, las opciones de una ventana. */
    public static <B extends ButtonBase> B ponerEn(B boton, String tecla) {
        boton.setGraphic(dibujar(tecla));
        anotar(boton, tecla);
        return boton;
    }

    /** Dice cuál es su tecla a un botón que la dibuja por su cuenta. */
    static void anotar(ButtonBase boton, String tecla) {
        if (!boton.getStyleClass().contains(CON)) {
            boton.getStyleClass().add(CON);
        }
        boton.getProperties().put(TECLA, tecla.toUpperCase(Locale.ROOT));
        boton.setAccessibleHelp(tecla.isBlank() ? null : "Tecla " + tecla);
    }

    /** La tecla que enseña, en mayúsculas; vacía si ninguna. */
    public static String teclaDe(Node boton) {
        return boton.getProperties().get(TECLA) instanceof String t ? t : "";
    }

    /**
     * Presiona el botón que enseña esa tecla, si se ve y está disponible.
     *
     * @return true si había uno
     */
    static boolean presionar(Parent donde, KeyEvent e) {
        return presionar(donde, e, n -> false);
    }

    /** @param guardado qué está oculto solo por ahora («Ver más» recogido): su tecla también vale */
    public static boolean presionar(Parent donde, KeyEvent e, Predicate<Node> guardado) {
        String tecla = nombre(e);
        if (tecla == null) {
            return false;
        }
        for (Node n : donde.lookupAll("." + CON)) {
            if (n instanceof ButtonBase b && tecla.equals(teclaDe(b)) && !b.isDisabled() && seVe(b, donde, guardado)) {
                b.fire();
                return true;
            }
        }
        return false;
    }

    private static boolean seVe(Node nodo, Parent hasta, Predicate<Node> guardado) {
        for (Node n = nodo; n != null && n != hasta; n = n.getParent()) {
            if (!n.isVisible() && !guardado.test(n)) {
                return false;
            }
        }
        return true;
    }

    /** Cómo se dibuja la tecla que se presionó («F10», «CTRL+N», «DEL»), o null si solo escribe o mueve el cursor. */
    private static String nombre(KeyEvent e) {
        KeyCode c = e.getCode();
        if (e.isShortcutDown() && !e.isAltDown()) { // AltGr llega como Ctrl y Alt juntas: escribe
            return c == KeyCode.DELETE ? "CTRL+DEL" : c.isLetterKey() ? "CTRL+" + c.getName().toUpperCase(Locale.ROOT) : null;
        }
        if (e.isShortcutDown() || e.isAltDown() || e.isShiftDown()) {
            return null;
        }
        return switch (c) {
            case ENTER -> "ENTER";
            case DELETE -> "DEL";
            case INSERT -> "INS";
            default -> c.isFunctionKey() ? c.getName() : null;
        };
    }

    public static Label dibujar(String tecla) {
        Label l = new Label(tecla.toUpperCase(Locale.ROOT));
        l.getStyleClass().add("tecla");
        l.setMinWidth(USE_PREF_SIZE); // si falta lugar cede el texto, nunca la tecla
        return l;
    }

    /** @param accion «Nuevo producto  Ctrl+N», o sin tecla: «Nuevo producto» */
    public static BotonTecla de(String accion) {
        BotonTecla b = new BotonTecla();
        b.poner(accion);
        return b;
    }

    /** Cambia la acción y su tecla a la vez (sin tecla en el texto, el botón se queda sin ella). */
    public void poner(String accion) {
        Matcher m = CON_TECLA.matcher(accion);
        boolean conTecla = m.matches();
        setText(conTecla ? m.group(1) : accion);
        setTecla(conTecla ? m.group(2) : "");
    }

    public String getTecla() {
        return dibujo.getText();
    }

    /** @param tecla «F10», «Ctrl+N»; vacía para no enseñar ninguna. Siempre se dibuja en mayúsculas, como en el teclado */
    public void setTecla(String tecla) {
        dibujo.setText(tecla.toUpperCase(Locale.ROOT));
        setGraphic(tecla.isBlank() ? null : dibujo);
        anotar(this, tecla);
    }
}
