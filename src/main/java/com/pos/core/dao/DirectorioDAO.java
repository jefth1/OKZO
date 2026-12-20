package com.pos.core.dao;

import com.pos.core.model.Contacto;
import java.util.List;
import java.util.Optional;

/** Directorio de proveedores o de clientes (misma forma, distinta tabla). */
public interface DirectorioDAO {

    /** Por nombre; con o sin los desactivados. */
    List<Contacto> listar(boolean incluirInactivos);

    Optional<Contacto> buscarPorId(long id);

    /** Mismo nombre sin distinguir mayúsculas ni acentos en mayúscula ("ÁGUILA" = "águila"). */
    Optional<Contacto> buscarPorNombre(String nombre);

    /** @return id generado */
    long insertar(String nombre, String telefono, String notas);

    void actualizar(long id, String nombre, String telefono, String notas, boolean activo);

    /** Días en que viene el proveedor ({@link com.pos.core.model.DiasVisita}). Solo el directorio de proveedores. */
    void cambiarDias(long id, int dias);
}
