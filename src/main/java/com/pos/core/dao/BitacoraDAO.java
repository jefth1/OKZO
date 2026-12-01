package com.pos.core.dao;

import com.pos.core.model.Evento;
import java.util.List;

/** Bitácora de auditoría: solo se agrega, nunca se edita ni se borra. */
public interface BitacoraDAO {

    /**
     * @param usuarioId quién hizo la acción, o null si no hay sesión (p. ej. configuración inicial)
     * @param detalle   descripción legible; nunca incluir PIN, contraseñas ni hashes
     */
    void registrar(Integer usuarioId, Evento evento, String detalle);

    /** Últimos registros, del más reciente al más antiguo. */
    List<Registro> ultimos(int limite);

    record Registro(long id, String fecha, Integer usuarioId, Evento evento, String detalle) {
    }
}
