package com.pos.core.model;

/**
 * Producto del catálogo.
 *
 * @param codigoBarras  puede ser null (p. ej. productos a granel sin etiqueta)
 * @param existencia    en milésimas de la unidad; puede quedar negativa (la venta no se bloquea por stock)
 * @param stockMinimo   en milésimas; por debajo se avisa para resurtir
 */
public record Producto(
        long id,
        String codigoBarras,
        String nombre,
        Long categoriaId,
        Long proveedorId,
        Unidad unidad,
        long precioCentavos,
        long costoCentavos,
        long existencia,
        long stockMinimo,
        boolean esAlcohol,
        boolean activo) {

    public boolean esGranel() {
        return unidad == Unidad.KG;
    }

    /**
     * ¿Hay que resurtirlo? Si la existencia es negativa (se vendió sin existencia registrada) o está en su
     * mínimo o por debajo. La misma regla usa la consulta {@code stockBajo} del DAO.
     */
    public boolean requiereResurtir() {
        return existencia < 0 || (stockMinimo > 0 && existencia <= stockMinimo);
    }
}
