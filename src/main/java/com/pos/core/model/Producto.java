package com.pos.core.model;

/**
 * Producto del catálogo.
 *
 * @param codigoBarras  puede ser null (p. ej. productos a granel sin etiqueta)
 * @param existencia    en milésimas de la unidad; puede quedar negativa (la venta no se bloquea por stock)
 * @param stockMinimo   en milésimas; por debajo se avisa para resurtir
 * @param porAprobar    lo dio de alta un cajero y el jefe aún no lo aprueba: Caja no lo vende (G3c)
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
        boolean activo,
        boolean porAprobar,
        Long mayoreoCentavos) {

    /** Un producto aprobado (como el que da de alta el jefe) y sin precio de mayoreo. */
    public Producto(long id, String codigoBarras, String nombre, Long categoriaId, Long proveedorId, Unidad unidad,
                    long precioCentavos, long costoCentavos, long existencia, long stockMinimo, boolean esAlcohol,
                    boolean activo) {
        this(id, codigoBarras, nombre, categoriaId, proveedorId, unidad, precioCentavos, costoCentavos, existencia,
                stockMinimo, esAlcohol, activo, false, null);
    }

    /** El precio de mayoreo si de verdad es más barato que el normal; null si no tiene o ya no conviene. */
    public Long mayoreoVigente() {
        return mayoreoCentavos != null && mayoreoCentavos < precioCentavos ? mayoreoCentavos : null;
    }

    /** ¿Caja lo puede vender? Activo y ya aprobado por el jefe. */
    public boolean aLaVenta() {
        return activo && !porAprobar;
    }

    public boolean esGranel() {
        return unidad == Unidad.KG;
    }

    /**
     * ¿Hay que resurtirlo? Si se agotó o quedó en negativo (se vendió sin existencia registrada), aunque no tenga
     * mínimo, o si está en su mínimo o por debajo. Uno por aprobar no: su mercancía entra al aprobarlo. La misma regla
     * usa la consulta {@code stockBajo} del DAO.
     */
    public boolean requiereResurtir() {
        return !porAprobar && (existencia <= 0 || (stockMinimo > 0 && existencia <= stockMinimo));
    }

    /** La marca de resurtir: "Negativo", "Agotado" o "Bajo" (null si no hay que resurtir). */
    public String marcaResurtir() {
        if (!requiereResurtir()) {
            return null;
        }
        return existencia < 0 ? "Negativo" : existencia == 0 ? "Agotado" : "Bajo";
    }
}
