package com.pos.core.model;

import com.pos.core.dao.ProductoDAO.TipoMovimiento;

/** Modelos del catálogo y del inventario que administra el jefe (Módulo 3, sección C). */
public final class Inventario {

    private Inventario() {
    }

    /** Categoría de productos ("Lácteos", "Botanas"…). Desactivada ya no se ofrece al dar de alta. */
    public record Categoria(long id, String nombre, boolean activa) {
    }

    /** Proveedor, para elegirlo. @param diasVisita días en que viene ({@link DiasVisita}); 0 = sin día fijo */
    public record Proveedor(long id, String nombre, String telefono, String notas, boolean activo, int diasVisita) {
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
            boolean esAlcohol,
            Long mayoreoCentavos) {

        /** Sin precio de mayoreo. */
        public DatosProducto(String codigoBarras, String nombre, Long categoriaId, Long proveedorId, Unidad unidad,
                             long precioCentavos, long costoCentavos, long stockMinimo, boolean esAlcohol) {
            this(codigoBarras, nombre, categoriaId, proveedorId, unidad, precioCentavos, costoCentavos, stockMinimo,
                    esAlcohol, null);
        }

        /** Los datos capturables de un producto tal como está guardado. */
        public static DatosProducto de(Producto p) {
            return new DatosProducto(p.codigoBarras(), p.nombre(), p.categoriaId(), p.proveedorId(), p.unidad(),
                    p.precioCentavos(), p.costoCentavos(), p.stockMinimo(), p.esAlcohol(), p.mayoreoCentavos());
        }
    }

    /** Filtros de la lista de productos del jefe. */
    public record FiltroProductos(String texto, Long categoriaId, boolean incluirInactivos, boolean soloStockBajo) {

        public static final FiltroProductos TODOS = new FiltroProductos("", null, false, false);
    }

    /**
     * Lo que propuso un cajero al dar de alta un producto, mientras el jefe no lo aprueba (G3c).
     *
     * @param propuestoPor nombre del cajero
     * @param unidad       unidad en que se capturó la cantidad (si el jefe cambia la unidad, la revisa)
     * @param cantidad     lo que llegó con el alta, en milésimas de {@code unidad}; 0 si no llegó nada. Sin movimiento
     *                     hasta que se apruebe
     * @param costoUnitarioCentavos costo de la factura, o null si no se capturó (o quien lo propuso no ve costos)
     */
    public record AltaPendiente(
            long productoId,
            int usuarioId,
            String propuestoPor,
            String fecha,
            Unidad unidad,
            long cantidad,
            Long costoUnitarioCentavos,
            Long proveedorId) {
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

    /** Resultado de una entrada o un ajuste: existencia antes y después (milésimas), en la unidad del movimiento. */
    public record CambioExistencia(long antes, long despues, Unidad unidad) {
    }

    /**
     * Lo que el jefe tiene a la vista al ajustar: la existencia y el último movimiento del producto.
     * Si al guardar cualquiera de los dos cambió (aunque el saldo sea el mismo: una venta y una entrada
     * por la misma cantidad), hubo movimientos mientras contaba y se le avisa.
     *
     * @param ultimoMovimientoId null si el producto aún no tiene movimientos
     */
    public record Referencia(long existencia, Long ultimoMovimientoId) {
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
