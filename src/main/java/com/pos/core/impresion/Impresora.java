package com.pos.core.impresion;

import com.pos.core.model.AjustesTicket;
import java.util.List;

/** La impresora de tickets de esta computadora. Las pruebas usan una de mentira. */
public interface Impresora {

    /** Nombres de las impresoras instaladas (la predeterminada primero). Puede tardar: no llamar desde la pantalla. */
    List<String> disponibles();

    /**
     * Manda a imprimir y regresa cuando el sistema recibió el trabajo (puede tardar: no llamar desde la pantalla).
     *
     * @param lineas     lo que se imprime; vacío = nada (solo el cajón)
     * @param abrirCajon abre el cajón de dinero conectado a la impresora
     * @throws com.pos.core.service.ValidacionException si la impresora no está o no aceptó el trabajo, con qué hacer
     */
    void imprimir(AjustesTicket ajustes, List<LineaTicket> lineas, boolean abrirCajon);
}
