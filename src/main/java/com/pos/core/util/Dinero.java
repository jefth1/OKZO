package com.pos.core.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;

/**
 * Dinero en centavos ({@code long}). Nunca se usan {@code double} ni {@code float} para montos:
 * 0.1 + 0.2 no da 0.3 en punto flotante, y en una caja eso es dinero perdido.
 */
public final class Dinero {

    private Dinero() {
    }

    /** 123450 → "$1,234.50" (formato de México). */
    public static String formato(long centavos) {
        NumberFormat moneda = NumberFormat.getCurrencyInstance(Fechas.ES_MX);
        return moneda.format(BigDecimal.valueOf(centavos, 2));
    }

    /**
     * Convierte lo que escribe el usuario a centavos: "12.5", "20", "$1,234.50".
     *
     * <p>La coma solo se acepta como separador de miles bien formado ("1,234"). Una coma usada
     * como punto decimal ("12,50") se <b>rechaza</b>: quitarla en silencio convertiría $12.50 en $1,250.00.
     *
     * @throws IllegalArgumentException si el texto no es un monto válido, tiene más de 2 decimales
     *                                  o es demasiado grande
     */
    public static long aCentavos(String texto) {
        if (texto == null) {
            throw new IllegalArgumentException("Monto vacío");
        }
        String limpio = texto.trim();
        if (limpio.startsWith("$")) {
            limpio = limpio.substring(1).trim();
        }
        if (!limpio.matches("(\\d{1,3}(,\\d{3})+|\\d+)(\\.\\d{1,2})?")) {
            throw new IllegalArgumentException("Monto inválido: " + texto);
        }
        try {
            return new BigDecimal(limpio.replace(",", "")).movePointRight(2).longValueExact();
        } catch (ArithmeticException demasiadoGrande) {
            throw new IllegalArgumentException("Monto demasiado grande: " + texto, demasiadoGrande);
        }
    }

    /**
     * Importe de una cantidad a granel: precio por kg × gramos / 1000, redondeado al centavo
     * (medio centavo hacia arriba).
     */
    public static long importePorPeso(long centavosPorKg, long gramos) {
        return BigDecimal.valueOf(centavosPorKg)
                .multiply(BigDecimal.valueOf(gramos))
                .divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}
