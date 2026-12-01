package com.pos.core.model;

import com.pos.core.util.Dinero;
import java.math.BigDecimal;

/**
 * Cómo se vende un producto. Las cantidades se guardan en <b>milésimas</b> de la unidad:
 * 1 pieza = 1000 y 1 kg = 1000 (gramos). Así piezas y granel comparten la misma aritmética entera.
 */
public enum Unidad {

    PIEZA("pza"),
    KG("kg");

    /** Milésimas en una unidad completa. */
    public static final long MIL = 1000;

    private final String abreviatura;

    Unidad(String abreviatura) {
        this.abreviatura = abreviatura;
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

    /** Texto para pantalla: "3" (piezas) o "0.350 kg". */
    public String formato(long cantidadMilesimas) {
        if (this == PIEZA) {
            return Long.toString(cantidadMilesimas / MIL);
        }
        return BigDecimal.valueOf(cantidadMilesimas, 3).toPlainString() + " kg";
    }
}
