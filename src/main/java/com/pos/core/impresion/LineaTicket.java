package com.pos.core.impresion;

/** Un renglón ya acomodado al ancho del papel. */
public record LineaTicket(String texto, Estilo estilo) {

    public enum Estilo {
        NORMAL,
        /** Negritas. */
        FUERTE,
        /** Letra al doble, centrada: caben la mitad de letras. */
        TITULO
    }
}
