package com.pos.core.dao;

import java.util.Optional;

/** Datos generales de la tienda. */
public interface TiendaDAO {

    Optional<String> obtenerNombre();

    void guardarNombre(String nombre);
}
