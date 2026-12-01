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
 * Devoluciones (F9): siempre con autorización del jefe; el producto regresa al inventario y el
 * dinero se reembolsa en efectivo del turno abierto (se descuenta en el corte).
 */
public class DevolucionService {

    private final ConexionBD bd;
    private final VentaDAO ventas;
    private final DevolucionDAO devoluciones;
    private final ProductoDAO productos;
    private final TurnoService turnos;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public DevolucionService(ConexionBD bd, VentaDAO ventas, DevolucionDAO devoluciones, ProductoDAO productos,
                             TurnoService turnos, Permisos permisos, BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.ventas = ventas;
        this.devoluciones = devoluciones;
        this.productos = productos;
        this.turnos = turnos;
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
     * Devuelve las cantidades indicadas de una venta.
     *
     * @param cantidades línea de venta → cantidad a devolver (en milésimas, como en la venta)
     * @return total reembolsado en efectivo, en centavos
     */
    public long devolver(long folio, Map<Long, Long> cantidades, Autorizacion autorizacion) {
        if (cantidades == null || cantidades.isEmpty()) {
            throw new ValidacionException("Elige qué productos se devuelven.");
        }
        // Se recorren las entradas: los mapas inmutables (Map.of) no aceptan preguntar por null
        for (Map.Entry<Long, Long> e : cantidades.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) {
                throw new ValidacionException("Indica la cantidad de cada producto que se devuelve.");
            }
        }
        return bd.enTransaccion(c -> {
            Usuario usuario = permisos.exigirUsuario();
            Turno turno = turnos.exigirAbierto();
            // Se lee dentro de la transacción: lo ya devuelto está al día
            VentaDetalle venta = buscar(folio);

            List<LineaDevuelta> lineas = new ArrayList<>();
            long total = 0;
            for (Map.Entry<Long, Long> e : cantidades.entrySet()) {
                LineaVendida linea = venta.lineas().stream()
                        .filter(l -> l.lineaId() == e.getKey())
                        .findFirst()
                        .orElseThrow(() -> new ValidacionException("Ese producto no es de la venta " + folio + "."));
                long importe = importeADevolver(linea, e.getValue());
                lineas.add(new LineaDevuelta(linea.lineaId(), e.getValue(), importe));
                total += importe;
            }

            // Todo validado: se confirma al jefe y se gasta la autorización justo antes de escribir
            permisos.exigirJefeActivo(autorizacion.jefe().id());
            Usuario jefe = autorizacion.consumir(Operacion.DEVOLUCION, reloj.instant());
            String fecha = Fechas.marca(reloj);
            devoluciones.guardar(venta.id(), turno.id(), usuario.id(), jefe.id(), fecha, total, lineas);
            for (LineaDevuelta d : lineas) {
                LineaVendida linea = venta.lineas().stream().filter(l -> l.lineaId() == d.ventaLineaId())
                        .findFirst().orElseThrow();
                productos.moverExistencia(linea.productoId(), d.cantidad(), TipoMovimiento.DEVOLUCION,
                        "Devolución folio " + folio, usuario.id(), fecha);
            }
            bitacora.registrar(usuario.id(), jefe.id(), Evento.DEVOLUCION,
                    "Folio " + folio + ": " + Dinero.formato(total) + " en efectivo");
            return total;
        });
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
