package com.pos.modulos.comun;

/**
 * Opción de una lista desplegable (categoría, proveedor) con su id; id null para "ninguna" o
 * "todas". Se muestra con su nombre.
 */
public record Elegible(Long id, String nombre) {

    @Override
    public String toString() {
        return nombre;
    }
}
