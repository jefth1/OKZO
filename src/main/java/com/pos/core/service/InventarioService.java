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
import com.pos.core.model.Inventario.Referencia;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Inventario del jefe: entradas de mercancía, ajustes (merma o conteo físico), historial y stock
 * por acabarse. Cada cambio deja su movimiento; los ajustes y los cambios de costo, además, quedan
 * en la bitácora.
 *
 * <p>Las pantallas mandan la unidad con la que se capturó la cantidad (y, en un conteo, la existencia
 * que el jefe tenía a la vista): si el producto cambió mientras tanto, no se guarda nada y se avisa.
 */
public class InventarioService {

    public static final int MAX_NOTA = 120;
    /** Renglones máximos por página del historial. */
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
     * @param unidadCapturada unidad con la que el jefe escribió la cantidad (la del producto al abrir)
     * @param cantidad        en milésimas, mayor a cero
     * @param costoUnitario   a cuánto se compró cada unidad; null o 0 = no se sabe. Queda en el movimiento. Si
     *                        quien registra puede cambiar costos (el jefe, o un cajero con «Cambiar precios y
     *                        costos»), pasa a ser el costo del producto y el cambio queda en la bitácora
     * @param proveedorId     de quién, o null
     * @throws InventarioDesactualizadoException si la unidad del producto ya no es la capturada
     */
    public CambioExistencia entrada(long productoId, Unidad unidadCapturada, long cantidad, Long costoUnitario,
                                    Long proveedorId, String nota) {
        return entrada(productoId, unidadCapturada, cantidad, costoUnitario, null, proveedorId, nota, null);
    }

