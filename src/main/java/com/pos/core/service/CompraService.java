package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.CompraDAO;
import com.pos.core.dao.DineroDAO;
import com.pos.core.dao.ProveedorDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.DiasVisita;
import com.pos.core.model.Evento;
import com.pos.core.model.Finanzas.Compra;
import com.pos.core.model.Finanzas.Concepto;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.model.Finanzas.Pago;
import com.pos.core.model.Finanzas.ProductoDeProveedor;
import com.pos.core.model.Finanzas.RenglonCompra;
import com.pos.core.model.Finanzas.ResumenProveedor;
import com.pos.core.model.Inventario.CambioExistencia;
import com.pos.core.model.Inventario.Proveedor;
import com.pos.core.model.Permiso;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Compras a proveedores: qué se compró, cuánto costó y cómo se pagó, en una sola operación. Sus productos entran al
 * inventario con su costo y, si se pagó, la salida de dinero queda anotada (en el corte, si fue de la caja).
 *
 * <p>Una compra puede empezar sin productos: en la caja solo se le paga al proveedor y los productos se agregan después,
 * sin contar dos veces el dinero.
 */
public class CompraService {

    /** Compras que se muestran de un proveedor (las más recientes). */
    public static final int MAX_COMPRAS = 300;
    /** Cuántos días después se le pueden sumar, desde Productos, su mercancía a una compra que no los trae. */
    private static final int DIAS_PARA_DETALLAR = 7;

