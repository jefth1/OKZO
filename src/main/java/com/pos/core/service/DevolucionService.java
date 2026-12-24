package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.DevolucionDAO;
import com.pos.core.dao.DevolucionDAO.LineaDevuelta;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.dao.ProductoDAO.TipoMovimiento;
import com.pos.core.dao.VentaDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.LineaVendida;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.model.Evento;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Devoluciones (F9): siempre con autorización del jefe; el producto regresa al inventario. Si la venta fue fiada, primero
 * baja lo que debe el cliente; lo demás se reembolsa en efectivo del turno abierto (se descuenta en el corte).
 */
public class DevolucionService {

    private final ConexionBD bd;
    private final VentaDAO ventas;
    private final DevolucionDAO devoluciones;
    private final ProductoDAO productos;
    private final TurnoService turnos;
    private final FiadoService fiado;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public DevolucionService(ConexionBD bd, VentaDAO ventas, DevolucionDAO devoluciones, ProductoDAO productos,
                             TurnoService turnos, FiadoService fiado, Permisos permisos, BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.ventas = ventas;
        this.devoluciones = devoluciones;
        this.productos = productos;
        this.turnos = turnos;
        this.fiado = fiado;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    /** Venta cobrada con lo que aún se puede devolver de cada línea, sus pagos y el cambio. */
    public VentaDetalle buscar(long folio) {
        permisos.exigirUsuario();
        return ventas.buscarPorFolio(folio)
                .orElseThrow(() -> new ValidacionException("No existe una venta cobrada con folio " + folio + "."));
    }

    /**
     * Lo que se devuelve al cliente.
     *
     * @param aFiadoCentavos cuánto baja de lo que debe (el resto se entrega en efectivo)
     * @param cliente        a quién se le había fiado, o null
     */
    public record Reembolso(long totalCentavos, long aFiadoCentavos, String cliente) {

        public long efectivoCentavos() {
            return totalCentavos - aFiadoCentavos;
        }
    }

    /**
     * Importe que se reembolsaría, <b>sin guardar nada</b>: mismas validaciones y el mismo redondeo
     * acumulado que {@link #devolver}. La pantalla lo muestra al jefe antes de pedir su contraseña.
     *
     * @throws ValidacionException si alguna cantidad no es válida
     */
    public Reembolso calcularReembolso(long folio, Map<Long, Long> cantidades) {
        validarEntrada(cantidades);
        return bd.enLectura(c -> {
            VentaDetalle venta = buscar(folio);
            long total = 0;
            for (Map.Entry<Long, Long> e : cantidades.entrySet()) {
                total += importeADevolver(lineaDe(venta, e.getKey()), e.getValue());
            }
            return repartir(venta.id(), total);
        });
    }

    /**
     * De una venta fiada, primero baja la deuda: hasta lo que se fió en esa venta (menos lo que ya bajó por otras
     * devoluciones) y nunca más de lo que el cliente debe hoy. Si ya la pagó, se le entrega en efectivo.
     */
    private Reembolso repartir(long ventaId, long total) {
        return fiado.deVenta(ventaId).map(f -> new Reembolso(total, Math.max(0, Math.min(total,
                        Math.min(f.fiadoCentavos() - f.devueltoCentavos(), fiado.debe(f.clienteId())))), f.cliente()))
                .orElseGet(() -> new Reembolso(total, 0, null));
    }

    private static void validarEntrada(Map<Long, Long> cantidades) {
        if (cantidades == null || cantidades.isEmpty()) {
            throw new ValidacionException("Elige qué productos se devuelven.");
        }
        // Se recorren las entradas: los mapas inmutables (Map.of) no aceptan preguntar por null
        for (Map.Entry<Long, Long> e : cantidades.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) {
                throw new ValidacionException("Indica la cantidad de cada producto que se devuelve.");
            }
        }
    }

    private static LineaVendida lineaDe(VentaDetalle venta, long lineaId) {
        return venta.lineas().stream()
                .filter(l -> l.lineaId() == lineaId)
                .findFirst()
                .orElseThrow(() -> new ValidacionException("Ese producto no es de la venta " + venta.folio() + "."));
    }

    /**
     * Devuelve las cantidades indicadas de una venta, siempre que el reembolso sea el que el jefe revisó.
     *
     * @param cantidades       línea de venta → cantidad a devolver (en milésimas, como en la venta)
     * @param revisado         lo que se le mostró al jefe ({@link #calcularReembolso}); si otra devolución
     *                         lo cambió mientras tanto, no se guarda nada y la autorización no se gasta
     * @return lo reembolsado: cuánto bajó de su cuenta y cuánto se entrega en efectivo
     * @throws ReembolsoDesactualizadoException si el importe ya no coincide
     */
    public Reembolso devolver(long folio, Map<Long, Long> cantidades, Reembolso revisado, Autorizacion autorizacion) {
        return aplicar(folio, cantidades, revisado, autorizacion);
    }

