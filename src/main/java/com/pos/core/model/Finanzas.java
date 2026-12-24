package com.pos.core.model;

import com.pos.core.model.Reportes.Periodo;
import java.util.Arrays;
import java.util.List;

/**
 * Compras a proveedores y dinero que entra y sale sin ser una venta. Montos en centavos, cantidades en milésimas.
 *
 * <p>Tres cosas que no hay que confundir:
 * <ul>
 *   <li><b>Invertido</b>: lo que costó la mercancía que se compró. No baja la ganancia: sigue siendo de la tienda
 *       hasta que se vende, y entonces se resta como costo de lo vendido.</li>
 *   <li><b>Gasto</b>: dinero que se fue y no vuelve (luz, renta, bolsas). Sí baja la ganancia.</li>
 *   <li><b>Retiro y cambio</b>: dinero del dueño que cambia de lugar. No es ganancia ni gasto.</li>
 * </ul>
 */
public final class Finanzas {

    private Finanzas() {
    }

    public enum TipoDinero { ENTRADA, SALIDA }

    /** Por qué entró o salió el dinero. Se guarda por su nombre de enum: no renombrar las constantes. */
    public enum Concepto {
        PROVEEDOR(TipoDinero.SALIDA, "Pago a proveedor"),
        GASTO(TipoDinero.SALIDA, "Gasto"),
        RETIRO(TipoDinero.SALIDA, "Retiro del jefe"),
        CAMBIO(TipoDinero.ENTRADA, "Cambio o fondo"),
        OTRO_INGRESO(TipoDinero.ENTRADA, "Otro ingreso"),
        /** Un cliente pagó de lo que debía. No es ganancia: la venta ya contó el día que se fió. */
        ABONO(TipoDinero.ENTRADA, "Abono de fiado");

        private final TipoDinero tipo;
        private final String etiqueta;

        Concepto(TipoDinero tipo, String etiqueta) {
            this.tipo = tipo;
            this.etiqueta = etiqueta;
        }

        public TipoDinero tipo() {
            return tipo;
        }

        public String etiqueta() {
            return etiqueta;
        }

        /** Un gasto o un ingreso sin decir de qué no sirve para saber en qué se va el dinero. */
        public boolean exigeDetalle() {
            return this == GASTO || this == OTRO_INGRESO;
        }

        /** Los que se eligen al registrar una entrada o salida. Los abonos se reciben desde la cuenta del cliente. */
        public static List<Concepto> de(TipoDinero tipo) {
            return Arrays.stream(values()).filter(c -> c.tipo == tipo && c != ABONO).toList();
        }
    }

    /**
     * Una entrada o salida de dinero.
     *
     * @param turnoId      turno de caja del que salió o al que entró; null = no pasó por el cajón
     * @param compraId     la compra que se pagó, o null
     * @param proveedor    nombre del proveedor de esa compra, o null
     * @param turnoAbierto el corte de ese turno aún no se hace (o no pasó por la caja): todavía se puede anular
     */
    public record MovimientoDinero(long id, Long turnoId, Concepto concepto, long montoCentavos, String detalle,
                                   Long compraId, String proveedor, String usuario, String fecha, boolean anulado,
                                   boolean turnoAbierto) {

        public boolean deCaja() {
            return turnoId != null;
        }

        /** Con signo: las salidas, en negativo. */
        public long conSigno() {
            return concepto.tipo() == TipoDinero.SALIDA ? -montoCentavos : montoCentavos;
        }

        /** "Bimbo · factura 12", "Luz" o, si no hay nada más que decir, "". */
        public String descripcion() {
            return proveedor == null ? detalle : detalle.isBlank() ? proveedor : proveedor + " · " + detalle;
        }
    }

    /** Entradas y salidas de la caja en un turno (sin ventas ni devoluciones). */
    public record TotalesDinero(long entradasCentavos, long salidasCentavos) {
    }

    /** De dónde salió el dinero de una compra. Se guarda por su nombre de enum: no renombrar las constantes. */
    public enum Pago {
        CAJA("De la caja"), FUERA("Con otro dinero"), PENDIENTE("Queda a deber");

        private final String etiqueta;

        Pago(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String etiqueta() {
            return etiqueta;
        }
    }