    private final ConexionBD bd;
    private final CompraDAO compras;
    private final DineroDAO pagos;
    private final ProveedorDAO proveedores;
    private final InventarioService inventario;
    private final DineroService dinero;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public CompraService(ConexionBD bd, CompraDAO compras, DineroDAO pagos, ProveedorDAO proveedores,
                         InventarioService inventario, DineroService dinero, Permisos permisos, BitacoraDAO bitacora,
                         Clock reloj) {
        this.bd = bd;
        this.compras = compras;
        this.pagos = pagos;
        this.proveedores = proveedores;
        this.inventario = inventario;
        this.dinero = dinero;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    // ---------- Registrar ----------

    /**
     * Registra una compra: los productos entran al inventario y el pago queda anotado. Todo o nada.
     *
     * @param renglones     productos que llegaron; vacío si solo se anota el pago
     * @param totalCentavos lo que se pagó (o se debe) por todo; null = lo que suman los productos. Puede no coincidir
     *                      con ellos (un descuento, productos sin costo a la mano)
     * @param pago          de dónde salió el dinero; {@link Pago#CAJA} pide caja abierta y que alcance
     */
    public Compra registrar(long proveedorId, List<RenglonCompra> renglones, Long totalCentavos, Pago pago, String nota) {
        if (pago == null) {
            throw new ValidacionException("Elige cómo se pagó.");
        }
        String n = DineroService.limpiar(nota);
        long total = totalCentavos != null ? totalCentavos : suma(renglones);
        if (total == 0) {
            throw new ValidacionException(renglones.isEmpty() ? "Escribe cuánto se pagó."
                    : "Escribe cuánto costaron los productos o el total de la compra.");
        }
        DineroService.validarMonto(total, "El total de la compra");
        return bd.enTransaccion(c -> {
            Usuario u = permisos.exigir(renglones.isEmpty() && pago == Pago.CAJA ? Permiso.MOVER_DINERO
                    : Permiso.REGISTRAR_ENTRADAS);
            if (pago == Pago.CAJA) {
                permisos.exigir(Permiso.MOVER_DINERO);
            }
            exigirJefeSiEsDeFuera(pago, u);
            Proveedor p = proveedores.buscarPorId(proveedorId).filter(Proveedor::activo).orElseThrow(
                    () -> new ValidacionException("Ese proveedor ya no está disponible. Elige otro."));
            String fecha = Fechas.marca(reloj);
            long id = compras.insertar(proveedorId, u.id(), fecha, total, pago, pago == Pago.PENDIENTE ? null : fecha, n);
            if (pago != Pago.PENDIENTE) {
                dinero.mover(u, Concepto.PROVEEDOR, total, n, id, pago == Pago.CAJA, fecha);
            }
            entrar(id, proveedorId, renglones, n);
            bitacora.registrar(u.id(), Evento.COMPRA, p.nombre() + ": " + Dinero.formato(total) + " · "
                    + pago.etiqueta().toLowerCase(Fechas.ES_MX) + " · " + cuantos(renglones.size())
                    + (n.isEmpty() ? "" : " · " + n));
            return exigir(id);
        });
    }

    /** Agrega productos a una compra que ya se había pagado o anotado: entran al inventario, sin otro gasto. */
    public Compra agregarProductos(long compraId, List<RenglonCompra> renglones) {
        if (renglones.isEmpty()) {
            throw new ValidacionException("Escribe cuánto llegó de al menos un producto.");
        }
        return bd.enTransaccion(c -> {
            Usuario u = permisos.exigir(Permiso.REGISTRAR_ENTRADAS);
            Compra compra = exigirVigente(compraId);
            entrar(compraId, compra.proveedorId(), renglones, compra.nota());
            bitacora.registrar(u.id(), Evento.COMPRA, "Productos de la compra a " + compra.proveedor() + " del "
                    + Fechas.dia(compra.fecha()) + ": " + cuantos(renglones.size()));
            return exigir(compraId);
        });
    }

    /**
     * Entrada de un solo producto desde Productos que es parte de una compra ya anotada (en la caja se pagó y ahora se
     * acomoda la mercancía): no cuenta como otro gasto.
     */
    public CambioExistencia entradaDeCompra(long compraId, long productoId, Unidad unidad, long cantidad,
                                            Long costoUnitario, String nota) {
        return bd.enTransaccion(c -> {
            permisos.exigir(Permiso.REGISTRAR_ENTRADAS);
            Compra compra = exigirVigente(compraId);
            return inventario.entrada(productoId, unidad, cantidad, costoUnitario, null, compra.proveedorId(), nota, compraId);
        });
    }

    private void entrar(long compraId, long proveedorId, List<RenglonCompra> renglones, String nota) {
        Set<Long> vistos = new HashSet<>();
        for (RenglonCompra r : renglones) {
            if (!vistos.add(r.productoId())) {
                throw new ValidacionException("Un producto está dos veces en la compra: deja un solo renglón.");
            }
            inventario.entrada(r.productoId(), r.unidad(), r.cantidad(), costoUnitario(r), r.importeCentavos(), proveedorId,
                    nota, compraId);
        }
    }

    /** A cuánto salió cada unidad: el capturado o, si solo se sabe el importe, el importe entre la cantidad. */
    public static Long costoUnitario(RenglonCompra r) {
        if (r.costoUnitarioCentavos() != null || r.importeCentavos() == null || r.cantidad() <= 0) {
            return r.costoUnitarioCentavos();
        }
        return BigDecimal.valueOf(r.importeCentavos()).multiply(BigDecimal.valueOf(Unidad.MIL))
                .divide(BigDecimal.valueOf(r.cantidad()), 0, RoundingMode.HALF_UP).longValueExact();
    }

    /** Lo que suman los productos con costo. */
    public static long suma(List<RenglonCompra> renglones) {
        return renglones.stream().mapToLong(r -> r.importeCentavos() != null ? r.importeCentavos()
                : r.costoUnitarioCentavos() == null ? 0 : r.unidad().importe(r.costoUnitarioCentavos(), r.cantidad())).sum();
    }

    /** Un gasto que nadie ve salir de la caja: si lo anotara un cajero, no habría con qué comprobarlo. */
    private static void exigirJefeSiEsDeFuera(Pago pago, Usuario u) {
        if (pago == Pago.FUERA && !u.esJefe()) {
            throw new ValidacionException("Solo el jefe registra dinero que no pasa por la caja.");
        }
    }

    // ---------- Pagar lo que se debe ----------

    /** Paga una compra que quedó a deber. @param pago {@link Pago#CAJA} o {@link Pago#FUERA} (solo el jefe) */
    public Compra pagar(long compraId, Pago pago) {
        if (pago == null || pago == Pago.PENDIENTE) {
            throw new ValidacionException("Elige de dónde sale el dinero.");
        }
        return bd.enTransaccion(c -> {
            Usuario u = permisos.exigir(Permiso.MOVER_DINERO);
            exigirJefeSiEsDeFuera(pago, u);
            Compra compra = exigirVigente(compraId);
            if (!compra.porPagar()) {
                throw new ValidacionException("Esa compra ya está pagada.");
            }
            // La fecha distinta a la de la compra dice que se pagó después (ver anularPago): nunca en el mismo segundo
            String ahora = Fechas.marca(reloj);
            String fecha = ahora.equals(compra.fecha())
                    ? Fechas.marca(java.time.LocalDateTime.now(reloj).plusSeconds(1)) : ahora;
            dinero.mover(u, Concepto.PROVEEDOR, compra.totalCentavos(), compra.nota(), compraId, pago == Pago.CAJA, fecha);
            compras.cambiarPago(compraId, pago, fecha);
            return exigir(compraId);
        });
    }

    // ---------- Anular ----------

    /**
     * Anula una compra mal capturada: deja de contar, sus productos salen del inventario y su pago se anula. Si el pago
     * salió de la caja y ese corte ya se hizo, el corte no cambia. El costo del producto tampoco: si quedó mal, se
     * corrige en Productos.
     */
    public void anular(long compraId, Autorizacion autorizacion) {
        bd.enTransaccion(c -> {
            Usuario quien = permisos.exigirUsuario();
            Compra compra = exigirVigente(compraId);
            Optional<MovimientoDinero> pago = pagos.pagoDeCompra(compraId).filter(MovimientoDinero::turnoAbierto);
            permisos.exigirJefeActivo(autorizacion);
            Usuario jefe = autorizacion.consumir(Autorizacion.Operacion.ANULAR_DINERO, reloj.instant());
            for (Map.Entry<Long, Long> e : compras.entradas(compraId).entrySet()) {
                inventario.sacarPorCompraAnulada(jefe.id(), e.getKey(), e.getValue(), compra.proveedor());
            }
            pago.ifPresent(m -> dinero.anular(m, quien, jefe, autorizacion.notaBitacora()));
            compras.anular(compraId, jefe.id(), Fechas.marca(reloj));
            bitacora.registrar(quien.id(), jefe.id(), Evento.COMPRA_ANULADA, compra.proveedor() + ": "
                    + Dinero.formato(compra.totalCentavos()) + " del " + Fechas.dia(compra.fecha()) + autorizacion.notaBitacora());
            return null;
        });
    }

    /**
     * Anula un pago desde la caja. Si se pagó al registrar la compra, se anula la compra entera; si era el pago de algo
     * que se debía, la compra vuelve a quedar por pagar.
     */
    public void anularPago(long compraId, Autorizacion autorizacion) {
        bd.enTransaccion(c -> {
            Usuario quien = permisos.exigirUsuario();
            Compra compra = exigirVigente(compraId);
            MovimientoDinero pago = pagos.pagoDeCompra(compraId)
                    .orElseThrow(() -> new ValidacionException("Ese pago ya estaba anulado."));
            dinero.exigirAnulable(pago);
            if (pago.fecha().equals(compra.fecha())) {
                anular(compraId, autorizacion);
                return null;
            }
            permisos.exigirJefeActivo(autorizacion);
            Usuario jefe = autorizacion.consumir(Autorizacion.Operacion.ANULAR_DINERO, reloj.instant());
            dinero.anular(pago, quien, jefe, autorizacion.notaBitacora());
            compras.cambiarPago(compraId, Pago.PENDIENTE, null);
            return null;
        });
    }

    // ---------- Consultar ----------

    /** Compras de un proveedor, con montos: el jefe y quien puede ver costos. */
    public List<Compra> deProveedor(long proveedorId) {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.PRECIOS_Y_COSTOS);
            return compras.deProveedor(proveedorId, MAX_COMPRAS);
        });
    }

    /** Lo que se le debe a un proveedor, para pagarlo desde la caja. */
    public List<Compra> porPagar(long proveedorId) {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.MOVER_DINERO);
            return compras.porPagar(proveedorId);
        });
    }

    /** Una compra reciente de ese proveedor a la que le faltan sus productos, para no contar dos veces el dinero. */
    public Optional<Compra> sinDetallar(long proveedorId) {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.REGISTRAR_ENTRADAS);
            LocalDate hoy = LocalDate.now(reloj);
            return compras.sinDetallar(proveedorId, hoy.minusDays(DIAS_PARA_DETALLAR) + " 00:00:00", hoy + " 00:00:00");
        });
    }

    /** Los productos que se le compran, con su existencia. Los costos, solo para quien puede verlos. */
    public List<ProductoDeProveedor> productosDe(long proveedorId) {
        return bd.enLectura(c -> {
            Usuario u = permisos.exigirAlguno(Permiso.PROVEEDORES, Permiso.REGISTRAR_ENTRADAS);
            List<ProductoDeProveedor> lista = compras.productosDe(proveedorId);
            return permisos.veCostos(u) ? lista : lista.stream().map(p -> new ProductoDeProveedor(
                    Permisos.sinCosto(p.producto()), p.ultimaCompra(), 0, p.cantidadComprada(), 0)).toList();
        });
    }

    /** Cifras por proveedor; sin montos para quien no ve costos (solo la fecha de la última compra). */
    public Map<Long, ResumenProveedor> resumenes() {
        return bd.enLectura(c -> {
            Usuario u = permisos.exigir(Permiso.PROVEEDORES);
            Map<Long, ResumenProveedor> mapa = compras.resumenes(LocalDate.now(reloj).withDayOfMonth(1) + " 00:00:00");
            if (!permisos.veCostos(u)) {
                mapa.replaceAll((id, r) -> new ResumenProveedor(id, r.ultimaCompra(), 0, 0, 0));
            }
            return mapa;
        });
    }

    /** Proveedores activos para elegir al pagar: los que vienen hoy primero. */
    public List<Proveedor> paraPagar() {
        return bd.enLectura(c -> {
            permisos.exigirAlguno(Permiso.MOVER_DINERO, Permiso.REGISTRAR_ENTRADAS);
            LocalDate hoy = LocalDate.now(reloj);
            return proveedores.listar(false).stream()
                    .sorted(java.util.Comparator.comparing(p -> !DiasVisita.viene(p.diasVisita(), hoy))).toList();
        });
    }

    // ---------- Apoyo ----------

    private Compra exigir(long id) {
        return compras.buscar(id).orElseThrow(() -> new ValidacionException("Esa compra ya no existe."));
    }

    private Compra exigirVigente(long id) {
        Compra compra = exigir(id);
        if (compra.anulada()) {
            throw new ValidacionException("Esa compra está anulada. Vuelve a abrir la lista.");
        }
        return compra;
    }

    private static String cuantos(int n) {
        return n == 0 ? "sin productos" : n == 1 ? "1 producto" : n + " productos";
    }
}
