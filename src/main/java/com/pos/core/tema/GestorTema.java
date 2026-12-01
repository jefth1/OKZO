package com.pos.core.tema;

import com.pos.core.tema.Opciones.ModoColor;
import com.pos.core.tema.Opciones.ModoPantalla;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Aplica una {@link Apariencia} a la interfaz.
 *
 * <p>Funciona en dos capas:
 * <ol>
 *   <li>{@code base.css}: estilos de todos los controles, escritos con variables {@code -okzo-*}.</li>
 *   <li>Hoja de colores generada en memoria a partir de la {@link Paleta}: define esas variables.</li>
 * </ol>
 * Cambiar de estación o de modo solo reemplaza la segunda hoja; no hay un .css por tema que mantener.
 */
public final class GestorTema {

    private static final String CSS_BASE = Objects.requireNonNull(
            GestorTema.class.getResource("/com/pos/css/base.css"),
            "Falta /com/pos/css/base.css").toExternalForm();

    private GestorTema() {
    }

    /** Aplica colores, tamaño de letra y densidad a la pantalla actual de la escena. */
    public static void aplicar(Scene escena, Apariencia apariencia) {
        escena.getStylesheets().setAll(CSS_BASE, hojaDeColores(apariencia));

        Parent raiz = escena.getRoot();
        // El tamaño base va en la raíz; base.css usa em, así que todo escala proporcionalmente
        raiz.setStyle("-fx-font-size: " + apariencia.letra().px() + "px;");
        raiz.getStyleClass().removeIf(clase -> clase.startsWith("densidad-"));
        raiz.getStyleClass().add(apariencia.densidad().claseCss());
    }

    /** Ajusta la ventana: normal, maximizada o pantalla completa. */
    public static void aplicarPantalla(Stage ventana, ModoPantalla modo) {
        switch (modo) {
            case VENTANA -> {
                ventana.setFullScreen(false);
                ventana.setMaximized(false);
            }
            case MAXIMIZADA -> {
                ventana.setFullScreen(false);
                ventana.setMaximized(true);
            }
            case PANTALLA_COMPLETA -> {
                ventana.setFullScreenExitHint("Presiona Esc para salir de pantalla completa");
                ventana.setFullScreen(true);
            }
        }
    }

    /**
     * CSS con las variables de color de la apariencia. Además de las variables propias
     * ({@code -okzo-*}) ajusta las de Modena ({@code -fx-base}, {@code -fx-accent}…) para que
     * los controles estándar (listas, menús, diálogos) también tomen el tema.
     */
    public static String cssColores(Apariencia apariencia) {
        Paleta p = apariencia.paleta();
        boolean oscuro = apariencia.modo() == ModoColor.OSCURO;
        return ".root {\n"
                + variable("fondo", p.fondo())
                + variable("superficie", p.superficie())
                + variable("superficie-2", p.superficie2())
                + variable("texto", p.texto())
                + variable("texto-suave", p.textoSuave())
                + variable("linea", p.linea())
                + variable("primario", p.primario())
                + variable("texto-primario", p.textoPrimario())
                + variable("acento", p.acento())
                + variable("cielo-1", p.cielo1())
                + variable("cielo-2", p.cielo2())
                + variable("cielo-3", p.cielo3())
                + variable("texto-cielo", p.textoCielo())
                // Colores de estado: iguales en todas las estaciones, ajustados al modo
                + variable("exito", oscuro ? "#86D9A8" : "#23774A")
                + variable("aviso", oscuro ? "#F2C46D" : "#9A6512")
                + variable("error", oscuro ? "#FF8E80" : "#B3261E")
                + "    -fx-base: " + p.superficie() + ";\n"
                + "    -fx-background: " + p.fondo() + ";\n"
                + "    -fx-control-inner-background: " + p.superficie() + ";\n"
                + "    -fx-accent: " + p.primario() + ";\n"
                + "    -fx-focus-color: " + p.primario() + ";\n"
                + "    -fx-faint-focus-color: transparent;\n"
                + "}\n";
    }

    /** Convierte la hoja de colores en una URL "data:" que JavaFX acepta como hoja de estilos. */
    static String hojaDeColores(Apariencia apariencia) {
        byte[] css = cssColores(apariencia).getBytes(StandardCharsets.UTF_8);
        return "data:text/css;base64," + Base64.getEncoder().encodeToString(css);
    }

    private static String variable(String nombre, String valor) {
        return "    -okzo-" + nombre + ": " + valor + ";\n";
    }
}
