package com.pos.core.model;

import com.pos.core.util.Dinero;
import java.math.BigDecimal;

/**
 * Cómo se vende un producto. Las cantidades se guardan en <b>milésimas</b> de la unidad:
 * 1 pieza = 1000 y 1 kg = 1000 (gramos). Así piezas y granel comparten la misma aritmética entera.
 */
public enum Unidad {

    PIEZA("pza", "Pieza"),
    KG("kg", "Kg");

    /** "3x24": tres cajas de veinticuatro. */
    private static final java.util.regex.Pattern CAJAS = java.util.regex.Pattern.compile("(\\d{1,3})\\s*[xX×*]\\s*(\\d{1,3})");

    /** Milésimas en una unidad completa. */
    public static final long MIL = 1000;

    private final String abreviatura;
    private final String etiqueta;

    Unidad(String abreviatura, String etiqueta) {
        this.abreviatura = abreviatura;
        this.etiqueta = etiqueta;
    }

    /** "Pieza" o "Kg" (Excel y la plantilla de importación). */
    public String etiqueta() {
        return etiqueta;
    }

    public String abreviatura() {
        return abreviatura;
    }

    /**
     * Importe de una cantidad a un precio por unidad.
     * Pieza: precio × piezas (exacto). Kg: precio por kg × gramos / 1000, redondeado al centavo.
     */
    public long importe(long precioCentavos, long cantidadMilesimas) {
        return this == PIEZA
                ? Math.multiplyExact(precioCentavos, cantidadMilesimas / MIL)
                : Dinero.importePorPeso(precioCentavos, cantidadMilesimas);
    }

    /**
     * Convierte lo que escribe el cajero a milésimas: pieza = entero ("3" → 3000) o cajas por piezas ("3x24" → 72
     * piezas); kg = hasta 3 decimales ("0.35" → 350, "1" → 1000).
     *
     * @throws IllegalArgumentException si el texto no es una cantidad válida para la unidad
     */
    public long leer(String texto) {
        String limpio = texto == null ? "" : texto.trim();
        java.util.regex.Matcher cajas = CAJAS.matcher(limpio);
        if (this == PIEZA && cajas.matches()) {
            return Long.parseLong(cajas.group(1)) * Long.parseLong(cajas.group(2)) * MIL;
        }
        String patron = this == PIEZA ? "\\d{1,6}" : "\\d{1,6}(\\.\\d{1,3})?|\\.\\d{1,3}";
        if (!limpio.matches(patron)) {
            throw new IllegalArgumentException("Cantidad inválida: " + texto);
        }
        return new BigDecimal(limpio).movePointRight(3).longValueExact();
    }

    /** Texto para pantalla: "3" (piezas) o "0.350 kg". */
    public String formato(long cantidadMilesimas) {
        if (this == PIEZA) {
            return Long.toString(cantidadMilesimas / MIL);
        }
        return BigDecimal.valueOf(cantidadMilesimas, 3).toPlainString() + " kg";
    }
}
