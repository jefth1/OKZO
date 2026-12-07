package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Evento;
import com.pos.core.model.Inventario.MotivoAjuste;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** G3b: con los permisos que le da el jefe, el cajero ve, registra entradas, ajusta y agrega proveedores. */
class CajeroCuidaProductosTest {

    @TempDir
    Path carpeta;

    private CajaPrueba caja;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    /** Ana entra con esos permisos (el jefe se los dio antes). */
    private void anaCon(Permiso... permisos) {
        caja.datos.permisosConcedidos.guardar(caja.ana.id(),
                permisos.length == 0 ? EnumSet.noneOf(Permiso.class) : EnumSet.of(permisos[0], permisos));
        Sesion.iniciar(caja.ana, null);
    }

    private Producto lecheParaAna() {
        return caja.productosJefe.listar(new FiltroProductos("Leche", null, false, false)).get(0);
    }

    @Test
    void sinVerNoVeProductosNiInventario() {
        anaCon(Permiso.PROVEEDORES);
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.productosJefe.listar(null));
        assertEquals("No tienes permiso para ver productos e inventario. Pídeselo al jefe.", e.getMessage());
        assertThrows(ValidacionException.class, () -> caja.inventario.historial(null, 10, null));
        assertThrows(ValidacionException.class, () -> caja.inventario.stockBajo());
    }

    @Test
    void conVerVeProductosEHistorialSinCostos() {
        anaCon(Permiso.VER_INVENTARIO);
        Producto leche = lecheParaAna();
        assertEquals(0, leche.costoCentavos(), "Sin «Cambiar precios y costos» no ve el costo");
        assertEquals(caja.leche.precioCentavos(), leche.precioCentavos(), "El precio sí lo ve");
        assertEquals(0, caja.productosJefe.buscar(caja.leche.id()).costoCentavos());
        Sesion.cerrar();
        Sesion.iniciar(caja.jefe, null);
        caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, 6 * Unidad.MIL, 1500L, null, "Factura 12");
        Sesion.cerrar();
        Sesion.iniciar(caja.ana, null);
        Movimiento ultimo = caja.inventario.historial(caja.leche.id(), 1, null).get(0);
        assertNull(ultimo.costoUnitario(), "El costo de la entrada tampoco se ve en el historial");
        // Con «Cambiar precios y costos» sí los ve
        Sesion.cerrar();
        anaCon(Permiso.VER_INVENTARIO, Permiso.PRECIOS_Y_COSTOS);
        assertEquals(1500, lecheParaAna().costoCentavos());
        assertEquals(1500L, caja.inventario.historial(caja.leche.id(), 1, null).get(0).costoUnitario());
    }

    @Test
    void unaEntradaDelCajeroGuardaElCostoEnElMovimientoPeroNoEnElCatalogo() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.REGISTRAR_ENTRADAS);
        long costoAntes = caja.leche.costoCentavos();
        caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, 12 * Unidad.MIL, 1600L, null, "");
        Producto guardada = caja.productos.buscarPorId(caja.leche.id()).orElseThrow();
        assertEquals(costoAntes, guardada.costoCentavos(), "El costo del catálogo lo cambia el jefe");
        assertEquals(caja.leche.existencia() + 12 * Unidad.MIL, guardada.existencia());
        Movimiento m = caja.productos.movimientos(caja.leche.id(), 1, null).get(0);
        assertEquals(1600L, m.costoUnitario(), "El costo de la factura queda en la entrada");
        assertEquals("Ana López", m.usuario());
        assertTrue(caja.datos.bitacora.ultimos(5).stream().noneMatch(r -> r.evento() == Evento.CAMBIO_COSTO));
        // Con «Cambiar precios y costos», la entrada sí actualiza el catálogo
        Sesion.cerrar();
        anaCon(Permiso.VER_INVENTARIO, Permiso.REGISTRAR_ENTRADAS, Permiso.PRECIOS_Y_COSTOS);
        caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, Unidad.MIL, 1700L, null, "");
        assertEquals(1700, caja.productos.buscarPorId(caja.leche.id()).orElseThrow().costoCentavos());
    }

    @Test
    void sinRegistrarEntradasNoRegistraNiVeLosProveedoresDeLaEntrada() {
        anaCon(Permiso.VER_INVENTARIO);
        assertThrows(ValidacionException.class,
                () -> caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA, Unidad.MIL, null, null, ""));
        assertThrows(ValidacionException.class, () -> caja.inventario.proveedores());
    }

    @Test
    void elAjusteDelegadoNoPideContrasenaYQuedaConSuNombreYMotivo() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.AJUSTAR_EXISTENCIAS);
        caja.inventario.ajustar(caja.leche.id(), Unidad.PIEZA, MotivoAjuste.MERMA, 2 * Unidad.MIL, null, "Se rompieron");
        var registro = caja.datos.bitacora.ultimos(1).get(0);
        assertEquals(Evento.AJUSTE_INVENTARIO, registro.evento());
        assertEquals(Integer.valueOf(caja.ana.id()), registro.usuarioId());
        assertTrue(registro.detalle().contains("Merma: Se rompieron"), registro.detalle());
        Sesion.cerrar();
        anaCon(Permiso.VER_INVENTARIO);
        assertThrows(ValidacionException.class, () -> caja.inventario.ajustar(caja.leche.id(), Unidad.PIEZA,
                MotivoAjuste.MERMA, Unidad.MIL, null, ""));
    }

    @Test
    void siCambioLaUnidadElAvisoNoTraeElCosto() {
        anaCon(Permiso.VER_INVENTARIO, Permiso.REGISTRAR_ENTRADAS);
        InventarioService.InventarioDesactualizadoException e = assertThrows(
                InventarioService.InventarioDesactualizadoException.class,
                () -> caja.inventario.entrada(caja.leche.id(), Unidad.KG, Unidad.MIL, null, null, ""));
        assertEquals(0, e.producto().costoCentavos(), "El diálogo se pone al día sin el costo");
    }

    @Test
    void conProveedoresVeLosActivosYAgregaPeroNoEditaNiDesactiva() {
        Sesion.iniciar(caja.jefe, null);
        var activo = caja.proveedoresJefe.crear("Lala", "", "");
        var inactivo = caja.proveedoresJefe.crear("Bimbo", "", "");
        caja.proveedoresJefe.cambiarActivo(inactivo.id(), false);
        Sesion.cerrar();
        anaCon(Permiso.PROVEEDORES);
        List<String> vistos = caja.proveedoresJefe.listar(true).stream().map(c -> c.nombre()).toList();
        assertEquals(List.of("Lala"), vistos, "Un cajero ve solo los activos");
        assertEquals("Sabritas", caja.proveedoresJefe.crear("Sabritas", "833 000 0000", "").nombre());
        assertThrows(ValidacionException.class,
                () -> caja.proveedoresJefe.editar(activo.id(), activo, "Lala SA", "", ""));
        assertThrows(ValidacionException.class, () -> caja.proveedoresJefe.cambiarActivo(activo.id(), false));
        assertThrows(ValidacionException.class, () -> caja.clientes.listar(false), "Los clientes son del jefe");
        // Repetir el nombre de uno desactivado: no se le dice que existe desactivado ni que lo reactive (no puede)
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> caja.proveedoresJefe.crear("Bimbo", "", ""));
        assertEquals("Ya hay un proveedor con ese nombre. Si no lo ves en la lista, pide al jefe que lo revise.",
                e.getMessage());
    }

    @Test
    void cambiarPermisosConservaLosDeUnaVersionMasNueva() {
        // Un permiso que esta versión no conoce (lo guardó una versión más nueva) no se borra al cambiar los conocidos
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate("INSERT INTO permisos_usuario (usuario_id, permiso) "
                + "VALUES (" + caja.ana.id() + ", 'DEL_FUTURO')"));
        caja.datos.permisosConcedidos.guardar(caja.ana.id(), EnumSet.of(Permiso.VER_INVENTARIO));
        int futuros = caja.datos.bd.usar(c -> {
            try (var rs = c.createStatement().executeQuery("SELECT COUNT(*) FROM permisos_usuario WHERE usuario_id = "
                    + caja.ana.id() + " AND permiso = 'DEL_FUTURO'")) {
                return rs.getInt(1);
            }
        });
        assertEquals(1, futuros);
        assertEquals(EnumSet.of(Permiso.VER_INVENTARIO), caja.datos.permisosConcedidos.de(caja.ana.id()));
    }

    @Test
    void elAvisoDeRevisarPermisosEsDelJefeYSeQuitaAlRevisarlo() {
        caja.datos.tienda.guardarNombre("OKZO");
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate("UPDATE tienda SET revisar_permisos = 1"));
        anaCon(Permiso.VER_INVENTARIO);
        assertThrows(ValidacionException.class, () -> caja.tienda.hayQueRevisarPermisos());
        assertThrows(ValidacionException.class, () -> caja.tienda.permisosRevisados());
        Sesion.cerrar();
        Sesion.iniciar(caja.jefe, null);
        assertTrue(caja.tienda.hayQueRevisarPermisos());
        caja.tienda.permisosRevisados();
        assertEquals(false, caja.tienda.hayQueRevisarPermisos());
    }
}
