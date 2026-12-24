package com.pos.core.model;

/**
 * Lo que se elige en Caja al escanear o buscar: un producto tal cual, o un paquete de él.
 *
 * @param paquete null si se vende el producto (la pieza o el kilo)
 */
public record Articulo(Producto producto, Paquete paquete) {

    public static Articulo de(Producto producto) {
        return new Articulo(producto, null);
    }

    /** "Cerveza lata 355 ml" o "Cerveza lata 355 ml · Six". */
    public String nombre() {
        return paquete == null ? producto.nombre() : producto.nombre() + " · " + paquete.nombre();
    }

    public long precioCentavos() {
        return paquete == null ? producto.precioCentavos() : paquete.precioCentavos();
    }

    public String codigoBarras() {
        return paquete == null ? producto.codigoBarras() : paquete.codigoBarras();
    }

    /** Piezas del producto que lleva cada unidad que se vende. */
    public int piezas() {
        return paquete == null ? 1 : paquete.piezas();
    }

    public Long paqueteId() {
        return paquete == null ? null : paquete.id();
    }
}
