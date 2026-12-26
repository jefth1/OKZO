package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.model.Articulo;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Paquete;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.model.Reportes.Periodo;
import com.pos.core.model.Unidad;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Venta por paquete (six, caja, cajetilla) del mismo inventario que la pieza (1.2.0). */
class PaquetesTest {

    @TempDir
    Path carpeta;
    private CajaPrueba caja;
    private final Ticket ticket = new Ticket();
    private Paquete six;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        Sesion.iniciar(caja.jefe, null);
        six = caja.paquetes.guardar(null, new Paquete(0, caja.cerveza.id(), " Six ", 6, 12_000, "7501000000066"));
        Sesion.iniciar(caja.ana, null);
        caja.abrirCaja(50_000);
    }

    @AfterEach
    void cerrar() {
        Sesion.cerrar();
    }

    private static Pago efectivo(long c) {
        return new Pago(MetodoPago.EFECTIVO, c, "");
    }

    @Test
    void elSixSaleDelMismoInventarioQueLaLataYSeDevuelveCompleto() {
        Articulo escaneado = caja.catalogo.porCodigo("7501000000066");
        assertEquals("Cerveza lata 355 ml · Six", escaneado.nombre());
        assertEquals(List.of("Cerveza lata 355 ml"), caja.productos.listar(new FiltroProductos("7501000000066", null, false,
                false)).stream().map(Producto::nombre).toList(), "En Productos, su código encuentra el producto");
        caja.ventas.agregar(ticket, escaneado, Unidad.MIL);
        caja.ventas.agregar(ticket, escaneado, Unidad.MIL);
        caja.ventas.agregar(ticket, caja.catalogo.porCodigo("7501000000028"), Unidad.MIL);
        assertEquals(2, ticket.renglones().size(), "El six y la lata no se combinan; dos six sí");
        assertEquals(2 * 12_000 + 2_200, ticket.totalCentavos());

        long folio = caja.ventas.cobrar(ticket, List.of(efectivo(26_200))).folio();
        assertEquals((48 - 13) * Unidad.MIL, caja.existencia(caja.cerveza));

        var linea = caja.devoluciones.buscar(folio).lineas().get(0);
        assertEquals(6, linea.piezas());
        assertEquals(12_000, caja.devoluciones.devolver(folio, Map.of(linea.lineaId(), Unidad.MIL),
                caja.autorizar(Operacion.DEVOLUCION)));
        assertEquals((48 - 7) * Unidad.MIL, caja.existencia(caja.cerveza));

        // Reportes: 7 latas vendidas en total, con el costo de 7 latas (11.00 cada una)
        Sesion.iniciar(caja.jefe, null);
        LocalDate hoy = LocalDate.of(2026, 12, 1);
        var dinero = caja.reportes.dinero(new Periodo(hoy, hoy, null));
        assertEquals(14_200, dinero.ventasNetasCentavos());
        assertEquals(7 * 1_100, dinero.costoVendidoCentavos());
    }

    @Test
    void seEncuentraPorNombreYNoSeOfreceEnCompras() {
        assertEquals(List.of("Cerveza lata 355 ml", "Cerveza lata 355 ml · Six"),
                caja.catalogo.buscar("cerveza").stream().map(Articulo::nombre).toList());
        assertEquals(List.of("Cerveza lata 355 ml · Six"),
                caja.catalogo.buscar("cerveza six").stream().map(Articulo::nombre).toList());
        assertEquals(1, caja.catalogo.buscar("cerveza", false).size());
    }

    @Test
    void siElPaqueteCambiaElTicketEnPausaLoAvisa() {
        caja.ventas.agregar(ticket, caja.catalogo.porCodigo("7501000000066"), Unidad.MIL);
        caja.ventas.agregar(ticket, caja.leche, Unidad.MIL);
        Sesion.iniciar(caja.jefe, null);
        Paquete caro = caja.paquetes.guardar(six, new Paquete(0, caja.cerveza.id(), "Six", 6, 13_000, "7501000000066"));
        Sesion.iniciar(caja.ana, null);
        var revision = caja.ventas.revisarCatalogo(ticket);
        assertEquals(13_000, revision.preciosCambiados().get(0).ahoraCentavos());

        Sesion.iniciar(caja.jefe, null);
        caja.paquetes.guardar(caro, new Paquete(0, caja.cerveza.id(), "Doce", 12, 24_000, "7501000000066"));
        Sesion.iniciar(caja.ana, null);
        assertEquals(List.of(0), caja.ventas.revisarCatalogo(ticket).noDisponibles(), "Ya no son 6 piezas");
        assertThrows(ValidacionException.class, () -> caja.ventas.cobrar(ticket, List.of(efectivo(20_000))));

        // Quitado mientras la venta estaba en pausa: vuelve con sus piezas y se avisa
        Ticket otro = new Ticket();
        caja.ventas.agregar(otro, caja.catalogo.porCodigo("7501000000066"), Unidad.MIL);
        caja.ventas.pausar(otro, "Doña Mary");
        Sesion.iniciar(caja.jefe, null);
        caja.paquetes.quitar(caja.paquetes.de(caja.cerveza.id()).get(0));
        Sesion.iniciar(caja.ana, null);
        long id = caja.ventas.pausadas().get(0).id();
        assertEquals(List.of(0), caja.ventas.reanudar(otro, id).noDisponibles());
        assertNull(otro.renglones().get(0).paqueteId());
        assertEquals(12, otro.renglones().get(0).piezas());
        assertThrows(ValidacionException.class, () -> caja.ventas.cobrar(otro, List.of(efectivo(24_000))));
    }

    @Test
    void unCodigoEsDeUnSoloArticuloYSoloLoCambiaQuienPuedeCambiarPrecios() {
        assertThrows(ValidacionException.class, () -> caja.paquetes.guardar(null,
                new Paquete(0, caja.cerveza.id(), "Caja", 24, 45_000, null)), "Ana no cambia precios");
        caja.datos.permisosConcedidos.guardar(caja.ana.id(), EnumSet.of(Permiso.VER_INVENTARIO, Permiso.PRECIOS_Y_COSTOS));
        Sesion.iniciar(caja.ana, null);
        caja.paquetes.guardar(null, new Paquete(0, caja.cerveza.id(), "Caja", 24, 45_000, null));

        Sesion.iniciar(caja.jefe, null);
        var repetido = assertThrows(ValidacionException.class, () -> caja.paquetes.guardar(null,
                new Paquete(0, caja.cerveza.id(), "Doce", 12, 23_000, caja.leche.codigoBarras())));
        assertTrue(repetido.getMessage().contains("Leche entera"), repetido.getMessage());
        var delPaquete = assertThrows(ValidacionException.class, () -> caja.productosJefe.crear(new DatosProducto(
                "7501000000066", "Otra cosa", null, null, Unidad.PIEZA, 1_000, 0, 0, false), 0));
        assertTrue(delPaquete.getMessage().contains("Six"), delPaquete.getMessage());
        assertThrows(ValidacionException.class, () -> caja.paquetes.guardar(null,
                new Paquete(0, caja.cerveza.id(), "six", 6, 11_000, null)), "Ya hay un six");
        assertThrows(ValidacionException.class, () -> caja.paquetes.guardar(null,
                new Paquete(0, caja.queso.id(), "Caja", 6, 11_000, null)), "Por kilo no lleva paquetes");
        Producto p = caja.productosJefe.buscar(caja.cerveza.id());
        assertThrows(ValidacionException.class, () -> caja.productosJefe.editar(p.id(),
                new DatosProducto(p.codigoBarras(), p.nombre(), null, null, Unidad.PIEZA, p.precioCentavos(), p.costoCentavos(), 0, true),
                new DatosProducto(p.codigoBarras(), p.nombre(), null, null, Unidad.KG, 1_000, 0, 0, true)), "Tiene paquetes");
    }

    @Test
    void lasCajasSeCapturanComoCajasPorPiezas() {
        assertEquals(72 * Unidad.MIL, Unidad.PIEZA.leer("3x24"));
        assertEquals(72 * Unidad.MIL, Unidad.PIEZA.leer(" 3 X 24 "));
        assertThrows(IllegalArgumentException.class, () -> Unidad.KG.leer("3x24"));
    }
}
