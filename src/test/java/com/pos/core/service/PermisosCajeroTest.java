package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.model.Evento;
import com.pos.core.model.Permiso;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** G3a: el jefe elige con casillas qué puede hacer cada cajero; el servicio lo exige en cada operación. */
class PermisosCajeroTest {

    @TempDir
    Path carpeta;

    private CajaPrueba caja;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        Sesion.iniciar(caja.jefe, null);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    private UsuarioService usuarios() {
        return caja.datos.usuarioService;
    }

    private Set<Permiso> de(int id) {
        return caja.datos.permisosConcedidos.de(id);
    }

    @Test
    void unCajeroNuevoRecibeLosPermisosPorOmision() {
        int id = usuarios().crearCajero("Beto", "2468");
        assertEquals(EnumSet.of(Permiso.VER_INVENTARIO, Permiso.REGISTRAR_ENTRADAS, Permiso.PROVEEDORES, Permiso.MOVER_DINERO,
                Permiso.FIADO, Permiso.PRECIO_LIBRE), de(id));
        assertEquals(Permiso.porOmision(), usuarios().permisosDeCajeros().get(id));
    }

    @Test
    void elJefeCambiaLosPermisosYQuitarUnoValeAlInstante() {
        int id = caja.ana.id();
        usuarios().cambiarPermisos(id, Set.of(), EnumSet.of(Permiso.VER_INVENTARIO, Permiso.AJUSTAR_EXISTENCIAS));
        assertEquals(Evento.CAMBIO_PERMISOS, caja.datos.bitacora.ultimos(1).get(0).evento());
        assertEquals("Permisos de Ana López: Ver productos e inventario, Ajustar existencias",
                caja.datos.bitacora.ultimos(1).get(0).detalle());

        Sesion.cerrar();
        Sesion.iniciar(caja.ana, null);
        assertEquals(caja.ana.id(), caja.datos.permisos.exigir(Permiso.AJUSTAR_EXISTENCIAS).id());
        assertEquals(EnumSet.of(Permiso.VER_INVENTARIO, Permiso.AJUSTAR_EXISTENCIAS), caja.datos.permisos.deLaSesion());
        ValidacionException sin = assertThrows(ValidacionException.class,
                () -> caja.datos.permisos.exigir(Permiso.PRECIOS_Y_COSTOS));
        assertEquals("No tienes permiso para cambiar precios y costos. Pídeselo al jefe.", sin.getMessage());

        // El jefe se lo quita con la sesión de Ana abierta: su siguiente acción ya no pasa
        caja.datos.permisosConcedidos.guardar(id, EnumSet.of(Permiso.VER_INVENTARIO));
        assertThrows(ValidacionException.class, () -> caja.datos.permisos.exigir(Permiso.AJUSTAR_EXISTENCIAS));
    }

    @Test
    void elJefeLoPuedeTodoSinFilas() {
        assertEquals(EnumSet.allOf(Permiso.class), caja.datos.permisos.deLaSesion());
        assertEquals(caja.jefe.id(), caja.datos.permisos.exigir(Permiso.PRECIOS_Y_COSTOS).id());
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> usuarios().cambiarPermisos(caja.jefe.id(), Set.of(), Set.of()));
        assertTrue(e.getMessage().contains("es jefe"), e.getMessage());
    }

    @Test
    void loQueDependeDeVerNoSeConcedeSinVer() {
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> usuarios().cambiarPermisos(caja.ana.id(), Set.of(), EnumSet.of(Permiso.REGISTRAR_ENTRADAS)));
        assertEquals("«Registrar entradas» necesita «Ver productos e inventario»: marca también esa casilla.",
                e.getMessage());
        assertEquals(Set.of(), de(caja.ana.id()), "No se guardó nada");
        // Proveedores no depende de ver el inventario
        usuarios().cambiarPermisos(caja.ana.id(), Set.of(), EnumSet.of(Permiso.PROVEEDORES));
        assertEquals(EnumSet.of(Permiso.PROVEEDORES), de(caja.ana.id()));
    }

    @Test
    void siOtroJefeLosCambioNoSeGuardaYSeDevuelvenLosActuales() {
        int id = caja.ana.id();
        caja.datos.permisosConcedidos.guardar(id, EnumSet.of(Permiso.PROVEEDORES)); // otro jefe, mientras tanto
        UsuarioService.PermisosCambiados e = assertThrows(UsuarioService.PermisosCambiados.class,
                () -> usuarios().cambiarPermisos(id, Set.of(), EnumSet.of(Permiso.VER_INVENTARIO)));
        assertEquals(EnumSet.of(Permiso.PROVEEDORES), e.actuales());
        assertEquals(EnumSet.of(Permiso.PROVEEDORES), de(id), "No se guardó lo que se editó sobre lo viejo");
    }

    @Test
    void unCajeroNoCambiaPermisosNiLosVe() {
        Sesion.cerrar();
        Sesion.iniciar(caja.ana, null);
        assertThrows(ValidacionException.class,
                () -> usuarios().cambiarPermisos(caja.ana.id(), Set.of(), EnumSet.allOf(Permiso.class)));
        assertThrows(ValidacionException.class, () -> usuarios().permisosDeCajeros());
        assertEquals(Set.of(), de(caja.ana.id()));
    }

    @Test
    void sinSesionNoHayPermisos() {
        Sesion.cerrar();
        assertEquals(Set.of(), caja.datos.permisos.deLaSesion());
        assertThrows(ValidacionException.class, () -> caja.datos.permisos.exigir(Permiso.VER_INVENTARIO));
    }
}
