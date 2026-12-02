package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.ResumenCorte;
import com.pos.core.model.Producto;
import com.pos.core.model.Reportes.CorteHistorial;
import com.pos.core.model.Reportes.Periodo;
import com.pos.core.model.Reportes.ProductoVendido;
import com.pos.core.model.Reportes.Reporte;
import com.pos.core.model.Reportes.ResumenInicio;
import com.pos.core.model.Reportes.TotalMetodo;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Inicio, reportes por periodo e historial de cortes (Módulo 3, sección E). El reloj empieza el martes 1/12/2026. */
class JefeReportesTest {

    private static final long PIEZA = 1000;

    @TempDir
    Path carpeta;

    private CajaPrueba caja;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        Sesion.iniciar(caja.ana, null);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    private long vender(Pago pago, Producto producto, long cantidad) {
        Ticket t = new Ticket();
        caja.ventas.agregar(t, producto, cantidad);
        return caja.ventas.cobrar(t, List.of(pago)).folio();
    }

    private static Pago efectivo(long centavos) {
        return new Pago(MetodoPago.EFECTIVO, centavos, "");
    }

    private Reporte reporteComoJefe(Periodo p) {
        Sesion.iniciar(caja.jefe, null);
        return caja.reportes.generar(p);
    }

    @Test
    void elReporteDelDiaCuadraVentasDevolucionesMetodosYGanancia() {
        caja.abrirCaja(50_000);
        vender(efectivo(10_000), caja.leche, 2 * PIEZA);                      // $59.00, cambio $41.00
        vender(new Pago(MetodoPago.TARJETA, 2_950, "1111"), caja.leche, PIEZA); // $29.50
        long folio = vender(efectivo(6_300), caja.queso, 350);                 // $63.00 exacto
        caja.devoluciones.devolver(folio, Map.of(caja.devoluciones.buscar(folio).lineas().get(0).lineaId(), 350L),
                caja.autorizar(Operacion.DEVOLUCION));                         // −$63.00

        Reporte r = reporteComoJefe(caja.reportes.hoy());
        assertEquals(3, r.tickets());
        assertEquals(15_150, r.vendidoCentavos());
        assertEquals(6_300, r.devueltoCentavos());
        assertEquals(8_850, r.netoCentavos());
        assertEquals(5_050, r.promedioCentavos());
        // Efectivo = entregado − cambio; las devoluciones restan aparte: la suma es el neto
        assertEquals(List.of(new TotalMetodo("Efectivo", 12_200), new TotalMetodo("Tarjeta", 2_950),
                new TotalMetodo("Transferencia", 0), new TotalMetodo("Devoluciones (efectivo)", -6_300)), r.porMetodo());
        assertEquals(r.netoCentavos(), r.porMetodo().stream().mapToLong(TotalMetodo::montoCentavos).sum());
        // El queso se devolvió completo: ya no es un "más vendido"; la leche dejó $88.50 con costo $44.25
        assertEquals(1, r.masVendidos().size());
        ProductoVendido leche = r.masVendidos().get(0);
        assertEquals(3 * PIEZA, leche.cantidad());
        assertEquals(8_850, leche.importeCentavos());
        assertEquals(4_425, leche.costoCentavos());
        assertEquals(4_425, r.gananciaCentavos());
        assertEquals(1, r.porTrabajador().size());
        assertEquals("Ana López", r.porTrabajador().get(0).nombre());
        assertEquals(6_300, r.porTrabajador().get(0).devueltoCentavos());
        assertEquals(1, r.porDia().size());
        assertEquals(8_850, r.porDia().get(0).netoCentavos());
    }

