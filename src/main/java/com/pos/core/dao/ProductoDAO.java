package com.pos.core.dao;

import com.pos.core.model.Inventario.AltaPendiente;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Producto;
import java.util.List;
import java.util.Optional;

/** Acceso al catálogo de productos y a su historial de existencias. */
public interface ProductoDAO {

    /** Producto activo con ese código de barras. */
    Optional<Producto> buscarPorCodigo(String codigoBarras);

    Optional<Producto> buscarPorId(long id);

    /** Productos a la venta (activos y aprobados) cuyo nombre o código contiene el texto (sin acentos ni mayúsculas). */
    List<Producto> buscarPorTexto(String texto, int limite);

    /**
     * Da de alta un producto con existencia 0. La existencia inicial se registra después con
     * {@link #moverExistencia} (ENTRADA), para que todo cambio de stock deje su movimiento.
     *
     * @return id generado
     * @throws IllegalArgumentException si el producto trae existencia distinta de 0
     */
    long insertar(Producto producto);

    /**
     * Suma {@code delta} (con signo, en milésimas) a la existencia y registra el movimiento.
     * Llamar dentro de la transacción de la operación que lo provoca.
     */
    void moverExistencia(long productoId, long delta, TipoMovimiento tipo, String referencia, int usuarioId,
                         String fecha);

    /**
     * Igual que {@link #moverExistencia(long, long, TipoMovimiento, String, int, String)}, guardando además
     * el costo unitario y el proveedor (entradas de mercancía). Ambos pueden ser null.
     */
    void moverExistencia(long productoId, long delta, TipoMovimiento tipo, String referencia, int usuarioId,
                         String fecha, Long costoUnitarioCentavos, Long proveedorId);

    /**
     * Igual, para mercancía que se compró: guarda además lo que se pagó por ella y su compra.
     *
     * @param importeCompraCentavos lo pagado por toda la cantidad, o null si no se sabe (o no fue una compra)
     * @param compraId              la compra de la que es parte, o null si la entrada es suelta
     */
    void moverExistencia(long productoId, long delta, TipoMovimiento tipo, String referencia, int usuarioId,
                         String fecha, Long costoUnitarioCentavos, Long proveedorId, Long importeCompraCentavos,
                         Long compraId);

    // ---------- Administración (jefe) ----------

    /** Producto con ese código, activo o no (el código es único en todo el catálogo). */
    Optional<Producto> buscarPorCodigoCualquiera(String codigoBarras);

    /** Productos según el filtro del jefe, por nombre. */
    List<Producto> listar(FiltroProductos filtro);

    /** Marca el producto como por aprobar y guarda lo que propuso el cajero (G3c). */
    void guardarAltaPendiente(AltaPendiente alta);

    /** Lo que propuso el cajero, si el producto sigue por aprobar. */
    Optional<AltaPendiente> altaPendiente(long productoId);

    /** Quita la marca de por aprobar y lo pendiente (la mercancía se registra aparte, como ENTRADA). */
    void aprobar(long productoId);

    /** Productos activos por aprobar. */
    int contarPorAprobar();

    /** Cambia los datos capturables; la existencia y el estado activo no se tocan aquí. */
    void actualizar(long id, DatosProducto datos);

    void cambiarActivo(long id, boolean activo);

    /** Último costo de compra (se actualiza con cada entrada que trae costo). */
    void cambiarCosto(long id, long costoCentavos);

    /** ¿Tiene algún movimiento de inventario? (Después del primero ya no se cambia su unidad.) */
    boolean tieneMovimientos(long id);

    /** Id del movimiento de inventario más reciente del producto, o null si no tiene. */
    Long ultimoMovimientoId(long productoId);

    /** ¿Está en alguna venta pausada o reanudada? (Tampoco se le cambia la unidad.) */
    boolean enVentasAbiertas(long id);

    /**
     * Historial del más reciente al más antiguo; de un producto o de todos ({@code productoId} null).
     *
     * @param anteriorA último movimiento de la página previa (para cargar los anteriores), o null
     */
    List<Movimiento> movimientos(Long productoId, int limite, Movimiento anteriorA);

    /**
     * Activos que hay que resurtir (agotados, en negativo, o en su mínimo o por debajo), primero los más
     * urgentes. Misma regla que {@link Producto#requiereResurtir()}.
     */
    List<Producto> stockBajo();

    enum TipoMovimiento { VENTA, DEVOLUCION, ENTRADA, AJUSTE }

    // ---------- Caja: mayoreo y artículo común (V16) ----------

    /** Precio de mayoreo, o null si no tiene. */
    Long precioMayoreo(long id);

    /** @param centavos null = ya no tiene precio de mayoreo */
    void cambiarPrecioMayoreo(long id, Long centavos);

    /**
     * El producto oculto con que se guardan los artículos comunes (se crea la primera vez). No sale en ninguna lista ni
     * lleva existencia: {@link #moverExistencia} no hace nada con él.
     */
    long articuloComun();

    boolean esComun(long id);
}
