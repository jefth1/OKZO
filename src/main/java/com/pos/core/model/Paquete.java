package com.pos.core.model;

/**
 * Otra forma de vender un producto por pieza: el six, la caja, la cajetilla. No tiene existencia propia: al venderlo
 * salen sus piezas del inventario del producto.
 *
 * @param nombre       cómo se le dice en la tienda («Six», «Caja», «Cajetilla»)
 * @param piezas       cuántas piezas del producto trae (2 o más)
 * @param codigoBarras el del paquete, distinto al de la pieza; puede ser null
 */
public record Paquete(long id, long productoId, String nombre, int piezas, long precioCentavos, String codigoBarras) {
}
