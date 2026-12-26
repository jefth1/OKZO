package com.pos.modulos.comun;

import java.awt.Toolkit;

/**
 * El aviso que se oye. El lector pita siempre que lee, aunque el código no exista: quien cobra va viendo los productos, no la
 * pantalla, y sin otro sonido el que no entró se va sin cobrar.
 */
public final class Sonido {

    private static Runnable alerta = Sonido::delSistema;

    private Sonido() {
    }

    /** Suena sin detener la caja; si la computadora no tiene sonido, no pasa nada. */
    public static void alerta() {
        Thread hilo = new Thread(() -> {
            try {
                alerta.run();
            } catch (Throwable sinSonido) { // también AWTError: el aviso escrito ya está en la pantalla
                System.err.println("No se pudo hacer sonar el aviso: " + sinSonido);
            }
        }, "okzo-sonido");
        hilo.setDaemon(true);
        hilo.start();
    }

    private static void delSistema() {
        Toolkit sistema = Toolkit.getDefaultToolkit();
        // En Windows, el sonido de error, que no se confunde con el pitido del lector
        if (sistema.getDesktopProperty("win.sound.hand") instanceof Runnable error) {
            error.run();
        } else {
            sistema.beep();
        }
    }

    /** Para las pruebas: qué hacer en vez de sonar. */
    public static void usar(Runnable otra) {
        alerta = otra;
    }
}
