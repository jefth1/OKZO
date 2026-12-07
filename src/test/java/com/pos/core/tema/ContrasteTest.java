package com.pos.core.tema;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.core.tema.Opciones.ModoColor;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Verifica el contraste WCAG (≥ 4.5:1 para texto) de los pares de colores que realmente se
 * usan juntos en la interfaz, en las 8 paletas. Si alguien cambia un color y rompe la
 * legibilidad, esta prueba falla.
 */
class ContrasteTest {

    private static final double MINIMO = 4.5;

    @Test
    void todosLosTextosSeLeenEnLasOchoPaletas() {
        List<String> fallas = new ArrayList<>();
        for (Estacion e : Estacion.values()) {
            for (ModoColor m : ModoColor.values()) {
                Paleta p = e.paleta(m);
                Estacion.ColoresEstado estados = Estacion.estados(m);
                String nombre = e + "/" + m;
                revisar(fallas, nombre, "texto/fondo", p.texto(), p.fondo());
                revisar(fallas, nombre, "texto/superficie-2", p.texto(), p.superficie2());
                // La pastilla del usuario y la identidad sola en la barra (:sola)
                revisar(fallas, nombre, "texto/superficie", p.texto(), p.superficie());
                revisar(fallas, nombre, "texto-suave/superficie", p.textoSuave(), p.superficie());
                revisar(fallas, nombre, "texto-suave/fondo", p.textoSuave(), p.fondo());
                revisar(fallas, nombre, "texto-primario/primario", p.textoPrimario(), p.primario());
                revisar(fallas, nombre, "acento/superficie", p.acento(), p.superficie());
                revisar(fallas, nombre, "acento/superficie-2 (renglón elegido)", p.acento(), p.superficie2());
                revisar(fallas, nombre, "error/superficie", estados.error(), p.superficie());
                revisar(fallas, nombre, "error/fondo", estados.error(), p.fondo());
                revisar(fallas, nombre, "exito/superficie", estados.exito(), p.superficie());
                revisar(fallas, nombre, "aviso/superficie", estados.aviso(), p.superficie());
                revisar(fallas, nombre, "aviso/superficie-2 (renglón elegido)", estados.aviso(), p.superficie2());
                // Barra superior: el texto directo va a la izquierda (cielo-1 y cielo-2);
                // a la derecha se usa la pastilla (texto sobre superficie)
                revisar(fallas, nombre, "texto-cielo/cielo-1", p.textoCielo(), p.cielo1());
                revisar(fallas, nombre, "texto-cielo/cielo-2", p.textoCielo(), p.cielo2());
                // Indicadores de estado (no son texto): WCAG pide ≥ 3:1
                revisarIndicador(fallas, nombre, "contorno/superficie", p.contorno(), p.superficie());
                revisarIndicador(fallas, nombre, "contorno/superficie-2", p.contorno(), p.superficie2());
                revisarIndicador(fallas, nombre, "contorno/fondo", p.contorno(), p.fondo());
                revisarIndicador(fallas, nombre, "anillo de foco/fondo", p.texto(), p.fondo());
            }
        }
        assertTrue(fallas.isEmpty(), "Contraste insuficiente:\n" + String.join("\n", fallas));
    }

    private static void revisar(List<String> fallas, String paleta, String par, String a, String b) {
        double c = contraste(a, b);
        if (c < MINIMO) {
            fallas.add(String.format("%s %s = %.2f", paleta, par, c));
        }
    }

    private static void revisarIndicador(List<String> fallas, String paleta, String par, String a, String b) {
        double c = contraste(a, b);
        if (c < 3.0) {
            fallas.add(String.format("%s %s = %.2f (indicador, mínimo 3)", paleta, par, c));
        }
    }

    static double contraste(String a, String b) {
        double la = luminancia(a);
        double lb = luminancia(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminancia(String hex) {
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = Integer.parseInt(hex.substring(1 + i * 2, 3 + i * 2), 16) / 255.0;
            c[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }
}