    /**
     * Como {@link #entrada(long, Unidad, long, Long, Long, String)}, para la mercancía de una compra
     * ({@link CompraService}, que ya comprobó que la compra es de ese proveedor y sigue vigente).
     *
     * @param importeCompra lo que se pagó por toda la cantidad; null = cantidad por costo
     * @param compraId      la compra de la que es parte, o null si es una entrada suelta
     */
    CambioExistencia entrada(long productoId, Unidad unidadCapturada, long cantidad, Long costoUnitario,
                             Long importeCompra, Long proveedorId, String nota, Long compraId) {
        String limpia = normalizarNota(nota);
        Long costo = costoUnitario == null || costoUnitario == 0 ? null : costoUnitario;
        if (costo != null && (costo < 0 || costo > ProductoService.MAX_PRECIO_CENTAVOS)) {
            throw new ValidacionException("El costo puede ser de $0.01 a "
                    + Dinero.formato(ProductoService.MAX_PRECIO_CENTAVOS) + ". Si no lo sabes, déjalo vacío.");
        }
        return bd.enTransaccion(c -> {
            // El jefe o un cajero con «Registrar entradas» (el permiso es la autorización: queda su nombre)
            Usuario jefe = permisos.exigir(Permiso.REGISTRAR_ENTRADAS);
            boolean veCostos = permisos.veCostos(jefe);
            Producto p = exigir(productoId);
            exigirUnidad(p, unidadCapturada, veCostos);
            if (!p.activo()) {
                throw new ValidacionException("«" + p.nombre() + "» está desactivado: " + (jefe.esJefe()
                        ? "reactívalo antes de registrar mercancía." : "pide al jefe que lo reactive antes de registrar la entrada."));
            }
            exigirAprobado(p);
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
                    Fechas.marca(reloj), costo, proveedorId, importePagado(p, cantidad, costo, importeCompra), compraId);
            // El costo de la factura queda en el movimiento; el del catálogo solo lo cambia quien puede cambiar costos
            if (veCostos && costo != null && costo != p.costoCentavos()) {
                productos.cambiarCosto(p.id(), costo);
                bitacora.registrar(jefe.id(), Evento.CAMBIO_COSTO, p.nombre() + ": " + Dinero.formato(p.costoCentavos())
                        + " → " + Dinero.formato(costo) + " (entrada de mercancía)");
            }
            return new CambioExistencia(p.existencia(), p.existencia() + cantidad, p.unidad());
        });
    }

    /** Lo que se pagó por la mercancía; null si no se sabe (sin costo, o unos gramos que no llegan a un centavo). */
    private static Long importePagado(Producto p, long cantidad, Long costo, Long importe) {
        long pagado = importe != null ? importe : costo == null ? 0 : p.unidad().importe(costo, cantidad);
        return pagado > 0 ? Long.valueOf(pagado) : null;
    }

    /** Saca del inventario lo que había entrado con una compra que el jefe anuló ({@link CompraService#anular}). */
    void sacarPorCompraAnulada(int jefeId, long productoId, long cantidad, String proveedor) {
        Producto p = exigir(productoId);
        String referencia = "Compra anulada de " + proveedor;
        productos.moverExistencia(productoId, -cantidad, TipoMovimiento.AJUSTE, referencia, jefeId, Fechas.marca(reloj));
        bitacora.registrar(jefeId, Evento.AJUSTE_INVENTARIO, p.nombre() + ": -" + p.unidad().formato(cantidad) + " ("
                + referencia + "); existencia " + p.unidad().formato(p.existencia()) + " → "
                + p.unidad().formato(p.existencia() - cantidad));
    }

    /**
     * Ajuste de existencia.
     *
     * @param unidadCapturada unidad con la que se escribió {@code valor}
     * @param valor  MERMA: cuánto se perdió (mayor a cero). CONTEO: cuánto hay realmente (puede ser cero).
     *               En milésimas.
     * @param vista  lo que el jefe tenía a la vista ({@link #referencia}). CONTEO (obligatoria): si hubo
     *               cualquier movimiento desde entonces, no se guarda y se avisa (el conteo podría ser de
     *               antes). MERMA: si la existencia cambió y la merma la dejaría en negativo, también se
     *               avisa (la confirmación del negativo se dio sobre otra cifra).
     * @throws InventarioDesactualizadoException si cambió la unidad o hubo movimientos que hay que revisar
     * @throws ValidacionException               si el conteo coincide con la existencia (nada que ajustar)
     */
    public CambioExistencia ajustar(long productoId, Unidad unidadCapturada, MotivoAjuste motivo, long valor,
                                    Referencia vista, String nota) {
        String limpia = normalizarNota(nota);
        if (motivo == null) {
            throw new ValidacionException("Elige el motivo del ajuste.");
        }
        if (motivo == MotivoAjuste.CONTEO) {
            Objects.requireNonNull(vista, "vista");
        }
        return bd.enTransaccion(c -> {
            // El jefe o un cajero con «Ajustar existencias»: el permiso dado por el jefe es la autorización (no se
            // pide su contraseña); la bitácora guarda quién y el motivo
            Usuario jefe = permisos.exigir(Permiso.AJUSTAR_EXISTENCIAS);
            boolean veCostos = permisos.veCostos(jefe);
            // Se lee dentro de la transacción: el conteo se compara con la existencia de este momento
            Producto p = exigir(productoId);
            exigirAprobado(p);
            exigirUnidad(p, unidadCapturada, veCostos);
            long delta;
            if (motivo == MotivoAjuste.MERMA) {
                // Puede dejar la existencia en negativo (la pantalla lo confirma antes): se registra lo que se perdió
                ProductoService.validarCantidad(valor, p.unidad(), "La merma", false);
                if (vista != null && vista.existencia() != p.existencia() && p.existencia() - valor < 0) {
                    throw desactualizado(p, veCostos, "La existencia de «" + p.nombre() + "» cambió de "
                            + p.unidad().formato(vista.existencia()) + " a " + p.unidad().formato(p.existencia())
                            + ": con esta merma quedaría en " + p.unidad().formato(p.existencia() - valor)
                            + ". Revisa la cantidad y confirma otra vez.");
                }
                delta = -valor;
            } else {
                ProductoService.validarCantidad(valor, p.unidad(), "La existencia contada", true);
                Long ultimo = productos.ultimoMovimientoId(p.id());
                if (vista.existencia() != p.existencia() || !Objects.equals(vista.ultimoMovimientoId(), ultimo)) {
                    // Se compara también el último movimiento: una venta y una entrada iguales dejan el mismo saldo
                    throw desactualizado(p, veCostos, "Mientras contabas hubo movimientos de «" + p.nombre()
                            + "»" + (vista.existencia() == p.existencia()
                                    ? " (la existencia sigue en " + p.unidad().formato(p.existencia()) + ", pero hubo ventas o entradas)"
                                    : ": la existencia pasó de " + p.unidad().formato(vista.existencia()) + " a "
                                            + p.unidad().formato(p.existencia()))
                            + ". Si contaste después de esos movimientos, guarda otra vez; si no, vuelve a contar.");
                }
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
            return new CambioExistencia(p.existencia(), despues, p.unidad());
        });
    }

    /**
     * Movimientos del más reciente al más antiguo, de un producto o de todos ({@code productoId} null).
     *
     * @param anteriorA último movimiento ya mostrado, para cargar los anteriores; null para empezar
     */
    public List<Movimiento> historial(Long productoId, int limite, Movimiento anteriorA) {
        return bd.enLectura(c -> {
            Usuario u = permisos.exigir(Permiso.VER_INVENTARIO);
            List<Movimiento> lista = productos.movimientos(productoId, Math.max(1, Math.min(MAX_HISTORIAL, limite)),
                    anteriorA);
            // Sin «Cambiar precios y costos», el costo de las entradas no se ve (tampoco el de las suyas)
            return permisos.veCostos(u) ? lista : lista.stream().map(m -> new Movimiento(m.id(), m.productoId(),
                    m.producto(), m.unidad(), m.tipo(), m.cantidad(), m.referencia(), m.usuario(), m.fecha(), null,
                    m.proveedor())).toList();
        });
    }

    /** Existencia y último movimiento del producto, para que un ajuste detecte lo que pasó mientras tanto. */
    public Referencia referencia(long productoId) {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.VER_INVENTARIO);
            Producto p = exigir(productoId);
            return new Referencia(p.existencia(), productos.ultimoMovimientoId(productoId));
        });
    }

    /** Productos activos que hay que resurtir (negativos, agotados o en su mínimo), primero los más urgentes. */
    public List<Producto> stockBajo() {
        return bd.enLectura(c -> {
            Usuario u = permisos.exigir(Permiso.VER_INVENTARIO);
            List<Producto> lista = productos.stockBajo();
            return permisos.veCostos(u) ? lista : lista.stream().map(Permisos::sinCosto).toList();
        });
    }

    /** Proveedores activos para elegir en una entrada. */
    public List<Proveedor> proveedores() {
        // El permiso y la lista en la misma lectura: un permiso quitado entre las dos no deja ver la lista
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.REGISTRAR_ENTRADAS);
            return proveedores.listar(false);
        });
    }

    /** El producto cambió (unidad o existencia) desde que se abrió el diálogo: hay que revisar. */
    public static class InventarioDesactualizadoException extends ValidacionException {

        private final transient Producto producto;
        private final transient Referencia referencia;

        /**
         * @param producto   el producto tal como se comparó dentro de la transacción
         * @param referencia su existencia y último movimiento en ese mismo momento: el diálogo se pone al
         *                   día con ELLA (no con una lectura posterior), así que cualquier movimiento que
         *                   llegue después se vuelve a detectar al reintentar
         */
        public InventarioDesactualizadoException(String mensaje, Producto producto, Referencia referencia) {
            super(mensaje);
            this.producto = producto;
            this.referencia = referencia;
        }

        public Producto producto() {
            return producto;
        }

        public Referencia referencia() {
            return referencia;
        }
    }

    private Producto exigir(long id) {
        return productos.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException("Ese producto ya no existe. Vuelve a abrir la lista."));
    }

    /** La cantidad se escribió en la unidad que tenía el producto al abrir el diálogo: debe seguir siendo esa. */
    private void exigirUnidad(Producto p, Unidad capturada, boolean veCostos) {
        if (capturada == null || p.unidad() != capturada) {
            throw desactualizado(p, veCostos, "«" + p.nombre() + "» ahora se vende por "
                    + ProductoService.nombreUnidad(p.unidad()) + ": revisa la cantidad y guarda otra vez.");
        }
    }

    /** Aviso de "cambió mientras tanto" con el producto y la referencia tal como se compararon. */
    private InventarioDesactualizadoException desactualizado(Producto p, boolean veCostos, String mensaje) {
        // El diálogo se pone al día con este producto: sin costo para quien no debe verlo
        return new InventarioDesactualizadoException(mensaje, veCostos ? p : Permisos.sinCosto(p),
                new Referencia(p.existencia(), productos.ultimoMovimientoId(p.id())));
    }

    private static String normalizarNota(String nota) {
        String limpia = nota == null ? "" : nota.trim().replaceAll("\\s+", " ");
        if (limpia.length() > MAX_NOTA) {
            throw new ValidacionException("La nota puede tener hasta " + MAX_NOTA + " letras.");
        }
        return limpia;
    }

    /**
     * Un producto por aprobar no recibe entradas ni ajustes: lo que llegó con el alta entra cuando el jefe lo aprueba,
     * ya con la unidad confirmada (G3c).
     */
    private static void exigirAprobado(Producto p) {
        if (p.porAprobar()) {
            throw new ValidacionException("«" + p.nombre() + "» está por aprobar: su mercancía entra al inventario "
                    + "cuando el jefe lo aprueba en Productos.");
        }
    }
}
