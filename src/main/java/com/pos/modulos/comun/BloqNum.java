package com.pos.modulos.comun;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import javafx.application.Platform;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * Con Bloq Num apagado, los números de la derecha del teclado no escriben: el 5 no hace nada, el 0 es Insert, el 8 es la flecha
 * hacia arriba y el punto es Supr. Quien teclea «5 Enter» viendo los productos no se entera: se cobraría uno en vez de cinco.
 *
 * <p>La computadora no dice de qué lado del teclado vino la tecla. Por eso solo cuentan las que en ese lugar no sirven para otra
 * cosa; las demás que lleguen de corrido con ellas son parte del mismo número.
 */
public final class BloqNum {

    public static final String AVISO = "La tecla Bloq Num (Num Lock) está apagada: los números de la derecha no escriben. "
            + "Préndela y vuelve a teclear.";

    /** Lo que mandan los números y el punto de la derecha cuando está apagado. */
    private static final Set<KeyCode> NUMEROS = EnumSet.of(KeyCode.INSERT, KeyCode.END, KeyCode.DOWN, KeyCode.PAGE_DOWN,
            KeyCode.LEFT, KeyCode.CLEAR, KeyCode.RIGHT, KeyCode.HOME, KeyCode.UP, KeyCode.PAGE_UP, KeyCode.DELETE);
    /** De ellas, las que nadie usa al escribir en un campo; las demás mueven el cursor, borran, eligen o desplazan. */
    private static final Set<KeyCode> SIN_USO_AL_ESCRIBIR = EnumSet.of(KeyCode.CLEAR, KeyCode.INSERT);
    /** Un número se teclea de corrido: después de esta pausa, la tecla es otra cosa. */
    private static final long DE_CORRIDO_MS = 1_500;

    private static BooleanSupplier prendido = BloqNum::segunLaComputadora;

    private boolean seguro;
    private boolean dudoso;
    /** Todo el campo estaba seleccionado al empezar a teclear el número. */
    private boolean encima;
    private long ultima;

    private static boolean segunLaComputadora() {
        return Platform.isKeyLocked(KeyCode.NUM_LOCK).orElse(true);
    }

    /** ¿Lo que se teclea viene de corrido con un número que no se escribió? */
    public boolean sigue() {
        return (seguro || dudoso) && ahora() - ultima <= DE_CORRIDO_MS;
    }

    /**
     * En un campo de texto. Si lo que decía estaba seleccionado, para escribir encima, se queda así: el 2 y el 8 son flechas y lo
     * habrían soltado, y el número que se vuelva a teclear se pegaría al que ya estaba.
     *
     * @return true si era un número que no se escribió, o el Enter que lo iba a aceptar
     */
    public boolean noEscribio(KeyEvent e, TextField campo) {
        boolean todo = campo.getLength() > 0 && campo.getSelection().getLength() == campo.getLength();
        encima = NUMEROS.contains(e.getCode()) && (todo || encima);
        if (!noEscribio(e, SIN_USO_AL_ESCRIBIR.contains(e.getCode()), false)) {
            return false;
        }
        if (encima) {
            campo.selectAll();
        }
        return true;
    }

    /**
     * @param segura ahí esa tecla no sirve de nada: si llegó, era un número
     * @param quiza  ahí sí hace algo (una flecha cambia de renglón): solo era un número si enseguida se da Enter
     * @return true si era un número que no se escribió, o el Enter que lo iba a aceptar: hay que avisar, y que no haga otra cosa
     */
    public boolean noEscribio(KeyEvent e, boolean segura, boolean quiza) {
        if (!sigue()) {
            seguro = false;
            dudoso = false;
        }
        ultima = ahora();
        boolean enter = e.getCode() == KeyCode.ENTER;
        boolean sola = !e.isShortcutDown() && !e.isAltDown() && !e.isShiftDown();
        if (!sola || !enter && !NUMEROS.contains(e.getCode()) || prendido.getAsBoolean()) {
            seguro = false;
            dudoso = false;
            return false;
        }
        if (enter) {
            boolean ibaUnNumero = seguro || dudoso;
            seguro = false;
            dudoso = false;
            return ibaUnNumero;
        }
        seguro |= segura;
        dudoso |= quiza;
        return seguro;
    }

    private static long ahora() {
        return System.nanoTime() / 1_000_000;
    }

    /** Para las pruebas: qué contestar en vez de preguntarle a la computadora. */
    public static void usar(BooleanSupplier otro) {
        prendido = otro;
    }
}
