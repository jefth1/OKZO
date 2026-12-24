package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.dao.TurnoDAOSQLite;
import com.pos.core.db.DatosException;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.ResumenCorte;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.model.Evento;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.service.TurnoService.CorteDesactualizadoException;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import com.pos.core.model.Caja.Renglon;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Reglas de caja que surgieron de la revisión de la sección A (seguridad, dinero e integridad). */
class CajaReglasTest {

    private static final long PIEZA = Unidad.MIL;

    @TempDir
    Path carpeta;

    private CajaPrueba caja;
    private Ticket ticket;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        caja.abrirCaja(50_000);
        ticket = new Ticket();
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    private static Pago efectivo(long c) {
        return new Pago(MetodoPago.EFECTIVO, c, "");
    }

    private void sql(String sentencia) {
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate(sentencia));
    }

    private long entero(String consulta) {
        return caja.datos.bd.usar(c -> {
            try (ResultSet rs = c.createStatement().executeQuery(consulta)) {
                rs.next();
                return rs.getLong(1);
            }
        });
    }

    // ---------- Autorización ----------

    @Test
    void laAutorizacionEsParaUnaOperacionYUnaSesion() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        Autorizacion paraDevolucion = caja.autorizar(Operacion.DEVOLUCION);
        assertThrows(ValidacionException.class, () -> caja.ventas.cancelar(ticket, paraDevolucion), "Otra operación");

        Autorizacion deAna = caja.autorizar(Operacion.CANCELAR_VENTA);
        Sesion.iniciar(caja.jefe, null); // cambió la sesión
        assertThrows(ValidacionException.class, () -> caja.ventas.cancelar(ticket, deAna), "Otra sesión");
        assertFalse(ticket.vacio());
    }

    @Test
    void unErrorCorregibleNoGastaLaAutorizacion() {
        Ticket t = new Ticket();
        caja.ventas.agregar(t, caja.leche, 3 * PIEZA);
        long folio = caja.ventas.cobrar(t, List.of(efectivo(10_000))).folio();
        long linea = caja.devoluciones.buscar(folio).lineas().get(0).lineaId();
        Autorizacion a = caja.autorizar(Operacion.DEVOLUCION);
        assertThrows(ValidacionException.class, () -> caja.devoluciones.devolver(folio, Map.of(linea, 9 * PIEZA), a));
        caja.devoluciones.devolver(folio, Map.of(linea, PIEZA), a); // la misma autorización sigue sirviendo
    }

    // ---------- Catálogo vigente ----------

    @Test
    void alAgregarYAlCobrarMandaElCatalogoVigente() {
        Producto deLaBusqueda = caja.leche;
        sql("UPDATE productos SET precio_centavos = 3100 WHERE id = " + deLaBusqueda.id());
        caja.ventas.agregar(ticket, deLaBusqueda, PIEZA);
        assertEquals(3100, ticket.totalCentavos(), "Precio vigente al agregar (luego queda congelado)");

        sql("UPDATE productos SET activo = 0 WHERE id = " + caja.queso.id());
        assertThrows(ValidacionException.class, () -> caja.ventas.agregar(ticket, caja.queso, 300));

        // Reclasificado como alcohol con el ticket abierto, y hoy es ley seca: no se cobra
        sql("UPDATE productos SET es_alcohol = 1 WHERE id = " + deLaBusqueda.id());
        sql("INSERT INTO dias_ley_seca (fecha, motivo) VALUES ('2026-12-01', 'Elecciones')");
        assertThrows(ValidacionException.class, () -> caja.ventas.cobrar(ticket, List.of(efectivo(5_000))));
    }

    @Test
    void unProductoDesactivadoNoSeCobra() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        sql("UPDATE productos SET activo = 0 WHERE id = " + caja.leche.id());
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> caja.ventas.cobrar(ticket, List.of(efectivo(5_000))));
        assertTrue(e.getMessage().contains("quítalo del ticket"), e.getMessage());
    }

    @Test
    void subirLaCantidadDeAlcoholFueraDeHorarioSeRechaza() {
        caja.ventas.agregar(ticket, caja.cerveza, PIEZA);
        caja.reloj.poner(LocalDateTime.of(2026, 12, 1, 23, 0));
        assertThrows(ValidacionException.class, () -> caja.ventas.cambiarCantidad(ticket, 0, 2 * PIEZA));
        caja.ventas.cambiarCantidad(ticket, 0, PIEZA); // igual o menos sí
    }

    @Test
    void leySecaDelDiaDeLaJornadaConHorarioNocturno() {
        sql("UPDATE regla_alcohol SET hora_inicio = '18:00', hora_fin = '02:00'");
        sql("INSERT INTO dias_ley_seca (fecha, motivo) VALUES ('2026-12-01', 'Elecciones')");
        caja.reloj.poner(LocalDateTime.of(2026, 12, 2, 1, 0)); // jornada que empezó el día 1
        assertThrows(ValidacionException.class, () -> caja.ventas.agregar(ticket, caja.cerveza, PIEZA));
    }

    // ---------- Cantidades, límites y total ----------

    @Test
    void unaCantidadNegativaNoReduceUnRenglonAlAgregar() {
        caja.ventas.agregar(ticket, caja.leche, 3 * PIEZA);
        assertThrows(ValidacionException.class, () -> caja.ventas.agregar(ticket, caja.leche, -2 * PIEZA));
        assertEquals(3 * PIEZA, ticket.renglones().get(0).cantidad());
    }

    @Test
    void elTotalTieneLimiteYNoSeDesborda() {
        Producto caro = caja.producto("999", "Artículo muy caro", Unidad.PIEZA, 60_000_000, 10, false);
        caja.ventas.agregar(ticket, caro, PIEZA);
        assertThrows(ValidacionException.class, () -> caja.ventas.agregar(ticket, caro, PIEZA));
        assertEquals(60_000_000, ticket.totalCentavos(), "El ticket quedó como estaba");
        Producto absurdo = caja.producto("998", "Precio absurdo", Unidad.PIEZA, Long.MAX_VALUE / 2, 10, false);
        assertThrows(ValidacionException.class, () -> caja.ventas.agregar(ticket, absurdo, 3 * PIEZA));
    }

    @Test
    void reducirAUnPesoQueValeCeroNoDejaRegistroFalso() {
        Producto sal = caja.producto(null, "Sal a granel", Unidad.KG, 100, 10, false); // $1.00/kg
        caja.ventas.agregar(ticket, sal, 6);                                           // 6 g = $0.01
        long antes = entero("SELECT COUNT(*) FROM bitacora");
        assertThrows(ValidacionException.class, () -> caja.ventas.cambiarCantidad(ticket, 0, 4));
        assertEquals(antes, entero("SELECT COUNT(*) FROM bitacora"));
        assertEquals(6, ticket.renglones().get(0).cantidad());
    }

    @Test
    void elEfectivoExactoDeUnTicketGrandeCabeEnUnPago() {
        Producto caro = caja.producto("990", "Refrigerador", Unidad.PIEZA, 12_500_000, 2, false); // $125,000
        caja.ventas.agregar(ticket, caro, PIEZA);
        assertEquals(0, caja.ventas.cobrar(ticket, List.of(efectivo(12_500_000))).cambioCentavos());
    }

    @Test
    void unPagoIncompletoSeRechazaConMensaje() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        List<Pago> conNulo = new java.util.ArrayList<>();
        conNulo.add(null);
        assertThrows(ValidacionException.class, () -> caja.ventas.cobrar(ticket, conNulo));
        assertThrows(ValidacionException.class,
                () -> caja.ventas.cobrar(ticket, List.of(new Pago(null, 5_000, ""))));
    }

    @Test
    void unPesoQueValeCeroNoSeAgrega() {
        Producto barato = caja.producto(null, "Sal a granel", Unidad.KG, 100, 10, false); // $1.00/kg
        assertThrows(ValidacionException.class, () -> caja.ventas.agregar(ticket, barato, 4)); // 4 g = $0.004
    }

    // ---------- Pagos ----------

    @Test
    void cadaPagoSeComparaConLoQueFalta() {
        assertThrows(ValidacionException.class, () -> VentaService.calcularCambio(10_000,
                List.of(efectivo(8_000), new Pago(MetodoPago.TARJETA, 5_000, ""))), "Solo faltaban $20");
        assertEquals(3_000, VentaService.calcularCambio(10_000,
                List.of(new Pago(MetodoPago.TARJETA, 5_000, ""), efectivo(8_000))));
    }

    @Test
    void deLaTarjetaSoloSeGuardanLosUltimosCuatroDigitos() {
        assertThrows(ValidacionException.class, () -> VentaService.calcularCobro(10_000,
                List.of(new Pago(MetodoPago.TARJETA, 10_000, "4111111111111111"))), "Número completo");
        assertThrows(ValidacionException.class, () -> VentaService.calcularCobro(10_000,
                List.of(new Pago(MetodoPago.TARJETA, 10_000, "42a2"))));
        assertThrows(ValidacionException.class, () -> VentaService.calcularCobro(10_000,
                List.of(new Pago(MetodoPago.EFECTIVO, 10_000, "nota"))), "El efectivo no lleva referencia");
        VentaService.calcularCobro(10_000, List.of(new Pago(MetodoPago.TARJETA, 10_000, "4242")));
        VentaService.calcularCobro(10_000, List.of(new Pago(MetodoPago.TARJETA, 10_000, "")));
        VentaService.calcularCobro(10_000, List.of(new Pago(MetodoPago.TRANSFERENCIA, 10_000, "SPEI 12345")));
    }

    @Test
    void elCalculoDelCobroAceptaPagosParcialesSinGuardar() {
        var parcial = VentaService.calcularCobro(10_000, List.of(new Pago(MetodoPago.TARJETA, 6_000, "")));
        assertFalse(parcial.completo());
        assertEquals(4_000, parcial.restanteCentavos());
        var completo = VentaService.calcularCobro(10_000,
                List.of(new Pago(MetodoPago.TARJETA, 6_000, ""), efectivo(5_000)));
        assertTrue(completo.completo());
        assertEquals(1_000, completo.cambioCentavos());
        assertEquals(0, entero("SELECT COUNT(*) FROM ventas"), "No guardó nada");
    }

    @Test
    void unTicketDeCeroSeCierraSinPagos() {
        Producto regalo = caja.producto("777", "Bolsa", Unidad.PIEZA, 0, 100, false);
        caja.ventas.agregar(ticket, regalo, PIEZA);
        assertThrows(ValidacionException.class, () -> caja.ventas.cobrar(ticket, List.of(efectivo(100))));
        assertEquals(0, caja.ventas.cobrar(ticket, List.of()).cambioCentavos());
    }

    @Test
    void elDetalleDeUnaVentaTraePagosYCambio() {
        caja.ventas.agregar(ticket, caja.leche, 4 * PIEZA); // $118
        long folio = caja.ventas.cobrar(ticket, List.of(new Pago(MetodoPago.TARJETA, 10_000, "4242"),
                efectivo(2_000))).folio();
        VentaDetalle d = caja.devoluciones.buscar(folio);
        assertEquals(200, d.cambioCentavos());
        assertEquals(2, d.pagos().size());
        assertEquals("4242", d.pagos().get(0).referencia());
    }

    // ---------- Reanudar sin perder la venta ----------

    @Test
    void unaVentaReanudadaNoSePierdeSiLaAppSeCierra() {
        caja.ventas.agregar(ticket, caja.leche, 2 * PIEZA);
        long id = caja.ventas.pausar(ticket, "Don Pepe");
        caja.ventas.reanudar(ticket, id);
        assertTrue(caja.ventas.pausadas().isEmpty(), "Mientras está en pantalla no aparece en pausadas");

        // La misma ejecución nunca libera la venta que tiene en pantalla
        assertEquals(0, caja.ventas.recuperarReanudadas(ticket));

        // Cierre inesperado: el ticket en memoria se pierde; la app nueva la recupera al entrar a Caja
        VentaService trasReiniciar = caja.otraEjecucion();
        Ticket nuevo = new Ticket();
        assertEquals(1, trasReiniciar.recuperarReanudadas(nuevo));
        assertEquals("Don Pepe", trasReiniciar.pausadas().get(0).nota());

        trasReiniciar.reanudar(nuevo, id);
        trasReiniciar.cobrar(nuevo, List.of(efectivo(10_000)));
        assertEquals(0, entero("SELECT COUNT(*) FROM ventas WHERE estado <> 'COBRADA'"), "Se resolvió al cobrar");
        caja.cerrarCaja(50_000 + 5_900); // sin pendientes: el corte procede
    }

    @Test
    void siOtraVentanaRecuperaLaVentaLaPrimeraPierdeSuTomaSinDanarDatos() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        long id = caja.ventas.pausar(ticket, "");
        caja.ventas.reanudar(ticket, id);
        caja.otraEjecucion().recuperarReanudadas(new Ticket()); // otra ventana la regresa a pausadas

        assertThrows(VentaService.TomaPerdidaException.class, () -> caja.ventas.cobrar(ticket, List.of(efectivo(5_000))));
        assertTrue(ticket.vacio(), "El ticket se descarta; la venta sigue guardada");
        assertEquals(1, caja.ventas.pausadas().size());
        assertEquals(0, entero("SELECT COUNT(*) FROM ventas WHERE estado = 'COBRADA'"));
    }

    @Test
    void unaReanudadaAbandonadaEnLaMismaEjecucionSeRecupera() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        long id = caja.ventas.pausar(ticket, "Don Pepe");
        caja.ventas.reanudar(ticket, id);
        // El cajero sale sin resolverla y la pantalla descarta su ticket (sin reiniciar la app)
        Ticket otraVez = new Ticket();
        assertEquals(1, caja.ventas.recuperarReanudadas(otraVez));
        assertEquals(1, caja.ventas.pausadas().size());
    }

    @Test
    void alSalirDeCajaLaVentaEnCursoSePausa() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        long id = caja.ventas.pausar(ticket, "");
        caja.ventas.reanudar(ticket, id);
        caja.ventas.agregar(ticket, caja.queso, 300);
        assertTrue(caja.ventas.pausarAlSalir(ticket));
        assertTrue(ticket.vacio());
        assertEquals("Pausada al salir", caja.ventas.pausadas().get(0).nota());
        assertEquals(2, caja.ventas.pausadas().get(0).renglones().size(), "Con los cambios hechos");
        assertFalse(caja.ventas.pausarAlSalir(new Ticket()));
    }

    @Test
    void alReanudarYSalirSeConservaLaNota() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        long id = caja.ventas.pausar(ticket, "Señora del 5");
        caja.ventas.reanudar(ticket, id);
        assertEquals("Señora del 5", ticket.nota());
        caja.ventas.pausarAlSalir(ticket);
        assertEquals("Señora del 5", caja.ventas.pausadas().get(0).nota());
    }

    @Test
    void conLaTomaPerdidaNoSeAuditanCambiosNiSeGastaLaAutorizacion() {
        caja.ventas.agregar(ticket, caja.leche, 2 * PIEZA);
        caja.ventas.agregar(ticket, caja.queso, 300);
        long id = caja.ventas.pausar(ticket, "");
        caja.ventas.reanudar(ticket, id);
        caja.otraEjecucion().recuperarReanudadas(new Ticket());
        long antes = entero("SELECT COUNT(*) FROM bitacora");

        assertThrows(VentaService.TomaPerdidaException.class, () -> caja.ventas.quitar(ticket, 1));
        assertEquals(antes, entero("SELECT COUNT(*) FROM bitacora"), "No se auditó una copia vieja");
        assertTrue(ticket.vacio());

        caja.ventas.reanudar(ticket, id);
        caja.otraEjecucion().recuperarReanudadas(new Ticket());
        Autorizacion a = caja.autorizar(Operacion.CANCELAR_VENTA);
        assertThrows(VentaService.TomaPerdidaException.class, () -> caja.ventas.cancelar(ticket, a));
        Ticket otro = new Ticket();
        caja.ventas.agregar(otro, caja.leche, PIEZA);
        caja.ventas.cancelar(otro, a); // la autorización no se gastó
    }

    @Test
    void conLaTomaPerdidaNoSeAgreganProductosNiSeSugiereCancelar() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        long id = caja.ventas.pausar(ticket, "");
        caja.ventas.reanudar(ticket, id);
        caja.otraEjecucion().recuperarReanudadas(new Ticket());
        assertThrows(VentaService.TomaPerdidaException.class, () -> caja.ventas.agregar(ticket, caja.queso, 300));
        assertTrue(ticket.vacio(), "Se avisa de inmediato, antes de seguir escaneando");

        caja.ventas.reanudar(ticket, id);
        caja.otraEjecucion().recuperarReanudadas(new Ticket());
        assertThrows(VentaService.TomaPerdidaException.class, () -> caja.ventas.quitar(ticket, 0),
                "Con un solo renglón: aviso de toma perdida, no 'usa F8'");
    }

    @Test
    void siOtraVentanaCobraLaVentaYCierraLaCajaLaPrimeraRecibeElAvisoCorrecto() {
        // Tres ventas reanudadas en esta ventana, cada una en su ticket
        Ticket[] copias = new Ticket[3];
        long[] ids = new long[3];
        for (int i = 0; i < 3; i++) {
            Ticket t = new Ticket();
            caja.ventas.agregar(t, caja.leche, PIEZA);
            ids[i] = caja.ventas.pausar(t, "Venta " + i);
        }
        for (int i = 0; i < 3; i++) {
            copias[i] = new Ticket();
            caja.ventas.reanudar(copias[i], ids[i]);
        }
        // Otra ventana las recupera, las cobra todas y hace el corte
        VentaService otra = caja.otraEjecucion();
        otra.recuperarReanudadas(new Ticket());
        for (long id : ids) {
            Ticket suyo = new Ticket();
            otra.reanudar(suyo, id);
            otra.cobrar(suyo, List.of(efectivo(2_950)));
        }
        caja.cerrarCaja(50_000 + 3 * 2_950);

        // En esta ventana: aviso de toma perdida (no de turno) y la copia se descarta
        assertThrows(VentaService.TomaPerdidaException.class, () -> caja.ventas.agregar(copias[0], caja.queso, 300));
        assertThrows(VentaService.TomaPerdidaException.class, () -> caja.ventas.pausar(copias[1], ""));
        assertThrows(VentaService.TomaPerdidaException.class,
                () -> caja.ventas.cobrar(copias[2], List.of(efectivo(2_950))));
        for (Ticket copia : copias) {
            assertTrue(copia.vacio());
        }
    }

    @Test
    void f3ConCantidadInvalidaYTomaPerdidaAvisaDeLaToma() {
        caja.ventas.agregar(ticket, caja.leche, 2 * PIEZA);
        long id = caja.ventas.pausar(ticket, "");
        caja.ventas.reanudar(ticket, id);
        caja.otraEjecucion().recuperarReanudadas(new Ticket());
        // La toma se revisa antes que la captura: aviso de toma perdida, no de cantidad inválida
        assertThrows(VentaService.TomaPerdidaException.class, () -> caja.ventas.cambiarCantidad(ticket, 0, 1500));
        assertTrue(ticket.vacio());
        assertEquals(1, caja.ventas.pausadas().size(), "La venta sigue guardada en pausa");
    }

    @Test
    void alReanudarSeAvisaQuePreciosCambiaronYQueProductosYaNoSeVenden() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        caja.ventas.agregar(ticket, caja.queso, 500);
        caja.ventas.agregar(ticket, caja.cerveza, PIEZA);
        long id = caja.ventas.pausar(ticket, "Señora del 4");
        long precioLeche = caja.leche.precioCentavos();
        sql("UPDATE productos SET precio_centavos = " + (precioLeche + 150) + " WHERE id = " + caja.leche.id());
        sql("UPDATE productos SET activo = 0 WHERE id = " + caja.queso.id());
        sql("UPDATE productos SET unidad = 'PIEZA' WHERE id = " + caja.cerveza.id()); // ya era PIEZA: no cambia
        VentaService.Reanudacion r = caja.ventas.reanudar(ticket, id);
        assertEquals(List.of(new VentaService.CambioPrecio(caja.leche.nombre(), precioLeche, precioLeche + 150, false)),
                r.preciosCambiados());
        assertEquals(List.of(1), r.noDisponibles(), "El queso (posición 1) ya no se vende");
        // El precio sigue congelado: el ticket conserva el de cuando se agregó
        assertEquals(precioLeche, ticket.renglones().get(0).precioUnitarioCentavos());
        // Quitar lo que no se vende deja cobrar el resto
        caja.ventas.quitar(ticket, 1);
        caja.ventas.cobrar(ticket, List.of(efectivo(100_000)));
    }

    @Test
    void lasPosicionesNoContiguasSeQuitanDeLaUltimaALaPrimeraSinTocarLasDemas() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        caja.ventas.agregar(ticket, caja.queso, 500);
        caja.ventas.agregar(ticket, caja.cerveza, PIEZA);
        long id = caja.ventas.pausar(ticket, "");
        sql("UPDATE productos SET activo = 0 WHERE id IN (" + caja.leche.id() + ", " + caja.cerveza.id() + ")");
        VentaService.Reanudacion r = caja.ventas.reanudar(ticket, id);
        assertEquals(List.of(0, 2), r.noDisponibles());
        assertEquals(r.noDisponibles(), caja.ventas.revisarCatalogo(ticket).noDisponibles(), "Lo mismo antes de cobrar");
        caja.ventas.quitarVarios(ticket, List.of(2, 0)); // en cualquier orden
        assertEquals(List.of(caja.queso.id()), ticket.renglones().stream().map(Renglon::productoId).toList());
        assertEquals(2, entero("SELECT COUNT(*) FROM bitacora WHERE evento = 'LINEA_QUITADA'"), "Las dos bajas");
        assertEquals(List.of(), caja.ventas.revisarCatalogo(ticket).noDisponibles());
    }

    @Test
    void quitarTodosLosRenglonesDeUnaReanudadaSeRechazaSinTocarNada() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        caja.ventas.agregar(ticket, caja.queso, 500);
        long id = caja.ventas.pausar(ticket, "");
        caja.ventas.reanudar(ticket, id);
        assertThrows(ValidacionException.class, () -> caja.ventas.quitarVarios(ticket, List.of(0, 1)));
        assertEquals(2, ticket.renglones().size());
        assertEquals(0, entero("SELECT COUNT(*) FROM bitacora WHERE evento = 'LINEA_QUITADA'"));
    }

    @Test
    void unProductoConOtraUnidadTampocoSePuedeCobrarAlReanudar() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        long id = caja.ventas.pausar(ticket, "");
        sql("UPDATE productos SET unidad = 'KG' WHERE id = " + caja.leche.id());
        VentaService.Reanudacion r = caja.ventas.reanudar(ticket, id);
        assertEquals(List.of(0), r.noDisponibles());
        assertEquals(List.of(), r.preciosCambiados());
    }

    @Test
    void elUltimoProductoDeUnaReanudadaNoSeQuitaSeCancela() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        long id = caja.ventas.pausar(ticket, "");
        caja.ventas.reanudar(ticket, id);
        assertThrows(ValidacionException.class, () -> caja.ventas.quitar(ticket, 0));
        caja.ventas.cancelar(ticket, caja.autorizar(Operacion.CANCELAR_VENTA));
        assertEquals(0, entero("SELECT COUNT(*) FROM ventas"), "La cancelación resolvió el registro");
    }

    @Test
    void pausarOtraVezUnaReanudadaNoLaDuplica() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        long id = caja.ventas.pausar(ticket, "");
        caja.ventas.reanudar(ticket, id);
        caja.ventas.agregar(ticket, caja.queso, 300);
        caja.ventas.pausar(ticket, "Con queso");
        assertEquals(1, caja.ventas.pausadas().size());
        assertEquals(2, caja.ventas.pausadas().get(0).renglones().size());
    }

    // ---------- Corte coherente ----------

    @Test
    void elCorteSeConfirmaContraLoQueVioElCajero() {
        ResumenCorte visto = caja.turnos.resumen();
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        caja.ventas.cobrar(ticket, List.of(efectivo(2_950))); // venta después de abrir el corte

        assertThrows(CorteDesactualizadoException.class,
                () -> caja.turnos.cerrar(visto, 52_950));
        ResumenCorte otroTurno = new ResumenCorte(visto.turnoId() + 1, visto.fondoCentavos(), visto.numeroVentas(),
                visto.totalVendidoCentavos(), visto.efectivoNetoCentavos(), visto.tarjetaCentavos(),
                visto.transferenciaCentavos(), visto.fiadoCentavos(), visto.abonosEfectivoCentavos(),
                visto.abonosOtrosCentavos(), visto.devolucionesCentavos(), visto.entradasCentavos(),
                visto.salidasCentavos(), visto.esperadoCentavos());
        assertThrows(ValidacionException.class, () -> caja.turnos.cerrar(otroTurno, 52_950));
        ResumenCorte actual = caja.turnos.resumen();
        assertEquals(0, caja.turnos.cerrar(actual, 52_950).diferenciaCentavos());
    }

    @Test
    void unaVentaConTarjetaDespuesDeAbrirElCorteTambienLoDetiene() {
        // El efectivo esperado no cambia con una venta con tarjeta, pero el resumen que vio el cajero sí
        ResumenCorte visto = caja.turnos.resumen();
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        caja.ventas.cobrar(ticket, List.of(new Pago(MetodoPago.TARJETA, 2_950, "1234")));
        ResumenCorte actual = caja.turnos.resumen();
        assertEquals(visto.esperadoCentavos(), actual.esperadoCentavos(), "El efectivo esperado es el mismo");
        assertThrows(CorteDesactualizadoException.class, () -> caja.turnos.cerrar(visto, visto.esperadoCentavos()));
        assertEquals(0, caja.turnos.cerrar(actual, actual.esperadoCentavos()).diferenciaCentavos());
    }

    @Test
    void elEfectivoContadoPuedeSerMayorQueElLimiteDelFondo() {
        ResumenCorte r = caja.turnos.resumen();
        assertEquals(20_000_000 - r.esperadoCentavos(),
                caja.turnos.cerrar(r, 20_000_000).diferenciaCentavos());
    }

    @Test
    void laAutorizacionNoSobreviveACerrarYVolverAEntrar() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        Autorizacion a = caja.autorizar(Operacion.CANCELAR_VENTA);
        Sesion.cerrar();
        Sesion.iniciar(caja.ana, null); // la misma cajera, otro inicio de sesión
        assertThrows(ValidacionException.class, () -> caja.ventas.cancelar(ticket, a));
        Sesion.cerrar();
        assertThrows(ValidacionException.class, () -> caja.autorizar(Operacion.CANCELAR_VENTA), "Sin sesión no se emite");
    }

    @Test
    void lasConsultasDeCajaExigenSesion() {
        Sesion.cerrar();
        assertThrows(ValidacionException.class, () -> caja.turnos.abierto());
        assertThrows(ValidacionException.class, () -> caja.ventas.pausadas());
        assertThrows(ValidacionException.class, () -> caja.ventas.ventasDelTurno());
        assertThrows(ValidacionException.class, () -> caja.turnos.resumen());
        assertThrows(ValidacionException.class, () -> caja.devoluciones.buscar(1));
    }

    // ---------- Devoluciones a granel ----------

    @Test
    void elRestoDeUnGranelSePuedeDevolverAunqueValgaCero() {
        Producto sal = caja.producto(null, "Sal a granel", Unidad.KG, 100, 10, false); // $1.00/kg
        caja.ventas.agregar(ticket, sal, 13);                                          // 13 g = $0.01
        long folio = caja.ventas.cobrar(ticket, List.of(efectivo(1))).folio();
        long linea = caja.devoluciones.buscar(folio).lineas().get(0).lineaId();
        long antes = caja.existencia(sal);

        assertEquals(1, caja.devoluciones.devolver(folio, Map.of(linea, 6L), caja.autorizar(Operacion.DEVOLUCION)));
        assertEquals(0, caja.devoluciones.devolver(folio, Map.of(linea, 7L), caja.autorizar(Operacion.DEVOLUCION)));
        assertEquals(antes + 13, caja.existencia(sal), "Toda la mercancía regresó");
        assertEquals(caja.jefe.id(), caja.datos.bitacora.ultimos(1).get(0).autorizoId());
    }

    @Test
    void elReembolsoSeCalculaSinGuardarConElMismoRedondeo() {
        Producto sal = caja.producto(null, "Sal a granel", Unidad.KG, 100, 10, false);
        caja.ventas.agregar(ticket, sal, 13);
        long folio = caja.ventas.cobrar(ticket, List.of(efectivo(1))).folio();
        long linea = caja.devoluciones.buscar(folio).lineas().get(0).lineaId();
        assertEquals(1, caja.devoluciones.calcularReembolso(folio, Map.of(linea, 6L)).totalCentavos());
        assertEquals(0, entero("SELECT COUNT(*) FROM devoluciones"), "No guardó nada");
        assertThrows(ValidacionException.class, () -> caja.devoluciones.calcularReembolso(folio, Map.of(linea, 99L)));
    }

    @Test
    void elReembolsoRevisadoPorElJefeDebeCoincidirAlGuardar() {
        Producto sal = caja.producto(null, "Sal a granel", Unidad.KG, 100, 10, false);
        caja.ventas.agregar(ticket, sal, 13);
        long folio = caja.ventas.cobrar(ticket, List.of(efectivo(1))).folio();
        long linea = caja.devoluciones.buscar(folio).lineas().get(0).lineaId();
        var revisado = caja.devoluciones.calcularReembolso(folio, Map.of(linea, 6L)); // 1 centavo
        // Mientras el jefe revisaba, otra ventana devolvió 6 g: los mismos 6 g ahora reembolsan 0
        caja.devoluciones.devolver(folio, Map.of(linea, 6L), caja.autorizar(Operacion.DEVOLUCION));
        Autorizacion a = caja.autorizar(Operacion.DEVOLUCION);
        assertThrows(DevolucionService.ReembolsoDesactualizadoException.class,
                () -> caja.devoluciones.devolver(folio, Map.of(linea, 6L), revisado, a));
        assertEquals(1, entero("SELECT COUNT(*) FROM devoluciones"), "No guardó la segunda");
        // La autorización no se gastó: sirve con el importe actualizado
        assertEquals(0, caja.devoluciones.devolver(folio, Map.of(linea, 6L),
                caja.devoluciones.calcularReembolso(folio, Map.of(linea, 6L)), a).totalCentavos());
    }

    @Test
    void sinTurnoSeAvisaConUnaExcepcionPropia() {
        Producto galletas = caja.producto("9901", "Galletas", Unidad.PIEZA, 1500, 5, false);
        caja.cerrarCaja(caja.turnos.resumen().esperadoCentavos());
        assertThrows(TurnoService.SinTurnoException.class, () -> caja.ventas.agregar(ticket, galletas, Unidad.MIL));
    }

    @Test
    void cantidadesNulasSeRechazanSinErrorTecnico() {
        Map<Long, Long> conNulo = new java.util.HashMap<>();
        conNulo.put(1L, null);
        assertThrows(ValidacionException.class,
                () -> caja.devoluciones.devolver(1, conNulo, caja.autorizar(Operacion.DEVOLUCION)));
    }

    // ---------- Integridad: transacción, movimientos y restricciones ----------

    @Test
    void siFallaElCobroAMediasNoQuedaNadaGuardado() {
        caja.ventas.agregar(ticket, caja.leche, PIEZA);
        caja.ventas.agregar(ticket, caja.cerveza, PIEZA);
        // Falla al registrar el movimiento de la cerveza, después de guardar la venta y la leche
        sql("CREATE TRIGGER falla BEFORE INSERT ON movimientos_inventario WHEN NEW.producto_id = "
                + caja.cerveza.id() + " AND NEW.tipo = 'VENTA' BEGIN SELECT RAISE(ABORT, 'falla simulada'); END");
        assertThrows(DatosException.class, () -> caja.ventas.cobrar(ticket, List.of(efectivo(10_000))));

        assertEquals(0, entero("SELECT COUNT(*) FROM ventas WHERE estado = 'COBRADA'"));
        assertEquals(20 * PIEZA, caja.existencia(caja.leche), "La leche no se descontó");
        assertFalse(ticket.vacio(), "El ticket se conserva para reintentar");
        sql("DROP TRIGGER falla");
        assertEquals(1, caja.ventas.cobrar(ticket, List.of(efectivo(10_000))).folio(), "El folio no se gastó");
    }

    @Test
    void cadaCambioDeExistenciaDejaSuMovimiento() {
        caja.ventas.agregar(ticket, caja.leche, 2 * PIEZA);
        long folio = caja.ventas.cobrar(ticket, List.of(efectivo(10_000))).folio();
        assertEquals(-2 * PIEZA, entero("SELECT cantidad FROM movimientos_inventario WHERE tipo = 'VENTA' "
                + "AND producto_id = " + caja.leche.id() + " AND referencia = 'Folio " + folio + "'"));
        assertEquals(20 * PIEZA, entero("SELECT cantidad FROM movimientos_inventario WHERE tipo = 'ENTRADA' "
                + "AND producto_id = " + caja.leche.id()));
        assertThrows(IllegalArgumentException.class, () -> caja.productos.insertar(new Producto(0, "1", "X", null,
                null, Unidad.PIEZA, 100, 50, 5 * PIEZA, 0, false, true)), "La existencia inicial va como ENTRADA");
    }

    @Test
    void laBaseImpideDosTurnosAbiertosYFoliosIncoherentes() {
        TurnoDAOSQLite turnos = new TurnoDAOSQLite(caja.datos.bd);
        assertThrows(DatosException.class, () -> turnos.abrir(caja.ana.id(), "2026-12-01 12:00:00", 0));
        assertThrows(DatosException.class, () -> sql("INSERT INTO ventas (turno_id, usuario_id, estado, creada_en) "
                + "VALUES (1, " + caja.ana.id() + ", 'COBRADA', '2026-12-01 12:00:00')"), "COBRADA sin folio");
        assertEquals(Evento.TURNO_ABIERTO, caja.datos.bitacora.ultimos(1).get(0).evento());
    }
}
