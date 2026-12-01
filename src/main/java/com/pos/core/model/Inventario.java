package com.pos.core.model;

import com.pos.core.dao.ProductoDAO.TipoMovimiento;

/** Modelos del catálogo y del inventario que administra el jefe (Módulo 3, sección C). */
public final class Inventario {

    private Inventario() {
    }

    /** Categoría de productos ("Lácteos", "Botanas"…). Desactivada ya no se ofrece al dar de alta. */
    public record Categoria(long id, String nombre, boolean activa) {
    }

    /** Proveedor (su directorio completo llega en la sección D). */
    public record Proveedor(long id, String nombre, String telefono, String notas, boolean activo) {
    }

    /**
     * Lo que el jefe captura de un producto. La existencia no va aquí: solo cambia con movimientos de
     * inventario (entrada, ajuste, venta, devolución).
     *
     * @param codigoBarras null o vacío si no tiene (p. ej. granel)
     * @param stockMinimo  en milésimas de la unidad
     */
    public record DatosProducto(
            String codigoBarras,
            String nombre,
            Long categoriaId,
            Long proveedorId,
            Unidad unidad,
            long precioCentavos,
            long costoCentavos,
            long stockMinimo,
            boolean esAlcohol) {

        /** Los datos capturables de un producto tal como está guardado. */
        public static DatosProducto de(Producto p) {
            return new DatosProducto(p.codigoBarras(), p.nombre(), p.categoriaId(), p.proveedorId(), p.unidad(),
                    p.precioCentavos(), p.costoCentavos(), p.stockMinimo(), p.esAlcohol());
        }
    }

    /** Filtros de la lista de productos del jefe. */
    public record FiltroProductos(String texto, Long categoriaId, boolean incluirInactivos, boolean soloStockBajo) {

        public static final FiltroProductos TODOS = new FiltroProductos("", null, false, false);
    }

    /** Por qué se ajusta la existencia. */
    public enum MotivoAjuste {
        /** Se perdió mercancía (caducó, se rompió): se indica cuánto sale. */
        MERMA("Merma"),
        /** Se contó lo que hay en el anaquel: se indica la existencia real. */
        CONTEO("Conteo físico");

        private final String etiqueta;

        MotivoAjuste(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String etiqueta() {
            return etiqueta;
        }
    }

    /** Resultado de una entrada o un ajuste: existencia antes y después (milésimas). */
    public record CambioExistencia(long antes, long despues) {
    }

    /**
     * Renglón del historial de movimientos.
     *
     * @param cantidad       con signo, en milésimas (salidas negativas)
     * @param costoUnitario  solo en entradas con costo; si no, null
     * @param proveedor      nombre del proveedor de la entrada, o null
     */
    public record Movimiento(
            long id,
            long productoId,
            String producto,
            Unidad unidad,
            TipoMovimiento tipo,
            long cantidad,
            String referencia,
            String usuario,
            String fecha,
            Long costoUnitario,
            String proveedor) {
    }
}
