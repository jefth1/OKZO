package com.pos.core.model;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Lo que el jefe puede permitir a cada cajero cuando él no está (G3). El jefe los tiene todos.
 *
 * <p>Se guardan por su nombre de enum (tabla {@code permisos_usuario}): no renombrar las constantes.
 */
public enum Permiso {

    VER_INVENTARIO("Ver productos e inventario", "Productos, existencias y movimientos, sin costos.",
            "ver productos e inventario", true, false),
    REGISTRAR_ENTRADAS("Registrar entradas", "Entrada de mercancía con proveedor y costo de la factura.",
            "registrar entradas de mercancía", true, true),
    PROVEEDORES("Proveedores", "Ver y agregar proveedores. Editarlos y desactivarlos sigue siendo tuyo.",
            "ver o agregar proveedores", true, false),
    ALTA_PRODUCTOS("Alta y edición de productos",
            "Proponer productos nuevos (tú los apruebas) y cambiar nombre, código, categoría, proveedor y mínimo.",
            "dar de alta o editar productos", false, true),
    AJUSTAR_EXISTENCIAS("Ajustar existencias", "Merma, conteo y correcciones, con motivo.",
            "ajustar existencias", false, true),
    PRECIOS_Y_COSTOS("Cambiar precios y costos", "Precio, costo y unidad de productos existentes. También ve costos.",
            "cambiar precios y costos", false, true);

    private final String etiqueta;
    private final String descripcion;
    private final String accion;
    private final boolean porOmision;
    private final boolean necesitaVer;

    Permiso(String etiqueta, String descripcion, String accion, boolean porOmision, boolean necesitaVer) {
        this.etiqueta = etiqueta;
        this.descripcion = descripcion;
        this.accion = accion;
        this.porOmision = porOmision;
        this.necesitaVer = necesitaVer;
    }

    /** Nombre de la casilla («Registrar entradas»). */
    public String etiqueta() {
        return etiqueta;
    }

    /** Qué permite, para el jefe que lo concede. */
    public String descripcion() {
        return descripcion;
    }

    /** Para el aviso al cajero: «No tienes permiso para {accion}». */
    public String accion() {
        return accion;
    }

    /**
     * Si exige «Ver productos e inventario»: registrar, editar o ajustar algo que no se puede ver no tiene sentido.
     */
    public boolean necesitaVer() {
        return necesitaVer;
    }

    /** Los que recibe un cajero nuevo (y los que ya existían al actualizar a la 1.0.1). */
    public static Set<Permiso> porOmision() {
        EnumSet<Permiso> s = EnumSet.noneOf(Permiso.class);
        Arrays.stream(values()).filter(p -> p.porOmision).forEach(s::add);
        return Collections.unmodifiableSet(s);
    }
}
