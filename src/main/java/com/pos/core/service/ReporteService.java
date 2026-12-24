package com.pos.core.service;

import com.pos.core.dao.ReporteDAO;
import com.pos.core.dao.ReporteDAO.DevolucionFila;
import com.pos.core.dao.ReporteDAO.LineaFila;
import com.pos.core.dao.ReporteDAO.PagoFila;
import com.pos.core.dao.ReporteDAO.VentaFila;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Reportes.CorteHistorial;
import com.pos.core.model.Reportes.Periodo;
import com.pos.core.model.Reportes.ProductoVendido;
import com.pos.core.model.Reportes.Reporte;
import com.pos.core.model.Reportes.ResumenInicio;
import com.pos.core.model.Reportes.TotalDia;
import com.pos.core.model.Reportes.TotalMetodo;
import com.pos.core.model.Reportes.TotalTrabajador;
import com.pos.core.model.Unidad;
import java.time.Clock;
import com.pos.core.dao.CompraDAO;
import com.pos.core.dao.DineroDAO;
import com.pos.core.dao.FiadoDAO;
import com.pos.core.model.Finanzas.Concepto;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.model.Finanzas.ResumenDinero;
import com.pos.core.model.Finanzas.TotalPorNombre;
import com.pos.core.util.Textos;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reportes del jefe: resumen de Inicio, reportes por periodo y el historial de cortes. Solo lee; todo
 * exige al jefe y se lee en una transacción de lectura ({@code ConexionBD.enLectura}): las cifras de un mismo
 * reporte cuadran entre sí (una venta cobrada a la mitad no aparece en un total y falta en otro) y Caja puede
 * cobrar mientras tanto.
 */
public class ReporteService {

    /** Rango máximo de un reporte: tres años. Más que eso no cabe en una pantalla útil. */
    public static final int MAX_DIAS = 3 * 366;

    private final ConexionBD bd;
    private final ReporteDAO dao;
    private final CompraDAO compras;
    private final DineroDAO dinero;
    private final FiadoDAO fiado;
    private final Permisos permisos;
    private final Clock reloj;

    public ReporteService(ConexionBD bd, ReporteDAO dao, CompraDAO compras, DineroDAO dinero, FiadoDAO fiado,
                          Permisos permisos, Clock reloj) {
        this.bd = bd;
        this.dao = dao;
        this.compras = compras;
        this.dinero = dinero;
        this.fiado = fiado;
        this.permisos = permisos;
        this.reloj = reloj;
    }

    // ---------- Periodos ----------

    public Periodo hoy() {
        LocalDate d = LocalDate.now(reloj);
        return new Periodo(d, d, "Hoy");
    }

