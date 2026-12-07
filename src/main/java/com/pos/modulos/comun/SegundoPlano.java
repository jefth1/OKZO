package com.pos.modulos.comun;

import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Platform;

/**
 * Trabajo pesado (leer o escribir un Excel, importar un lote) fuera del hilo de la pantalla: la ventana sigue
 * respondiendo y se repinta mientras tanto. El resultado o el error vuelven al hilo de la pantalla.
 * Las pruebas lo vuelven síncrono para comprobar el resultado en el acto.
 */
public final class SegundoPlano {

    private static volatile boolean sincrono;

    private SegundoPlano() {
    }

    /** Solo pruebas: corre todo en el hilo que llama. */
    public static void usarSincrono(boolean valor) {
        sincrono = valor;
    }

    /**
     * @param trabajo   lo que se hace fuera de la pantalla (sin tocar controles)
     * @param alTerminar con el resultado, ya en el hilo de la pantalla
     * @param alFallar  con el error (de negocio o técnico), ya en el hilo de la pantalla
     */
    public static <T> void ejecutar(Supplier<T> trabajo, Consumer<T> alTerminar, Consumer<RuntimeException> alFallar) {
        if (sincrono) {
            T resultado;
            try {
                resultado = trabajo.get();
            } catch (RuntimeException e) {
                alFallar.accept(e);
                return;
            }
            alTerminar.accept(resultado);
            return;
        }
        try {
            Thread hilo = new Thread(() -> {
                try {
                    T resultado = trabajo.get();
                    Platform.runLater(() -> alTerminar.accept(resultado));
                } catch (RuntimeException e) {
                    Platform.runLater(() -> alFallar.accept(e));
                } catch (Throwable grave) {
                    // Sin memoria u otro error grave: la pantalla no se queda "ocupada" para siempre
                    RuntimeException envuelto = new RuntimeException(grave);
                    Platform.runLater(() -> alFallar.accept(envuelto));
                }
            }, "okzo-segundo-plano");
            hilo.setDaemon(true);
            hilo.start();
        } catch (Throwable noArranco) {
            // Sin hilo no hay trabajo: se avisa en el acto, para que la pantalla no se quede «ocupada» para siempre
            alFallar.accept(noArranco instanceof RuntimeException r ? r : new RuntimeException(noArranco));
        }
    }
}
