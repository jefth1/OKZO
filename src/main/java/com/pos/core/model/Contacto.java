package com.pos.core.model;

/** Registro de un directorio (proveedor o cliente): nombre, teléfono y notas. */
public record Contacto(long id, String nombre, String telefono, String notas, boolean activo) {
}
