package com.pos.core.dao;

import com.pos.core.model.Finanzas.Compra;
import com.pos.core.model.Finanzas.Pago;
import com.pos.core.model.Finanzas.ProductoDeProveedor;
import com.pos.core.model.Finanzas.ResumenProveedor;
import com.pos.core.model.Finanzas.TotalPorNombre;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Compras a proveedores. Sus productos son las entradas de {@code movimientos_inventario} con su {@code compra_id}; una
 * entrada con costo registrada suelta desde Inventario también cuenta como dinero invertido.
 */
public interface CompraDAO {

    /** @param pagadaEn null si queda a deber. @return id */
    long insertar(long proveedorId, int usuarioId, String fecha, long totalCentavos, Pago pago, String pagadaEn,
                  String nota);

    Optional<Compra> buscar(long id);

    /** @param pago cómo se pagó; {@link Pago#PENDIENTE} (con {@code pagadaEn} null) para que vuelva a deberse */
    void cambiarPago(long id, Pago pago, String pagadaEn);

    void anular(long id, int jefeId, String fecha);

    /** Lo que entró al inventario con la compra: id de producto → cantidad en milésimas. */
    Map<Long, Long> entradas(long compraId);

    /** Compras y entradas sueltas de ese proveedor, de la más reciente a la más antigua (incluye anuladas). */
    List<Compra> deProveedor(long proveedorId, int limite);

    /** Las que se le deben, de la más antigua a la más reciente. */
    List<Compra> porPagar(long proveedorId);

    /**
     * La compra más reciente (desde esa fecha) a la que le faltan productos: no tiene ninguno o, si se empezó a
     * detallar ese mismo día, aún no suman el total.
     */
    Optional<Compra> sinDetallar(long proveedorId, String desde, String hoy);

    /** Productos activos que se le compran (habituales o que ya entraron de él), por nombre. */
    List<ProductoDeProveedor> productosDe(long proveedorId);

    /** Cifras de cada proveedor al que ya se le compró algo. @param inicioMes desde cuándo cuenta «este mes» */
    Map<Long, ResumenProveedor> resumenes(String inicioMes);

    /** Mercancía comprada en el periodo, por proveedor, de más a menos. «Veces» son los días distintos. */
    List<TotalPorNombre> invertido(String desde, String hasta);

    /** Lo que costó la mercancía que hay hoy (existencia por costo); lo agotado o sin costo no suma. */
    long enMercancia();

    /** Lo que se debe hoy a todos los proveedores. */
    long totalPorPagar();
}
