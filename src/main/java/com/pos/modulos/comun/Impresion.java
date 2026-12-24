package com.pos.modulos.comun;

import com.pos.app.Contenedor;
import com.pos.core.service.ValidacionException;
import java.util.function.Consumer;

/**
 * Manda a imprimir sin detener la pantalla. Lo que se imprime ya quedó guardado: si la impresora falla solo se avisa, y
 * se puede volver a imprimir.
 */
public final class Impresion {

    private Impresion() {
    }

    /**
     * @param trabajo  lo que se le pide a {@code TicketService}
     * @param alFallar qué pasó y qué hacer, ya en el hilo de la pantalla
     */
    public static void mandar(Runnable trabajo, Runnable alTerminar, Consumer<String> alFallar) {
        SegundoPlano.ejecutar(() -> {
            trabajo.run();
            return true;
        }, hecho -> alTerminar.run(), e -> {
            if (e instanceof ValidacionException) {
                alFallar.accept(e.getMessage());
                return;
            }
            e.printStackTrace(); // el detalle técnico, a la consola
            alFallar.accept("No se pudo imprimir por un problema técnico. Revisa la impresora y vuelve a intentarlo.");
        });
    }

    /** Abre el cajón para entregar o guardar efectivo, si está conectado a la impresora. Si no se abre, se ve: no se avisa. */
    public static void abrirCajon() {
        mandar(() -> Contenedor.tickets().abrirCajon(), () -> { }, texto -> System.err.println("Cajón: " + texto));
    }

    /** ¿El jefe ya eligió impresora? Ante un fallo de la base, no se ofrece imprimir. */
    public static boolean hayImpresora() {
        try {
            return Contenedor.tickets().ajustes().hayImpresora();
        } catch (RuntimeException e) {
            e.printStackTrace();
            return false;
        }
    }
}
