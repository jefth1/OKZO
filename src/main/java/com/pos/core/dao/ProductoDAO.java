package com.pos.core.dao;

import com.pos.core.model.Producto;
import java.util.List;
import java.util.Optional;

/** Acceso al catálogo de productos y a su historial de existencias. */
public interface ProductoDAO {

    /** Producto activo con ese código de barras. */
    Optional<Producto> buscarPorCodigo(String codigoBarras);

    Optional<Producto> buscarPorId(long id);

    /** Productos activos cuyo nombre o código contiene el texto (sin distinguir mayúsculas). */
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

    enum TipoMovimiento { VENTA, DEVOLUCION, ENTRADA, AJUSTE }
}
