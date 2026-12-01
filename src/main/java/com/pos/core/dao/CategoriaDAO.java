package com.pos.core.dao;

import com.pos.core.model.Inventario.Categoria;
import java.util.List;
import java.util.Optional;

/** Categorías de productos. */
public interface CategoriaDAO {

    /** Por nombre (sin distinguir mayúsculas); con o sin las desactivadas. */
    List<Categoria> listar(boolean incluirInactivas);

    Optional<Categoria> buscarPorId(long id);

    /** Coincidencia exacta sin distinguir mayúsculas. */
    Optional<Categoria> buscarPorNombre(String nombre);

    /** @return id generado */
    long insertar(String nombre);

    void actualizar(long id, String nombre, boolean activa);

    /** Productos activos de la categoría (para avisar al desactivarla). */
    int contarProductosActivos(long id);
}
