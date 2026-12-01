package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.dao.ProductoDAO.TipoMovimiento;
import com.pos.core.dao.ProveedorDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import com.pos.core.model.Inventario.CambioExistencia;
import com.pos.core.model.Inventario.MotivoAjuste;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Inventario.Proveedor;
import com.pos.core.model.Producto;
import com.pos.core.model.Usuario;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import java.time.Clock;
import java.util.List;

/**
 * Inventario del jefe: entradas de mercancía, ajustes (merma o conteo físico), historial y stock
 * por acabarse. Cada cambio deja su movimiento; los ajustes, además, quedan en la bitácora.
 */
public class InventarioService {

    public static final int MAX_NOTA = 120;
    /** Renglones máximos del historial en pantalla. */
    public static final int MAX_HISTORIAL = 500;

    private final ConexionBD bd;
    private final ProductoDAO productos;
    private final ProveedorDAO proveedores;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public InventarioService(ConexionBD bd, ProductoDAO productos, ProveedorDAO proveedores, Permisos permisos,
                             BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.productos = productos;
        this.proveedores = proveedores;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    /**
     * Llegó mercancía.
     *
     * @param cantidad       en milésimas, mayor a cero
     * @param costoUnitario  a cuánto se compró cada unidad, o null si no se sabe; si viene, pasa a ser
     *                       el costo del producto (último costo)
     * @param proveedorId    de quién, o null
     */
    public CambioExistencia entrada(long productoId, long cantidad, Long costoUnitario, Long proveedorId, String nota) {
        String limpia = normalizarNota(nota);
        if (costoUnitario != null && (costoUnitario < 0 || costoUnitario > ProductoService.MAX_PRECIO_CENTAVOS)) {
            throw new ValidacionException("El costo puede ser de $0.00 a "
                    + Dinero.formato(ProductoService.MAX_PRECIO_CENTAVOS) + ".");
        }
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Producto p = exigir(productoId);
            if (!p.activo()) {
                throw new ValidacionException("«" + p.nombre() + "» está desactivado: reactívalo antes de registrar mercancía.");
            }
            ProductoService.validarCantidad(cantidad, p.unidad(), "La cantidad que llegó", false);
            String referencia = "Entrada";
            if (proveedorId != null) {
                Proveedor proveedor = proveedores.buscarPorId(proveedorId).filter(Proveedor::activo)
                        .orElseThrow(() -> new ValidacionException("Ese proveedor ya no está disponible. Elige otro."));
                referencia += " de " + proveedor.nombre();
            }
            if (!limpia.isEmpty()) {
                referencia += ": " + limpia;
            }
            productos.moverExistencia(p.id(), cantidad, TipoMovimiento.ENTRADA, referencia, jefe.id(),
                    Fechas.marca(reloj), costoUnitario, proveedorId);
            if (costoUnitario != null && costoUnitario != p.costoCentavos()) {
                productos.cambiarCosto(p.id(), costoUnitario);
            }
            return new CambioExistencia(p.existencia(), p.existencia() + cantidad);
        });
    }

    /**
     * Ajuste de existencia.
     *
     * @param valor MERMA: cuánto se perdió (mayor a cero). CONTEO: cuánto hay realmente (puede ser cero).
     *              En milésimas.
     * @throws ValidacionException si el conteo coincide con la existencia (no hay nada que ajustar)
     */
    public CambioExistencia ajustar(long productoId, MotivoAjuste motivo, long valor, String nota) {
        String limpia = normalizarNota(nota);
        if (motivo == null) {
            throw new ValidacionException("Elige el motivo del ajuste.");
        }
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            // Se lee dentro de la transacción: el conteo se compara con la existencia de este momento
            Producto p = exigir(productoId);
            long delta;
            if (motivo == MotivoAjuste.MERMA) {
                ProductoService.validarCantidad(valor, p.unidad(), "La merma", false);
                delta = -valor;
            } else {
                ProductoService.validarCantidad(valor, p.unidad(), "La existencia contada", true);
                delta = valor - p.existencia();
                if (delta == 0) {
                    throw new ValidacionException("La existencia de «" + p.nombre() + "» ya es "
                            + p.unidad().formato(valor) + ": no hay nada que ajustar.");
                }
            }
            String referencia = motivo.etiqueta() + (limpia.isEmpty() ? "" : ": " + limpia);
            productos.moverExistencia(p.id(), delta, TipoMovimiento.AJUSTE, referencia, jefe.id(), Fechas.marca(reloj));
            long despues = p.existencia() + delta;
            bitacora.registrar(jefe.id(), Evento.AJUSTE_INVENTARIO, p.nombre() + ": " + (delta > 0 ? "+" : "")
                    + p.unidad().formato(delta) + " (" + referencia + "); existencia "
                    + p.unidad().formato(p.existencia()) + " → " + p.unidad().formato(despues));
            return new CambioExistencia(p.existencia(), despues);
        });
    }

    /** Movimientos del más reciente al más antiguo, de un producto o de todos ({@code productoId} null). */
    public List<Movimiento> historial(Long productoId, int limite) {
        permisos.exigirJefe();
        return productos.movimientos(productoId, Math.max(1, Math.min(MAX_HISTORIAL, limite)));
    }

    /** Productos activos en su mínimo o por debajo, primero los más urgentes. */
    public List<Producto> stockBajo() {
        permisos.exigirJefe();
        return productos.stockBajo();
    }

    /** Proveedores activos para elegir en una entrada. */
    public List<Proveedor> proveedores() {
        permisos.exigirJefe();
        return proveedores.listar(false);
    }

    private Producto exigir(long id) {
        return productos.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException("Ese producto ya no existe. Vuelve a abrir la lista."));
    }

    private static String normalizarNota(String nota) {
        String limpia = nota == null ? "" : nota.trim().replaceAll("\\s+", " ");
        if (limpia.length() > MAX_NOTA) {
            throw new ValidacionException("La nota puede tener hasta " + MAX_NOTA + " letras.");
        }
        return limpia;
    }
}
