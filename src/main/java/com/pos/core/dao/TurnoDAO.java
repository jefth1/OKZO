package com.pos.core.dao;

import com.pos.core.model.Caja.Turno;
import java.util.Optional;

/** Turnos de caja. */
public interface TurnoDAO {

    /** El turno abierto, si lo hay (la base de datos garantiza que haya a lo más uno). */
    Optional<Turno> abierto();

    Optional<Turno> buscar(long id);

    /** @return id del turno nuevo */
    long abrir(int usuarioId, String fecha, long fondoCentavos);

    void cerrar(long turnoId, int usuarioId, String fecha, long esperado, long contado, long diferencia);
}
