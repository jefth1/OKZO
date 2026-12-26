package com.pos.core.service;

import com.pos.core.dao.AparienciaDAO;
import com.pos.core.session.Sesion;
import com.pos.core.tema.Apariencia;
import java.util.Objects;
import java.util.Optional;

/** Apariencia personal de cada trabajador. */
public class AparienciaService {

    private final AparienciaDAO apariencias;

    public AparienciaService(AparienciaDAO apariencias) {
        this.apariencias = apariencias;
    }

    /** Vacío = el usuario nunca la ha configurado y debe pasar por el asistente. */
    public Optional<Apariencia> obtener(int usuarioId) {
        return apariencias.buscar(usuarioId);
    }

    public void guardar(int usuarioId, Apariencia apariencia) {
        apariencias.guardar(usuarioId, Objects.requireNonNull(apariencia));
    }

    /** ¿Quien tiene la sesión dejó desglosada esa pantalla? (Sin sesión, no.) */
    public boolean desglosado(String clave) {
        return Sesion.activa() && apariencias.desglosado(Sesion.usuario().id(), clave);
    }

    public void desglosar(String clave, boolean abierto) {
        if (Sesion.activa()) {
            apariencias.desglosar(Sesion.usuario().id(), clave, abierto);
        }
    }
}