    /**
     * Un producto de la compra, como se captura.
     *
     * @param unidad                unidad con la que se escribió la cantidad
     * @param costoUnitarioCentavos a cuánto salió cada unidad; null = se calcula del importe
     * @param importeCentavos       lo que se pagó por todo el renglón; null = cantidad por costo
     */
    public record RenglonCompra(long productoId, Unidad unidad, long cantidad, Long costoUnitarioCentavos,
                                Long importeCentavos) {
    }

    /**
     * Una compra a un proveedor, o una entrada suelta que se registró desde Inventario (id null).
     *
     * @param productos          cuántos productos distintos trae
     * @param detalladoCentavos  cuánto suman sus productos con costo
     * @param detalle            los productos ("Leche entera 1 L, Crema 200 ml y 3 más") o "" si no trae
     * @param pago               null en una entrada suelta: no se anotó cómo se pagó
     */
    public record Compra(Long id, long proveedorId, String proveedor, String fecha, long totalCentavos, Pago pago,
                         String pagadaEn, String nota, String usuario, int productos, long detalladoCentavos,
                         String detalle, boolean anulada) {

        public boolean suelta() {
            return id == null;
        }

        public boolean porPagar() {
            return pago == Pago.PENDIENTE && !anulada;
        }

        public boolean sinProductos() {
            return productos == 0;
        }
    }

    /**
     * Un producto que se le compra a un proveedor: porque es su proveedor habitual o porque ya entró mercancía de él.
     *
     * @param ultimaCompra         fecha de la última entrada de ese proveedor, o null si aún no hay
     * @param ultimoCostoCentavos  a cuánto se compró la última vez (o el del catálogo); 0 = no se sabe o no lo puede ver
     * @param cantidadComprada     todo lo que ha llegado de ese proveedor
     * @param gastadoCentavos      lo pagado por él a ese proveedor; 0 si quien mira no ve costos
     */
    public record ProductoDeProveedor(Producto producto, String ultimaCompra, long ultimoCostoCentavos,
                                      long cantidadComprada, long gastadoCentavos) {
    }

    /** Cifras de un proveedor. @param ultimaCompra null si aún no se le compra nada */
    public record ResumenProveedor(long proveedorId, String ultimaCompra, long mesCentavos, long totalCentavos,
                                   long porPagarCentavos) {

        public static ResumenProveedor vacio(long proveedorId) {
            return new ResumenProveedor(proveedorId, null, 0, 0, 0);
        }
    }

    /** Un renglón de «en qué se fue»: un proveedor o un tipo de gasto, cuántas veces y cuánto. */
    public record TotalPorNombre(String nombre, int veces, long totalCentavos) {
    }

    /**
     * Lo que se ganó y lo que se invirtió en un periodo, leído de una sola vez para que las cifras cuadren entre sí.
     *
     * @param ventasNetasCentavos  vendido menos devoluciones
     * @param costoVendidoCentavos lo que había costado la mercancía que se vendió
     * @param invertidoCentavos    mercancía comprada en el periodo, pagada o no
     * @param enMercanciaCentavos  lo que costó la mercancía que hay hoy en la tienda (no depende del periodo)
     * @param porPagarCentavos     lo que se debe hoy a los proveedores (no depende del periodo)
     * @param porCobrarCentavos    lo que deben hoy los clientes a los que se les fió (no depende del periodo)
     * @param productosSinCosto    productos vendidos sin costo registrado: la ganancia sale más alta de lo real
     */
    public record ResumenDinero(Periodo periodo, long ventasNetasCentavos, long costoVendidoCentavos,
                                long gastosCentavos, long otrosIngresosCentavos, long retirosCentavos,
                                long invertidoCentavos, long enMercanciaCentavos, long porPagarCentavos,
                                long porCobrarCentavos, int productosSinCosto,
                                List<MovimientoDinero> movimientos, List<TotalPorNombre> porProveedor,
                                List<TotalPorNombre> porGasto) {

        public ResumenDinero {
            movimientos = List.copyOf(movimientos);
            porProveedor = List.copyOf(porProveedor);
            porGasto = List.copyOf(porGasto);
        }

        /** Ventas − costo de lo vendido − gastos + otros ingresos. Lo invertido no se resta (se restaría dos veces). */
        public long gananciaCentavos() {
            return ventasNetasCentavos - costoVendidoCentavos - gastosCentavos + otrosIngresosCentavos;
        }
    }
}
