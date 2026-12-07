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

    /**
     * Igual que {@link #registrar(Integer, Evento, String)}, guardando además el id del jefe que
     * autorizó la operación (cancelación, devolución).
     */
    void registrar(Integer usuarioId, Integer autorizoId, Evento evento, String detalle);

    /** El registro más reciente de ese evento, si hay. */
    java.util.Optional<Registro> ultimo(Evento evento);

    /** Registros de ese evento con id mayor a {@code despuesDe}, del más antiguo al más reciente. */
    List<Registro> desde(Evento evento, long despuesDe);

    /** Últimos registros, del más reciente al más antiguo. */
    List<Registro> ultimos(int limite);

    record Registro(long id, String fecha, Integer usuarioId, Integer autorizoId, Evento evento, String detalle) {
    }
}
