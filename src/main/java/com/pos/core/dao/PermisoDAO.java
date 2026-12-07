package com.pos.core.dao;

import com.pos.core.model.Permiso;
import java.util.Map;
import java.util.Set;

/** Permisos concedidos a cada cajero (el jefe los tiene todos y no se guardan). */
public interface PermisoDAO {

    /** Permisos del usuario; vacío si no tiene ninguno. Los nombres que esta versión no conoce se ignoran. */
    Set<Permiso> de(int usuarioId);

    /** Permisos de todos los usuarios con al menos uno, por id (para la lista de Usuarios). */
    Map<Integer, Set<Permiso>> deTodos();

    /** Reemplaza los permisos del usuario por estos. */
    void guardar(int usuarioId, Set<Permiso> permisos);
}
