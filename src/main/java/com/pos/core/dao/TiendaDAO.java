package com.pos.core.dao;

import com.pos.core.model.AjustesTicket;
import java.util.Optional;

/** Datos generales de la tienda. */
public interface TiendaDAO {

    Optional<String> obtenerNombre();

    void guardarNombre(String nombre);

    /** ¿Inicio debe avisar al jefe que revise los permisos de los cajeros? (Tienda que actualizó a la 1.0.1.) */
    boolean revisarPermisos();

    /** El jefe ya vio el aviso de permisos. */
    void permisosRevisados();

    /** Cómo se imprime el ticket. */
    AjustesTicket ajustesTicket();

    void guardarAjustesTicket(AjustesTicket ajustes);
}
