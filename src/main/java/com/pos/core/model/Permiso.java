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
    REGISTRAR_ENTRADAS("Registrar entradas", "Entrada de mercancía con proveedor y costo de la factura. Ese costo queda "
            + "en la entrada; el costo del producto solo cambia con «Cambiar precios y costos».",
            "registrar entradas de mercancía", true, true),
    PROVEEDORES("Proveedores", "Ver y agregar proveedores. Editarlos y desactivarlos sigue siendo tuyo.",
            "ver o agregar proveedores", true, false),
    MOVER_DINERO("Entradas y salidas de dinero", "Pagar a proveedores y gastos con dinero de la caja, y anotar el cambio "
            + "que entra o lo que te llevas. Todo queda a su nombre y en el corte.",
            "registrar entradas o salidas de dinero", true, false),
    FIADO("Fiar y recibir abonos", "Fiar solo a los clientes que tú autorices, hasta su límite, y recibir lo que abonan. "
            + "Pasarse del límite pide tu contraseña.", "fiar ni recibir abonos", true, false),
    PRECIO_LIBRE("Artículo común y mayoreo", "Vender algo que no está en el catálogo escribiendo su nombre y su precio, y "
            + "aplicar el precio de mayoreo que tú le pusiste a un producto.",
            "vender artículos comunes ni aplicar el precio de mayoreo", true, false),
    ALTA_PRODUCTOS("Alta y edición de productos",
            "Proponer productos nuevos (tú los apruebas), cambiar nombre, código, categoría, proveedor y mínimo, y "
                    + "marcar un producto como bebida alcohólica (quitar la marca sigue siendo tuyo).",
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
