package com.pos.core.dao;

import com.pos.core.tema.Apariencia;
import java.util.Optional;

/** Apariencia guardada de cada usuario. */
public interface AparienciaDAO {

    /** Vacío si el usuario aún no ha pasado por el asistente de apariencia. */
    Optional<Apariencia> buscar(int usuarioId);

    /** Crea o reemplaza la apariencia del usuario. */
    void guardar(int usuarioId, Apariencia apariencia);

    /** ¿Dejó desglosada esa pantalla? */
    boolean desglosado(int usuarioId, String clave);

    void desglosar(int usuarioId, String clave, boolean abierto);
}