    @Test
    void elCostoSeCongelaAlCobrar() {
        caja.abrirCaja(50_000);
        vender(efectivo(2_950), caja.leche, PIEZA); // costo de hoy: $14.75
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate(
                "UPDATE productos SET costo_centavos = 2500 WHERE id = " + caja.leche.id()));
        assertEquals(2_950 - 1_475, reporteComoJefe(caja.reportes.hoy()).gananciaCentavos(),
                "Subir el costo después no cambia la ganancia de la venta ya hecha");
    }

    @Test
    void unProductoSinCostoSeSenala() {
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate(
                "UPDATE productos SET costo_centavos = 0 WHERE id = " + caja.leche.id()));
        caja.abrirCaja(50_000);
        vender(efectivo(2_950), caja.leche, PIEZA);
        Reporte r = reporteComoJefe(caja.reportes.hoy());
        assertEquals(1, r.productosSinCosto());
        assertTrue(r.masVendidos().get(0).sinCosto());
    }

    @Test
    void cadaVentaCuentaElDiaQueSeCobroHastaElUltimoSegundo() {
        caja.abrirCaja(50_000);
        caja.reloj.poner(LocalDateTime.of(2026, 11, 30, 23, 59, 59)); // lunes, último segundo
        vender(efectivo(2_950), caja.leche, PIEZA);
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 0, 0, 0));     // martes, primer segundo
        vender(efectivo(5_900), caja.leche, 2 * PIEZA);

        Reporte lunes = reporteComoJefe(ReporteService.rango(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 30)));
        assertEquals(2_950, lunes.vendidoCentavos());
        ResumenInicio inicio = caja.reportes.inicio();
        assertEquals(5_900, inicio.hoy().vendidoCentavos());
        assertEquals(2, inicio.semana().size(), "Lunes y martes");
        assertEquals(8_850, inicio.vendidoSemanaCentavos());
        assertEquals(2, inicio.ticketsSemana());
        // Un rango sin ventas trae sus días en cero
        Reporte vacio = caja.reportes.generar(ReporteService.rango(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 7)));
        assertEquals(7, vacio.porDia().size());
        assertEquals(0, vacio.promedioCentavos());
    }

    @Test
    void periodosYValidacionDelRango() {
        assertEquals(LocalDate.of(2026, 11, 30), caja.reportes.semana().desde(), "La semana empieza el lunes");
        assertEquals(LocalDate.of(2026, 12, 1), caja.reportes.mes().desde());
        assertEquals(1, caja.reportes.hoy().dias());
        assertThrows(ValidacionException.class, () -> ReporteService.rango(null, LocalDate.of(2026, 12, 1)));
        assertThrows(ValidacionException.class,
                () -> ReporteService.rango(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)));
        assertThrows(ValidacionException.class,
                () -> ReporteService.rango(LocalDate.of(2020, 1, 1), LocalDate.of(2026, 12, 1)), "Más de tres años");
    }

    @Test
    void elHistorialDeCortesMuestraDiferenciasYElDetalle() {
        caja.abrirCaja(50_000);
        vender(efectivo(5_900), caja.leche, 2 * PIEZA);
        caja.cerrarCaja(55_400); // esperado $559.00, faltan $5.00
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 15, 0));
        caja.abrirCaja(30_000);

        Sesion.iniciar(caja.jefe, null);
        List<CorteHistorial> cortes = caja.reportes.cortes(caja.reportes.hoy());
        assertEquals(2, cortes.size());
        assertNull(cortes.get(0).turno().cerradoEn(), "El más reciente primero: el abierto");
        assertNull(cortes.get(0).cerro());
        CorteHistorial cerrado = cortes.get(1);
        assertEquals("Ana López", cerrado.abrio());
        assertEquals("Ana López", cerrado.cerro());
        assertEquals(1, cerrado.ventas());
        assertEquals(5_900, cerrado.vendidoCentavos());
        assertEquals(-500, cerrado.turno().diferenciaCentavos());
        ResumenCorte detalle = caja.turnos.detalle(cerrado.turno().id());
        assertEquals(55_900, detalle.esperadoCentavos());
        assertEquals(5_900, detalle.efectivoNetoCentavos());
    }

    @Test
    void soloElJefeVeReportesYCortes() {
        assertThrows(ValidacionException.class, () -> caja.reportes.generar(caja.reportes.hoy()));
        assertThrows(ValidacionException.class, () -> caja.reportes.inicio());
        assertThrows(ValidacionException.class, () -> caja.reportes.cortes(caja.reportes.hoy()));
        caja.abrirCaja(50_000);
        long turno = caja.turnos.resumen().turnoId();
        assertThrows(ValidacionException.class, () -> caja.turnos.detalle(turno));
    }
}