    /** De lunes a hoy. */
    public Periodo semana() {
        LocalDate d = LocalDate.now(reloj);
        return new Periodo(d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), d, "Esta semana");
    }

    /** Del día 1 a hoy. */
    public Periodo mes() {
        LocalDate d = LocalDate.now(reloj);
        return new Periodo(d.withDayOfMonth(1), d, "Este mes");
    }

    /** Rango elegido por el jefe (ambos días incluidos). */
    public static Periodo rango(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            throw new ValidacionException("Elige el primer y el último día del rango.");
        }
        return validar(new Periodo(desde, hasta, "Rango"));
    }

    /** Toda entrada del servicio pasa por aquí: un periodo armado a mano no se salta los límites. */
    private static Periodo validar(Periodo p) {
        if (p == null || p.desde() == null || p.hasta() == null) {
            throw new ValidacionException("Elige el primer y el último día del periodo.");
        }
        if (p.hasta().isBefore(p.desde())) {
            throw new ValidacionException("El último día es antes que el primero: revisa el rango.");
        }
        if (p.dias() > MAX_DIAS) {
            throw new ValidacionException("El rango puede ser de hasta tres años.");
        }
        return p;
    }

    // ---------- Inicio ----------

    /** Ventas de hoy y de la semana en curso (lunes a hoy). */
    public ResumenInicio inicio() {
        Periodo semana = semana();
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            List<TotalDia> dias = porDia(semana, dao.ventas(inicio(semana), fin(semana)),
                    dao.devoluciones(inicio(semana), fin(semana)));
            return new ResumenInicio(dias.get(dias.size() - 1), dias);
        });
    }

    // ---------- Reporte ----------

    public Reporte generar(Periodo p) {
        validar(p);
        String desde = inicio(p);
        String hasta = fin(p);
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            List<VentaFila> ventas = dao.ventas(desde, hasta);
            List<DevolucionFila> devoluciones = dao.devoluciones(desde, hasta);
            long vendido = ventas.stream().mapToLong(VentaFila::totalCentavos).sum();
            long devuelto = devoluciones.stream().mapToLong(DevolucionFila::totalCentavos).sum();
            // La ganancia suma TODO (también un producto cuyo neto quedó en cero pero no su costo)
            List<ProductoVendido> todos = porProducto(dao.lineasVendidas(desde, hasta), dao.lineasDevueltas(desde, hasta));
            long ganancia = todos.stream().mapToLong(ProductoVendido::gananciaCentavos).sum();
            int sinCosto = (int) todos.stream().filter(ProductoVendido::sinCosto).count();
            List<ProductoVendido> productos = todos.stream()
                    .filter(x -> x.cantidad() != 0 || x.importeCentavos() != 0 || x.costoCentavos() != 0).toList();
            return new Reporte(p, ventas.size(), vendido, devuelto, ganancia, sinCosto,
                    porDia(p, ventas, devoluciones), porTrabajador(ventas, devoluciones),
                    porMetodo(dao.pagos(desde, hasta), ventas, devoluciones), productos);
        });
    }

    // ---------- Dinero ----------

    /**
     * Lo que se ganó y lo que se invirtió en el periodo, con cada entrada y salida de dinero. La mercancía comprada va
     * aparte y no se resta de la ganancia: se resta cuando se vende, como costo de lo vendido.
     */
    public ResumenDinero dinero(Periodo p) {
        validar(p);
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            Reporte r = generar(p);
            List<MovimientoDinero> movimientos = dinero.entre(inicio(p), fin(p));
            Map<Concepto, Long> totales = new EnumMap<>(Concepto.class);
            Map<String, TotalPorNombre> gastos = new LinkedHashMap<>(); // «luz» y «Luz» son el mismo gasto
            for (MovimientoDinero m : movimientos) {
                if (m.anulado()) {
                    continue;
                }
                totales.merge(m.concepto(), m.montoCentavos(), Long::sum);
                if (m.concepto() == Concepto.GASTO) {
                    gastos.merge(Textos.normalizar(m.detalle()), new TotalPorNombre(m.detalle(), 1, m.montoCentavos()),
                            (a, b) -> new TotalPorNombre(a.nombre(), a.veces() + 1, a.totalCentavos() + b.totalCentavos()));
                }
            }
            List<TotalPorNombre> porProveedor = compras.invertido(inicio(p), fin(p));
            return new ResumenDinero(p, r.netoCentavos(), r.netoCentavos() - r.gananciaCentavos(),
                    totales.getOrDefault(Concepto.GASTO, 0L), totales.getOrDefault(Concepto.OTRO_INGRESO, 0L),
                    totales.getOrDefault(Concepto.RETIRO, 0L),
                    porProveedor.stream().mapToLong(TotalPorNombre::totalCentavos).sum(), compras.enMercancia(),
                    compras.totalPorPagar(), fiado.totalPorCobrar(),
                    r.productosSinCosto(), movimientos, porProveedor, gastos.values().stream()
                            .sorted(Comparator.comparingLong(TotalPorNombre::totalCentavos).reversed()).toList());
        });
    }

    /** Cada día del periodo, aunque no haya vendido nada (un día en cero también dice algo). */
    private static List<TotalDia> porDia(Periodo p, List<VentaFila> ventas, List<DevolucionFila> devoluciones) {
        Map<LocalDate, long[]> dias = new TreeMap<>();
        for (LocalDate d = p.desde(); !d.isAfter(p.hasta()); d = d.plusDays(1)) {
            dias.put(d, new long[3]); // tickets, vendido, devuelto
        }
        for (VentaFila v : ventas) {
            long[] t = dias.get(dia(v.cobradaEn()));
            if (t != null) {
                t[0]++;
                t[1] += v.totalCentavos();
            }
        }
        for (DevolucionFila d : devoluciones) {
            long[] t = dias.get(dia(d.creadaEn()));
            if (t != null) {
                t[2] += d.totalCentavos();
            }
        }
        List<TotalDia> lista = new ArrayList<>();
        dias.forEach((d, t) -> lista.add(new TotalDia(d, (int) t[0], t[1], t[2])));
        return lista;
    }

    /** Del que más vendió al que menos; incluye a quien solo hizo devoluciones. */
    private static List<TotalTrabajador> porTrabajador(List<VentaFila> ventas, List<DevolucionFila> devoluciones) {
        record Acumulado(String nombre, long[] cifras) {
        }
        Map<Integer, Acumulado> porUsuario = new LinkedHashMap<>();
        for (VentaFila v : ventas) {
            long[] t = porUsuario.computeIfAbsent(v.usuarioId(), id -> new Acumulado(v.usuario(), new long[3])).cifras();
            t[0]++;
            t[1] += v.totalCentavos();
        }
        for (DevolucionFila d : devoluciones) {
            porUsuario.computeIfAbsent(d.usuarioId(), id -> new Acumulado(d.usuario(), new long[3])).cifras()[2] += d.totalCentavos();
        }
        List<TotalTrabajador> lista = new ArrayList<>();
        porUsuario.forEach((id, a) -> lista.add(new TotalTrabajador(id, a.nombre(), (int) a.cifras()[0], a.cifras()[1], a.cifras()[2])));
        lista.sort(Comparator.comparingLong(TotalTrabajador::vendidoCentavos).reversed()
                .thenComparing(TotalTrabajador::nombre, String.CASE_INSENSITIVE_ORDER));
        return lista;
    }

    /**
     * Efectivo (entregado − cambio), tarjeta y transferencia, siempre los tres aunque estén en cero; lo fiado, si se
     * fió algo, y las devoluciones con signo negativo si las hubo. La suma da el neto del periodo.
     */
    private static List<TotalMetodo> porMetodo(List<PagoFila> pagos, List<VentaFila> ventas,
                                               List<DevolucionFila> devoluciones) {
        Map<MetodoPago, Long> montos = new EnumMap<>(MetodoPago.class);
        for (MetodoPago m : MetodoPago.values()) {
            montos.put(m, 0L);
        }
        for (PagoFila p : pagos) {
            montos.merge(MetodoPago.valueOf(p.metodo()), p.montoCentavos(), Long::sum);
        }
        long cambio = ventas.stream().mapToLong(VentaFila::cambioCentavos).sum();
        montos.merge(MetodoPago.EFECTIVO, -cambio, Long::sum);
        List<TotalMetodo> lista = new ArrayList<>();
        montos.forEach((m, monto) -> {
            if (m != MetodoPago.FIADO || monto != 0) { // una tienda que no fía no necesita verlo
                lista.add(new TotalMetodo(m.etiqueta(), monto));
            }
        });
        long aFiado = devoluciones.stream().mapToLong(DevolucionFila::aFiadoCentavos).sum();
        long enEfectivo = devoluciones.stream().mapToLong(DevolucionFila::totalCentavos).sum() - aFiado;
        if (enEfectivo > 0) {
            lista.add(new TotalMetodo("Devoluciones (efectivo)", -enEfectivo));
        }
        if (aFiado > 0) {
            lista.add(new TotalMetodo("Devoluciones (de lo fiado)", -aFiado));
        }
        return lista;
    }

    /**
     * Por producto y unidad (si cambió de pieza a kg, son renglones distintos: no se suman piezas con
     * kilos): vendido menos devuelto, con su costo. Del que más dejó (importe) al que menos. Incluye los que
     * quedaron en cero: quien llama decide cuáles mostrar.
     */
    private static List<ProductoVendido> porProducto(List<LineaFila> vendidas, List<LineaFila> devueltas) {
        record Clave(long productoId, Unidad unidad) {
        }
        Map<Clave, long[]> cifras = new LinkedHashMap<>(); // cantidad, importe, costo, sinCosto, conCosto
        Map<Clave, String> nombres = new LinkedHashMap<>();
        for (int signo : new int[] {1, -1}) {
            for (LineaFila l : signo == 1 ? vendidas : devueltas) {
                Clave k = new Clave(l.productoId(), l.unidad());
                nombres.putIfAbsent(k, l.nombre());
                long[] t = cifras.computeIfAbsent(k, x -> new long[5]);
                t[0] += signo * l.cantidad();
                t[1] += signo * l.importeCentavos();
                t[2] += signo * costo(l);
                // Ventas y devoluciones: si alguna tiene costo, se muestra el costo neto; si a alguna le falta, es parcial
                t[l.costoUnitarioCentavos() == 0 ? 3 : 4] = 1;
            }
        }
        List<ProductoVendido> lista = new ArrayList<>();
        cifras.forEach((k, t) -> lista.add(new ProductoVendido(k.productoId(), nombres.get(k), k.unidad(),
                t[0], t[1], t[2], t[3] == 1, t[4] == 1)));
        lista.sort(Comparator.comparingLong(ProductoVendido::importeCentavos).reversed()
                .thenComparing(ProductoVendido::nombre, String.CASE_INSENSITIVE_ORDER));
        return lista;
    }

    /**
     * Costo de una línea con el mismo redondeo que su importe. En una devolución se calcula sobre lo
     * acumulado (costo de todo lo devuelto hasta esta vez menos lo de antes), como el reembolso de Caja: dos
     * devoluciones de 50 g revierten exactamente el costo de la venta de 100 g.
     */
    private static long costo(LineaFila l) {
        return costoAcumulado(l, l.cantidadPrevia() + l.cantidad()) - costoAcumulado(l, l.cantidadPrevia());
    }

    private static long costoAcumulado(LineaFila l, long cantidad) {
        long deLaLinea = l.unidad().importe(l.costoUnitarioCentavos(), l.cantidadLinea());
        return cantidad >= l.cantidadLinea() ? deLaLinea
                : Math.min(deLaLinea, l.unidad().importe(l.costoUnitarioCentavos(), cantidad));
    }

    /** Tickets cobrados en el periodo con sus renglones, leídos juntos (para exportar a Excel). */
    public com.pos.core.model.Reportes.VentasDetalladas ventasDetalladas(Periodo p) {
        validar(p);
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            return new com.pos.core.model.Reportes.VentasDetalladas(p, dao.tickets(inicio(p), fin(p)),
                    dao.renglonesDeTickets(inicio(p), fin(p)));
        });
    }

    // ---------- Cortes ----------

    /** Turnos abiertos en el periodo, del más reciente al más antiguo. */
    public List<CorteHistorial> cortes(Periodo p) {
        validar(p);
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            return dao.turnos(inicio(p), fin(p)).stream()
                    .map(t -> new CorteHistorial(t.turno(), t.abrio(), t.cerro(), t.ventas(), t.vendidoCentavos()))
                    .toList();
        });
    }

    // ---------- Fechas ----------

    private static String inicio(Periodo p) {
        return p.desde() + " 00:00:00";
    }

    /** Medianoche del día siguiente (excluida): así entra todo el último día, hasta el último segundo. */
    private static String fin(Periodo p) {
        return p.hasta().plusDays(1) + " 00:00:00";
    }

    private static LocalDate dia(String marca) {
        return LocalDate.parse(marca.substring(0, 10));
    }
}
