package com.pos.app;

import com.pos.core.actualizacion.Actualizador;
import com.pos.core.actualizacion.Actualizador.Preparada;
import com.pos.core.actualizacion.VersionDisponible;
import com.pos.modulos.comun.SegundoPlano;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.util.Duration;

/**
 * Versiones nuevas de OKZO mientras la aplicación está abierta: busca al abrir y cada seis horas, en segundo plano, y
 * avisa a la pantalla que esté a la vista. Sin internet no pasa nada: se vuelve a intentar después.
 */
public final class Actualizaciones {

    private static final Duration CADA_CUANTO = Duration.hours(6); // hay tiendas que no apagan la computadora

    private static Actualizador actualizador;
    private static String aviso;
    private static final ReadOnlyObjectWrapper<VersionDisponible> disponible = new ReadOnlyObjectWrapper<>();
    private static Consumer<String> abrirPagina = direccion -> { };

    private Actualizaciones() {
    }

    /** Al abrir OKZO (ya se sabe que es la única ventana): ¿venía de una actualización? */
    static void alArrancar() {
        try {
            actualizador = Actualizador.deEstaComputadora().orElse(null);
            if (actualizador != null) {
                aviso = actualizador.alArrancar().map(r -> r.instalada()
                        ? "OKZO se actualizó a la versión " + r.version() + ". Tus datos están completos."
                        : "No se completó la actualización a la versión " + r.version() + ". Sigues con la "
                                + version() + " y tus datos están completos. El jefe puede intentarlo otra vez desde "
                                + "Inicio.").orElse(null);
            }
        } catch (IOException | RuntimeException e) {
            e.printStackTrace(); // las actualizaciones nunca impiden abrir la tienda
        }
    }

    /** Empieza a buscar versiones nuevas. */
    static void vigilar(Consumer<String> navegadorDeInternet) {
        abrirPagina = navegadorDeInternet;
        if (actualizador == null) {
            return;
        }
        buscar(hay -> { }, e -> System.out.println("No se pudo buscar una versión nueva: " + e.getMessage()));
        Timeline cada = new Timeline(new KeyFrame(CADA_CUANTO, e -> buscar(hay -> { }, error -> { })));
        cada.setCycleCount(Animation.INDEFINITE);
        cada.play();
    }

    /** ¿Este OKZO se instaló con un paquete? (Con Maven no hay nada que actualizar.) */
    public static boolean activas() {
        return actualizador != null;
    }

    /** La versión que está corriendo; solo si {@link #activas()}. */
    public static String version() {
        return actualizador.instalacion().version().toString();
    }

    /** La versión nueva que se encontró, o null. Solo cambia en el hilo de la pantalla. */
    public static ReadOnlyObjectProperty<VersionDisponible> disponible() {
        return disponible.getReadOnlyProperty();
    }

    /** Cómo terminó la actualización de la que viene OKZO, para el login (se entrega una sola vez). */
    public static Optional<String> tomarAviso() {
        String texto = aviso;
        aviso = null;
        return Optional.ofNullable(texto);
    }

    /** Busca ahora. Todo vuelve al hilo de la pantalla. @param alTerminar true si hay una versión nueva */
    public static void buscar(Consumer<Boolean> alTerminar, Consumer<RuntimeException> alFallar) {
        SegundoPlano.ejecutar(() -> {
            try {
                return actualizador.buscar();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, hallada -> {
            disponible.set(hallada.orElse(null));
            alTerminar.accept(hallada.isPresent());
        }, alFallar);
    }

    public static Actualizador actualizador() {
        return actualizador;
    }

    public static void abrirPaginaDeDescarga() {
        abrirPagina.accept(Actualizador.PAGINA);
    }

    /**
     * Cierra OKZO para instalar lo descargado: primero guarda como al cerrar la ventana (la venta en pantalla queda en
     * pausa) y después deja el ayudante esperando.
     *
     * @return false si algo no deja cerrar todavía (la pantalla ya lo explica)
     */
    public static boolean instalarYCerrar(Preparada lista) throws IOException {
        if (!Navegador.guardarAntesDeCerrar()) {
            return false;
        }
        Contenedor.tienda().anotarActualizacion(version(), lista.version().version().toString());
        actualizador.instalarAlCerrar(lista);
        Platform.exit();
        return true;
    }

    /**
     * {@code --comprobar-actualizacion}: la prueba de los paquetes en GitHub. Hace lo mismo que el botón del jefe, sin
     * pantallas. @return la versión que quedó por instalarse
     */
    static String comprobar() throws IOException {
        VersionDisponible v = actualizador.buscar().orElseThrow(() -> new IOException("No hay versión nueva"));
        if (!actualizador.instalacion().sePuedeActualizar()) {
            throw new IOException("Esta instalación no se puede actualizar sola");
        }
        actualizador.instalarAlCerrar(actualizador.descargar(v, a -> { }, () -> false).orElseThrow());
        return v.version().toString();
    }

    /** Solo pruebas de pantallas: como si este OKZO fuera un paquete y hubiera una versión nueva. */
    static void simular(Actualizador prueba, VersionDisponible nueva) {
        actualizador = prueba;
        disponible.set(nueva);
    }
}