    /** Sin comparar importe: solo para las pruebas de reglas del servicio (mismo paquete). */
    long devolver(long folio, Map<Long, Long> cantidades, Autorizacion autorizacion) {
        return aplicar(folio, cantidades, null, autorizacion).totalCentavos();
    }

    private Reembolso aplicar(long folio, Map<Long, Long> cantidades, Reembolso revisado, Autorizacion autorizacion) {
        validarEntrada(cantidades);
        return bd.enTransaccion(c -> {
            Usuario usuario = permisos.exigirUsuario();
            Turno turno = turnos.exigirAbierto();
            // Se lee dentro de la transacción: lo ya devuelto está al día
            VentaDetalle venta = buscar(folio);

            List<LineaDevuelta> lineas = new ArrayList<>();
            long total = 0;
            for (Map.Entry<Long, Long> e : cantidades.entrySet()) {
                LineaVendida linea = lineaDe(venta, e.getKey());
                long importe = importeADevolver(linea, e.getValue());
                lineas.add(new LineaDevuelta(linea.lineaId(), e.getValue(), importe));
                total += importe;
            }

            Reembolso reembolso = repartir(venta.id(), total);
            if (revisado != null && !revisado.equals(reembolso)) { // también si cambió cuánto debe el cliente
                throw new ReembolsoDesactualizadoException(total);
            }
            // Todo validado: se confirma al jefe y se gasta la autorización justo antes de escribir
            permisos.exigirJefeActivo(autorizacion);
            Usuario jefe = autorizacion.consumir(Operacion.DEVOLUCION, reloj.instant());
            String fecha = Fechas.marca(reloj);
            devoluciones.guardar(venta.id(), turno.id(), usuario.id(), jefe.id(), fecha, total,
                    reembolso.aFiadoCentavos(), lineas);
            for (LineaDevuelta d : lineas) {
                LineaVendida linea = venta.lineas().stream().filter(l -> l.lineaId() == d.ventaLineaId())
                        .findFirst().orElseThrow();
                productos.moverExistencia(linea.productoId(), d.cantidad() * linea.piezas(), TipoMovimiento.DEVOLUCION,
                        "Devolución folio " + folio, usuario.id(), fecha);
            }
            if (reembolso.aFiadoCentavos() > 0) {
                fiado.descontar(venta.id(), reembolso.aFiadoCentavos(), folio, usuario, turno.id(), fecha);
            }
            bitacora.registrar(usuario.id(), jefe.id(), Evento.DEVOLUCION, "Folio " + folio + ": "
                    + Dinero.formato(reembolso.efectivoCentavos()) + " en efectivo" + (reembolso.aFiadoCentavos() == 0 ? ""
                    : " y " + Dinero.formato(reembolso.aFiadoCentavos()) + " menos en la cuenta de " + reembolso.cliente())
                    + autorizacion.notaBitacora());
            return reembolso;
        });
    }

    /** El reembolso cambió desde que el jefe lo revisó (otra devolución de la misma venta): hay que revisar otra vez. */
    public static class ReembolsoDesactualizadoException extends ValidacionException {

        public ReembolsoDesactualizadoException(long actualCentavos) {
            super("Otra devolución o un abono cambió esta venta: el reembolso ahora sería " + Dinero.formato(actualCentavos)
                    + ". Revisa lo disponible y vuelve a pedir la autorización.");
        }
    }

    /**
     * Importe a reembolsar por una cantidad de una línea, calculado sobre lo <b>acumulado</b>:
     * importe de todo lo devuelto hasta ahora (incluida esta vez) menos lo ya reembolsado. Así los
     * redondeos a granel nunca suman más ni menos que lo cobrado, y devolver el resto de una línea
     * reembolsa exactamente lo que falta. Puede ser $0.00 (el resto de un granel cuyo centavo ya se
     * reembolsó): igual se registra para regresar la mercancía al inventario.
     */
    static long importeADevolver(LineaVendida linea, long cantidad) {
        if (cantidad <= 0) {
            throw new ValidacionException("La cantidad a devolver debe ser mayor a cero.");
        }
        if (linea.unidad() == Unidad.PIEZA && cantidad % Unidad.MIL != 0) {
            throw new ValidacionException("Las piezas se devuelven completas.");
        }
        long disponible = linea.cantidadDisponible();
        if (cantidad > disponible) {
            throw new ValidacionException(disponible == 0
                    ? linea.nombre() + " ya se devolvió completo."
                    : "Solo se pueden devolver " + linea.unidad().formato(disponible) + " de " + linea.nombre() + ".");
        }
        long devueltoTotal = linea.cantidadDevuelta() + cantidad;
        long acumulado = devueltoTotal == linea.cantidad()
                ? linea.importeCentavos()
                : Math.min(linea.importeCentavos(), linea.unidad().importe(linea.precioUnitarioCentavos(), devueltoTotal));
        return Math.max(0, acumulado - linea.importeDevueltoCentavos());
    }
}
