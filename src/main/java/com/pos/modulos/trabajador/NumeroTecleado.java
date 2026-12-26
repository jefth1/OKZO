package com.pos.modulos.trabajador;

import com.pos.core.model.Unidad;
import com.pos.core.service.Ticket;
import java.util.regex.Pattern;

/**
 * El número que se teclea en Caja para el renglón elegido: cuántos son o cuánto pesa. Aquí están sus reglas, sin pantalla:
 * qué letras caben, cuánto vale y cuándo parece un dedazo.
 */
final class NumeroTecleado {

    /** Desde aquí casi siempre es un dedazo: se acepta, pero se avisa. */
    private static final long MUCHAS_PIEZAS = 100 * Unidad.MIL;
    private static final long MUCHOS_KILOS = 10 * Unidad.MIL;

    private static final Pattern PIEZAS = Pattern.compile("[1-9]\\d{0,2}");
    private static final Pattern KILOS = Pattern.compile("\\d{1,3}(\\.\\d{0,3})?|\\.\\d{0,3}");

    private final StringBuilder texto = new StringBuilder();

    boolean vacio() {
        return texto.isEmpty();
    }

    /** Lo que se ve en el renglón mientras se teclea. */
    String texto() {
        return texto.toString();
    }

    void poner(String nuevo) {
        texto.setLength(0);
        texto.append(nuevo);
    }

    void agregar(Unidad unidad, String letra) {
        texto.append(punto(unidad, letra));
    }

    void borrarUltima() {
        if (!texto.isEmpty()) {
            texto.setLength(texto.length() - 1);
        }
    }

    void limpiar() {
        texto.setLength(0);
    }

    /** ¿Con esa letra sigue siendo una cantidad? Si no, lo que se teclea es un código. */
    boolean cabe(Unidad unidad, String letra) {
        return parece(unidad, texto + punto(unidad, letra));
    }

    /** ¿Ese texto puede ser una cantidad, aunque esté a medias («0.»)? */
    static boolean parece(Unidad unidad, String texto) {
        return (unidad == Unidad.PIEZA ? PIEZAS : KILOS).matcher(texto).matches();
    }

    /** En el peso, la coma vale por el punto: «0,350» es lo mismo que «0.350». */
    private static String punto(Unidad unidad, String letra) {
        return unidad == Unidad.KG && ",".equals(letra) ? "." : letra;
    }

    /** En milésimas; 0 si todavía no es una cantidad que se pueda poner. */
    long milesimas(Unidad unidad) {
        try {
            return unidad.leer(texto.toString().replaceAll("\\.$", "")); // «2.» es 2
        } catch (IllegalArgumentException e) {
            return 0;
        }
    }

    /** Por qué no se puede poner esa cantidad, dicho para corregirla; null si se puede. */
    static String problema(Unidad unidad, long milesimas) {
        if (milesimas == 0) {
            return unidad == Unidad.KG ? "Teclea el peso en kilos, por ejemplo 0.350."
                    : "Teclea la cantidad con un número entero.";
        }
        if (unidad == Unidad.KG && milesimas > Ticket.MAX_GRAMOS) {
            return "Son demasiados kilos: el máximo es " + Ticket.MAX_GRAMOS / Unidad.MIL + "." + siEranGramos(milesimas);
        }
        return null;
    }

    /** Lo que se avisa después de poner una cantidad poco común en una tienda; null si es normal. */
    static String extrano(Unidad unidad, long milesimas, String nombre) {
        boolean granel = unidad == Unidad.KG;
        if (milesimas < (granel ? MUCHOS_KILOS : MUCHAS_PIEZAS)) {
            return null;
        }
        String gramos = granel ? siEranGramos(milesimas) : "";
        return "Quedaron " + unidad.formato(milesimas) + " de «" + nombre + "»."
                + (gramos.isEmpty() ? " Si no son tantos, teclea cuántos son y Enter." : gramos);
    }

    /** «35» en algo por kilo casi siempre son gramos: se dice cómo escribirlos. */
    private static String siEranGramos(long milesimas) {
        boolean entero = milesimas % Unidad.MIL == 0;
        return !entero ? "" : " Si eran gramos, teclea " + Unidad.KG.formato(milesimas / Unidad.MIL).replace(" kg", "")
                + " y Enter.";
    }
}
