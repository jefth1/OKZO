package com.pos.core.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Códigos de barras. En los de puros números los ceros de la izquierda no cuentan (así los define GS1): el mismo
 * producto quedó guardado con ellos o sin ellos según el programa que lo capturó, y el lector los manda o no según cómo
 * esté configurado. Uno impreso de 12 números que empieza con cero también llega como 11 o como 13.
 */
public final class Codigos {

    /** Uno corto es una clave de la tienda, o una cantidad: ahí "05" y "5" no son lo mismo. */
    private static final Pattern LARGO = Pattern.compile("0*[1-9][0-9]{5,}");
    /** Los impresos en el producto. El de 8 que empieza con cero (UPC-E) se comprueba de otra manera: no se revisa. */
    private static final Pattern IMPRESO = Pattern.compile("[1-9][0-9]{7}|[0-9]{12,13}");
    /** Lo más largo que trae la etiqueta de un producto o de su caja. */
    private static final int MAS_LARGO = 14;

    private Codigos() {
    }

    /** El número sin sus ceros de la izquierda si es largo; cualquier otro código, tal cual. Dos iguales son el mismo. */
    public static String sinCeros(String codigo) {
        return LARGO.matcher(codigo).matches() ? codigo.replaceFirst("^0+", "") : codigo;
    }

    /** Las formas en que pudo quedar guardado: primero tal cual y después con menos o más ceros a la izquierda. */
    public static List<String> formas(String codigo) {
        List<String> formas = new ArrayList<>();
        formas.add(codigo);
        if (LARGO.matcher(codigo).matches()) {
            for (String forma = sinCeros(codigo); forma.length() <= MAS_LARGO; forma = "0" + forma) {
                if (!forma.equals(codigo)) {
                    formas.add(forma);
                }
            }
        }
        return formas;
    }

    /**
     * ¿El último número comprueba a los demás? En un código impreso siempre; si no, alguno se tecleó mal. De los que
     * inventa la tienda no se sabe: se dan por buenos.
     */
    public static boolean cuadra(String codigo) {
        if (!IMPRESO.matcher(codigo).matches()) {
            return true;
        }
        int suma = 0;
        for (int i = 0; i < codigo.length(); i++) {
            int numero = codigo.charAt(codigo.length() - 1 - i) - '0';
            suma += i % 2 == 0 ? numero : numero * 3;
        }
        return suma % 10 == 0;
    }
}
