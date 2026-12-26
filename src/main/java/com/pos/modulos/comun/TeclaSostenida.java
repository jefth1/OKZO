package com.pos.modulos.comun;

import java.util.EnumSet;
import java.util.Set;
import javafx.scene.Scene;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * Una tecla que se queda apretada manda la misma pulsación una y otra vez. Sirve para escribir o moverse, no para actuar:
 * con el dedo pesado, un Enter aceptaría también la confirmación que acaba de abrirse y Supr borraría varios renglones.
 */
public final class TeclaSostenida {

    /** Teclas que hacen algo: valen una sola vez hasta soltarlas. */
    private static final Set<KeyCode> UNA_VEZ = EnumSet.of(KeyCode.ENTER, KeyCode.ESCAPE, KeyCode.INSERT, KeyCode.F1,
            KeyCode.F2, KeyCode.F3, KeyCode.F4, KeyCode.F5, KeyCode.F6, KeyCode.F7, KeyCode.F8, KeyCode.F9, KeyCode.F10,
            KeyCode.F11, KeyCode.F12);
    /** Si se perdió el aviso de que la soltaron (la ventana perdió el foco), pasado este tiempo cuenta como nueva. */
    private static final long OLVIDO_MS = 1_200;

    private KeyCode apretada;
    private long ultima;

    private TeclaSostenida() {
    }

    static TeclaSostenida nueva() {
        return new TeclaSostenida();
    }

    /** Cuida toda la aplicación: hay una sola escena y las pantallas solo cambian su raíz. */
    public static void cuidar(Scene escena) {
        TeclaSostenida t = nueva();
        escena.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (t.repetida(e.getCode(), System.nanoTime() / 1_000_000) && actua(e)) {
                e.consume();
            }
        });
        escena.addEventFilter(KeyEvent.KEY_RELEASED, e -> t.soltar(e.getCode()));
    }

    boolean repetida(KeyCode tecla, long ahora) {
        boolean si = tecla == apretada && ahora - ultima < OLVIDO_MS;
        apretada = tecla;
        ultima = ahora;
        return si;
    }

    void soltar(KeyCode tecla) {
        if (tecla == apretada) {
            apretada = null;
        }
    }

    private static boolean actua(KeyEvent e) {
        if (UNA_VEZ.contains(e.getCode()) || e.isShortcutDown() && e.getCode().isLetterKey()) {
            return true;
        }
        // Supr borra letras mientras haya; si no hay, quita un renglón
        return e.getCode() == KeyCode.DELETE
                && !(e.getTarget() instanceof TextInputControl campo && !campo.getText().isEmpty());
    }
}
