package com.pos.core.model;

/** Roles del sistema. Solo hay dos: quien cobra y quien manda. */
public enum Rol {

    /** Cajero: opera la caja y entra con PIN de 4 dígitos. */
    TRABAJADOR("Cajero"),

    /** Jefe: administra y supervisa; entra con contraseña. */
    ADMINISTRADOR("Jefe");

    private final String etiqueta;

    Rol(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** Nombre que se muestra en pantalla. */
    public String etiqueta() {
        return etiqueta;
    }
}
