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
        ResumenCorte detalle = caja.turnos.detalle(cerrado.turno().id()).resumen();
        assertEquals(55_900, detalle.esperadoCentavos());
        assertEquals(5_900, detalle.efectivoNetoCentavos());
    }

    @Test
    void lasVentasAnterioresAV6UsanElCostoActual() {
        caja.abrirCaja(50_000);
        vender(efectivo(2_950), caja.leche, PIEZA);
        // Como una venta de antes de la migración: sin costo congelado
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate("UPDATE venta_lineas SET costo_unitario_centavos = NULL"));
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate(
                "UPDATE productos SET costo_centavos = 2000 WHERE id = " + caja.leche.id()));
        assertEquals(2_950 - 2_000, reporteComoJefe(caja.reportes.hoy()).gananciaCentavos());
    }

    @Test
    void unaDevolucionCuentaElDiaQueSeHizoAunqueLaVentaSeaDeOtroDia() {
        caja.abrirCaja(50_000);
        caja.reloj.poner(LocalDateTime.of(2026, 11, 30, 18, 0)); // lunes
        long folio = vender(efectivo(5_900), caja.leche, 2 * PIEZA);
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 12, 30)); // martes
        caja.devoluciones.devolver(folio, Map.of(caja.devoluciones.buscar(folio).lineas().get(0).lineaId(), PIEZA),
                caja.autorizar(Operacion.DEVOLUCION));

        Reporte martes = reporteComoJefe(caja.reportes.hoy());
        assertEquals(0, martes.tickets());
        assertEquals(2_950, martes.devueltoCentavos());
        assertEquals(-2_950, martes.netoCentavos(), "Ese día solo salió dinero");
        ProductoVendido leche = martes.masVendidos().get(0);
        assertEquals(-PIEZA, leche.cantidad(), "Neto del periodo: se devolvió una pieza vendida antes");
        assertEquals(-(2_950 - 1_475), martes.gananciaCentavos());
        Reporte semana = caja.reportes.generar(caja.reportes.semana());
        assertEquals(5_900 - 2_950, semana.netoCentavos());
        assertEquals(PIEZA, semana.masVendidos().get(0).cantidad());
    }

    @Test
    void pagoMixtoDosTrabajadoresYVentasEnPausaQueNoCuentan() {
        caja.abrirCaja(50_000);
        Ticket mixto = new Ticket();
        caja.ventas.agregar(mixto, caja.leche, 2 * PIEZA); // $59.00: $20 tarjeta + $50 efectivo (cambio $11)
        caja.ventas.cobrar(mixto, List.of(new Pago(MetodoPago.TARJETA, 2_000, "1111"), efectivo(5_000)));
        Ticket pausada = new Ticket();
        caja.ventas.agregar(pausada, caja.leche, 5 * PIEZA);
        caja.ventas.pausar(pausada, "Señora del 5");
        Sesion.iniciar(caja.datos.cajero("Pedro Sánchez", "2580"), null);
        vender(efectivo(18_000), caja.queso, 1000); // $180.00

        Reporte r = reporteComoJefe(caja.reportes.hoy());
        assertEquals(2, r.tickets(), "La venta en pausa no cuenta");
        assertEquals(List.of(new TotalMetodo("Efectivo", 3_900 + 18_000), new TotalMetodo("Tarjeta", 2_000),
                new TotalMetodo("Transferencia", 0)), r.porMetodo());
        assertEquals("Pedro Sánchez", r.porTrabajador().get(0).nombre(), "Del que más vendió al que menos");
        assertEquals("Ana López", r.porTrabajador().get(1).nombre());
    }

    @Test
    void unTurnoQueCruzaLaMedianocheCuentaElDiaQueSeAbrio() {
        caja.reloj.poner(LocalDateTime.of(2026, 11, 30, 22, 0)); // lunes en la noche
        caja.abrirCaja(50_000);
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 6, 0));   // martes temprano
        caja.cerrarCaja(50_000);
        Sesion.iniciar(caja.jefe, null);
        assertEquals(1, caja.reportes.cortes(ReporteService.rango(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 30))).size());
        assertTrue(caja.reportes.cortes(caja.reportes.hoy()).isEmpty());
    }

    private void costo(Producto p, long centavos) {
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate(
                "UPDATE productos SET costo_centavos = " + centavos + " WHERE id = " + p.id()));
    }

    @Test
    void laGananciaCuentaUnProductoCuyoNetoQuedoEnCeroPeroNoSuCosto() {
        caja.abrirCaja(50_000);
        caja.reloj.poner(LocalDateTime.of(2026, 11, 30, 18, 0)); // lunes: costo $14.75
        long folio = vender(efectivo(2_950), caja.leche, PIEZA);
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 12, 30)); // martes: costo $12.00
        costo(caja.leche, 1_200);
        vender(efectivo(2_950), caja.leche, PIEZA);
        caja.devoluciones.devolver(folio, Map.of(caja.devoluciones.buscar(folio).lineas().get(0).lineaId(), PIEZA),
                caja.autorizar(Operacion.DEVOLUCION));

        Reporte martes = reporteComoJefe(caja.reportes.hoy());
        // Vendido y devuelto se anulan, pero el costo no: $12.00 − $14.75
        assertEquals(1_475 - 1_200, martes.gananciaCentavos());
        assertEquals(1, martes.masVendidos().size(), "El renglón se ve: su costo no quedó en cero");
        assertEquals(0, martes.masVendidos().get(0).cantidad());
    }

    @Test
    void dosDevolucionesAGranelRevientenExactamenteElCostoDeLaVenta() {
        costo(caja.queso, 3_125); // $31.25/kg: 100 g cuestan $3.13, 50 g "sueltos" $1.56
        caja.abrirCaja(50_000);
        long folio = vender(efectivo(1_800), caja.queso, 100);
        long linea = caja.devoluciones.buscar(folio).lineas().get(0).lineaId();
        caja.devoluciones.devolver(folio, Map.of(linea, 50L), caja.autorizar(Operacion.DEVOLUCION));
        caja.devoluciones.devolver(folio, Map.of(linea, 50L), caja.autorizar(Operacion.DEVOLUCION));
        Reporte r = reporteComoJefe(caja.reportes.hoy());
        assertEquals(0, r.gananciaCentavos(), "Sin costo residual: se devolvió todo");
        assertTrue(r.masVendidos().isEmpty());
    }

    @Test
    void unProductoVendidoConYSinCostoSeMarcaParcial() {
        costo(caja.leche, 0);
        caja.abrirCaja(50_000);
        vender(efectivo(2_950), caja.leche, PIEZA);
        costo(caja.leche, 1_475);
        vender(efectivo(2_950), caja.leche, PIEZA);
        ProductoVendido leche = reporteComoJefe(caja.reportes.hoy()).masVendidos().get(0);
        assertTrue(leche.sinCosto() && leche.conCosto());
        assertEquals(1_475, leche.costoCentavos());
    }

    @Test
    void unaVentaSinCostoYLaDevolucionDeOtraConCostoMuestranElCostoNeto() {
        caja.abrirCaja(50_000);
        caja.reloj.poner(LocalDateTime.of(2026, 11, 30, 18, 0)); // lunes, con costo $14.75
        long folio = vender(efectivo(2_950), caja.leche, PIEZA);
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 12, 30)); // martes, sin costo
        costo(caja.leche, 0);
        vender(efectivo(2_950), caja.leche, PIEZA);
        caja.devoluciones.devolver(folio, Map.of(caja.devoluciones.buscar(folio).lineas().get(0).lineaId(), PIEZA),
                caja.autorizar(Operacion.DEVOLUCION));
        ProductoVendido leche = reporteComoJefe(caja.reportes.hoy()).masVendidos().get(0);
        assertEquals(-1_475, leche.costoCentavos(), "Se ve el costo revertido por la devolución");
        assertTrue(leche.conCosto() && leche.sinCosto(), "Costo parcial, no «Sin costo»");
        assertEquals(1_475, leche.gananciaCentavos());
    }

    @Test
    void elReporteLeeUnaFotoCoherenteSinFrenarACaja() {
        caja.abrirCaja(50_000);
        vender(efectivo(2_950), caja.leche, PIEZA);
        com.pos.core.db.ConexionBD otraVentana = new com.pos.core.db.ConexionBD(carpeta.resolve("prueba.db"));
        long inicio = System.nanoTime();
        long leche = caja.leche.id();
        long[] costos = caja.datos.bd.enLectura(c -> {
            long antes = costoDe(c, leche);
            // Mientras el jefe lee, "otra ventana" cambia ESE dato y confirma sin esperar el candado
            otraVentana.enTransaccion(c2 -> c2.createStatement().executeUpdate(
                    "UPDATE productos SET costo_centavos = 999 WHERE id = " + leche));
            return new long[] {antes, costoDe(c, leche)};
        });
        assertTrue(System.nanoTime() - inicio < 2_000_000_000L, "La escritura no esperó al lector");
        assertEquals(costos[0], costos[1], "Dentro de la lectura todo es del mismo momento");
        assertEquals(999L, (long) caja.datos.bd.usar(c -> costoDe(c, leche)), "La siguiente lectura ya ve el cambio");
    }

    private static long costoDe(java.sql.Connection c, long productoId) throws java.sql.SQLException {
        try (var rs = c.createStatement().executeQuery("SELECT costo_centavos FROM productos WHERE id = " + productoId)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    @Test
    void unPeriodoArmadoAManoTambienSeValida() {
        Sesion.iniciar(caja.jefe, null);
        assertThrows(ValidacionException.class, () -> caja.reportes.generar(
                new Periodo(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1), "x")));
        assertThrows(ValidacionException.class, () -> caja.reportes.cortes(
                new Periodo(LocalDate.of(2020, 1, 1), LocalDate.of(2026, 12, 1), "x")));
        assertEquals(1_000, com.pos.core.model.Reportes.promedio(2_999, 3), "$29.99 / 3 = $10.00 (mitad hacia arriba)");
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
