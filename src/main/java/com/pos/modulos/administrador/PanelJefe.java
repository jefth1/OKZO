package com.pos.modulos.administrador;

import com.pos.modulos.comun.Dialogo;
import java.util.function.Consumer;

/** Lo que una sección necesita del panel del jefe que la contiene. */
public interface PanelJefe {

    /** Abre un diálogo sobre el panel (bloquea lo de abajo y la barra superior). */
    <T> void mostrar(Dialogo<T> dialogo, Consumer<T> alAceptar);

    /** Cambia a otra sección. */
    void irA(Seccion seccion);

    /**
     * Cambia a otra sección, preparándola antes de mostrarla (p. ej. Productos con «Solo por aprobar» desde Inicio).
     * Si la sección no se puede abrir, no pasa nada.
     */
    void irA(Seccion seccion, Consumer<com.pos.modulos.administrador.secciones.VistaSeccion> preparar);

    /** ¿El jefe navega con tarjetas? (Entonces cada sección trae su botón para volver a Inicio.) */
    boolean conTarjetas();
}
