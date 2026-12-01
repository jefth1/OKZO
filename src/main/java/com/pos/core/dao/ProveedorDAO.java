package com.pos.core.dao;

import com.pos.core.model.Inventario.Proveedor;
import java.util.List;
import java.util.Optional;

/**
 * Proveedores. En la sección C solo se leen (para elegirlos en productos y entradas); el alta y la
 * edición llegan con su directorio en la sección D.
 */
public interface ProveedorDAO {

    /** Por nombre; con o sin los desactivados. */
    List<Proveedor> listar(boolean incluirInactivos);

    Optional<Proveedor> buscarPorId(long id);
}
