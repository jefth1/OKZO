package com.pos.core.model;

import java.util.Arrays;

/** El logo de la tienda como se guarda: un PNG ya recortado y reducido. No modificar el arreglo. */
public record LogoTicket(byte[] png) {

    /** Dos logos son iguales si la imagen es la misma (un record compararía la referencia del arreglo). */
    @Override
    public boolean equals(Object otro) {
        return otro instanceof LogoTicket l && Arrays.equals(png, l.png);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(png);
    }

    @Override
    public String toString() {
        return "LogoTicket[" + png.length + " bytes]";
    }
}
