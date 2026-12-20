package com.pos.core.model;

/**
 * Registro de un directorio (proveedor o cliente): nombre, teléfono y notas.
 *
 * @param diasVisita días en que viene el proveedor (ver {@link DiasVisita}); 0 = sin día fijo, y siempre en clientes
 */
public record Contacto(long id, String nombre, String telefono, String notas, boolean activo, int diasVisita) {
}
