package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.dao.ReglaAlcoholDAO;
import com.pos.core.dao.ReglaAlcoholDAO.Horario;
import com.pos.core.model.Contacto;
import com.pos.core.model.Evento;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.session.Sesion;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Usuarios, directorios y configuración de la tienda (Módulo 3, sección D). */
class JefeAdministracionTest {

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

    private Evento ultimoEvento() {
        return caja.datos.bitacora.ultimos(1).get(0).evento();
    }

    // ---------- Usuarios ----------

    @Test
    void elJefeCambiaElPinDeUnCajeroYSeLimpiaSuBloqueo() {
        for (int i = 0; i < 5; i++) {
            assertThrows(ValidacionException.class, () -> caja.auth.autenticar(caja.ana.id(), "0000"));
        }
        assertThrows(ValidacionException.class, () -> caja.auth.autenticar(caja.ana.id(), "4821"), "Bloqueada");
        usuarios().cambiarPin(caja.ana.id(), "1357");
        assertEquals(Evento.CAMBIO_SECRETO, ultimoEvento());
        assertEquals(caja.ana.id(), caja.auth.autenticar(caja.ana.id(), "1357").id(), "PIN nuevo y sin bloqueo");
        assertThrows(ValidacionException.class, () -> usuarios().cambiarPin(caja.jefe.id(), "1234"), "El jefe no usa PIN");
        assertThrows(ValidacionException.class, () -> usuarios().cambiarPin(caja.ana.id(), "12a4"));
    }

    @Test
    void elJefeCambiaUnaContrasenaDeJefe() {
        usuarios().cambiarContrasena(caja.jefe.id(), "jamaica2027", "jamaica2027");
        assertEquals(caja.jefe.id(), caja.auth.autenticar(caja.jefe.id(), "jamaica2027").id());
        assertThrows(ValidacionException.class, () -> usuarios().cambiarContrasena(caja.jefe.id(), "corta", "corta"));
        assertThrows(ValidacionException.class,
                () -> usuarios().cambiarContrasena(caja.ana.id(), "jamaica2027", "jamaica2027"), "Ana usa PIN");
    }

    @Test
    void nadieDejaLaTiendaSinJefeNiSeDesactivaASiMismo() {
        assertThrows(ValidacionException.class, () -> usuarios().cambiarActivo(caja.jefe.id(), false), "A sí mismo");
        int otro = usuarios().crearJefe("Doña Rosa", "tamarindo26", "tamarindo26");
        // Con otro jefe activo, Don Beto (desde la sesión de Rosa) sí puede desactivarse… pero no al último
        Sesion.iniciar(new Usuario(otro, "Doña Rosa", com.pos.core.model.Rol.ADMINISTRADOR, true), null);
        usuarios().cambiarActivo(caja.jefe.id(), false);
        assertEquals(Evento.USUARIO_DESACTIVADO, ultimoEvento());
        assertThrows(ValidacionException.class, () -> usuarios().cambiarActivo(otro, false));
        usuarios().cambiarActivo(caja.jefe.id(), true);
        assertTrue(usuarios().listarTodos().stream().allMatch(Usuario::activo));
    }

    @Test
    void unCajeroDesactivadoNoEntraYYaNoPuedeVender() {
        usuarios().cambiarActivo(caja.ana.id(), false);
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.auth.autenticar(caja.ana.id(), "4821"));
        assertEquals("Este usuario no está disponible.", e.getMessage());
        assertFalse(caja.datos.usuarios.listarActivos().stream().anyMatch(u -> u.id() == caja.ana.id()), "Fuera del login");
        // Si ya tenía la sesión abierta, su siguiente operación se rechaza (los permisos se releen)
        Sesion.iniciar(caja.ana, null);
        assertThrows(ValidacionException.class, () -> caja.abrirCaja(50_000));
    }

    @Test
    void losNombresDeUsuarioNoSeRepitenNiConAcentosEnMayuscula() {
        usuarios().crearCajero("Ángel Ruiz", "2468");
        assertThrows(ValidacionException.class, () -> usuarios().crearCajero("ÁNGEL RUIZ", "1357"));
    }

    @Test
    void unCajeroNoAdministraUsuariosNiLaTienda() {
        Sesion.iniciar(caja.ana, null);
        assertThrows(ValidacionException.class, () -> usuarios().listarTodos());
        assertThrows(ValidacionException.class, () -> usuarios().cambiarPin(caja.ana.id(), "1111"));
        assertThrows(ValidacionException.class, () -> caja.clientes.crear("Doña Lupe", "", ""));
        assertThrows(ValidacionException.class, () -> caja.tienda.cambiarNombre("Mi tienda"));
        assertThrows(ValidacionException.class, () -> caja.tienda.agregarLeySeca(LocalDate.of(2026, 12, 20), ""));
    }

    @Test
    void reactivarNoReviveUnaSesionAbiertaAntesDeLaBaja() {
        int rosa = usuarios().crearJefe("Doña Rosa", "tamarindo26", "tamarindo26");
        Usuario rosaUsuario = caja.datos.usuarios.buscarPorId(rosa).orElseThrow();
        int versionAlEntrar = caja.datos.usuarios.versionSesion(rosa);
        // Don Beto la desactiva y la reactiva
        usuarios().cambiarActivo(rosa, false);
        usuarios().cambiarActivo(rosa, true);
        // La sesión que Rosa abrió ANTES ya no vale; una nueva, sí
        Sesion.iniciar(rosaUsuario, null, versionAlEntrar);
        ValidacionException e = assertThrows(ValidacionException.class, () -> usuarios().listarTodos());
        assertTrue(e.getMessage().contains("Vuelve a iniciar sesión"), e.getMessage());
        Sesion.iniciar(rosaUsuario, null, caja.datos.usuarios.versionSesion(rosa));
        assertFalse(usuarios().listarTodos().isEmpty());
    }

    @Test
    void laVersionDeSesionSeLeeConLaCredencialYUnaBajaPosteriorLaInvalida() {
        int rosa = usuarios().crearJefe("Doña Rosa", "tamarindo26", "tamarindo26");
        AuthService.Acceso acceso = caja.auth.entrar(rosa, "tamarindo26");
        // Entre autenticar y abrir la sesión, Don Beto la desactiva y la reactiva
        usuarios().cambiarActivo(rosa, false);
        usuarios().cambiarActivo(rosa, true);
        Sesion.iniciar(acceso.usuario(), null, acceso.versionSesion());
        assertThrows(ValidacionException.class, () -> usuarios().listarTodos(), "La sesión nació vieja: no vale");
    }

    @Test
    void elJefeCambiaElPinDeUnCajeroDesactivadoAntesDeReactivarlo() {
        usuarios().cambiarActivo(caja.ana.id(), false);
        usuarios().cambiarPin(caja.ana.id(), "7319");
        usuarios().cambiarActivo(caja.ana.id(), true);
        assertThrows(ValidacionException.class, () -> caja.auth.autenticar(caja.ana.id(), "4821"), "El PIN viejo ya no entra");
        assertEquals(caja.ana.id(), caja.auth.autenticar(caja.ana.id(), "7319").id());
    }

    @Test
    void unCajeroDesactivadoConVentaEnPantallaLaPausaAlSalir() {
        Sesion.iniciar(caja.ana, null);
        caja.abrirCaja(50_000);
        Ticket ticket = new Ticket();
        caja.ventas.agregar(ticket, caja.leche, Unidad.MIL);
        Sesion.iniciar(caja.jefe, null);
        usuarios().cambiarActivo(caja.ana.id(), false);
        Sesion.iniciar(caja.ana, null);
        assertTrue(caja.ventas.pausarAlSalir(ticket), "La venta se conserva aunque la cuenta ya no esté activa");
        assertTrue(ticket.vacio());
        Sesion.iniciar(caja.jefe, null);
        usuarios().cambiarActivo(caja.ana.id(), true);
        Sesion.iniciar(caja.ana, null);
        assertEquals(1, caja.ventas.pausadas().size(), "El siguiente cajero la encuentra en pausa");
    }

    // ---------- Directorios ----------

    @Test
    void elDirectorioValidaYNoRepiteNombres() {
        Contacto lupe = caja.clientes.crear("  Doña   Lupe ", "833 123 4567", "Vecina de enfrente");
        assertEquals("Doña Lupe", lupe.nombre());
        assertThrows(ValidacionException.class, () -> caja.clientes.crear("DOÑA LUPE", "", ""));
        assertThrows(ValidacionException.class, () -> caja.clientes.crear("Don Toño", "833-abc", ""));
        assertThrows(ValidacionException.class, () -> caja.clientes.crear(" ", "", ""));
        Contacto editado = caja.clientes.editar(lupe.id(), lupe, "Doña Lupe Hernández", "833 123 4567", "");
        assertEquals("Doña Lupe Hernández", editado.nombre());
        caja.clientes.cambiarActivo(lupe.id(), false);
        assertTrue(caja.clientes.listar(false).isEmpty());
        ValidacionException duplicado = assertThrows(ValidacionException.class,
                () -> caja.clientes.crear("Doña Lupe Hernández", "", ""));
        assertTrue(duplicado.getMessage().contains("reactívalo"), duplicado.getMessage());
    }

    @Test
    void editarUnContactoQueOtraVentanaCambioNoPisaSuCorreccion() {
        Contacto lupe = caja.clientes.crear("Doña Lupe", "833 111 1111", "");
        caja.clientes.editar(lupe.id(), lupe, "Doña Lupe", "833 222 2222", ""); // otra ventana corrige el teléfono
        DirectorioService.ContactoDesactualizadoException e = assertThrows(DirectorioService.ContactoDesactualizadoException.class,
                () -> caja.clientes.editar(lupe.id(), lupe, "Doña Lupe", "833 111 1111", "Paga los viernes"));
        assertEquals("833 222 2222", e.vigente().telefono());
        assertTrue(e.getMessage().contains("el teléfono"), e.getMessage());
        assertEquals("833 222 2222", caja.clientes.listar(false).get(0).telefono(), "No se pisó");
    }

    @Test
    void unProveedorDadoDeAltaAquiSeOfreceEnProductosYEntradas() {
        Contacto golfo = caja.proveedoresJefe.crear("Distribuidora del Golfo", "833 000 0000", "");
        assertTrue(caja.productosJefe.proveedores().stream().anyMatch(p -> p.id() == golfo.id()));
        caja.proveedoresJefe.cambiarActivo(golfo.id(), false);
        assertFalse(caja.inventario.proveedores().stream().anyMatch(p -> p.id() == golfo.id()), "Desactivado ya no");
        assertThrows(ValidacionException.class, () -> caja.inventario.entrada(caja.leche.id(), Unidad.PIEZA,
                Unidad.MIL, null, golfo.id(), ""));
    }

    // ---------- Configuración de la tienda ----------

    @Test
    void elNombreDeLaTiendaCambiaYQuedaEnLaBitacora() {
        assertEquals("OKZO Centro", caja.tienda.cambiarNombre("  OKZO   Centro "));
        assertEquals("OKZO Centro", caja.tienda.nombre());
        assertEquals(Evento.CAMBIO_CONFIGURACION, ultimoEvento());
        assertThrows(ValidacionException.class, () -> caja.tienda.cambiarNombre(""));
    }

    @Test
    void elHorarioDeAlcoholQueGuardaElJefeLoAplicaCaja() {
        ReglaAlcoholService regla = new ReglaAlcoholService(new com.pos.core.dao.ReglaAlcoholDAOSQLite(caja.datos.bd),
                caja.reloj);
        LocalDateTime nueveDeLaNoche = LocalDateTime.of(2026, 12, 1, 21, 0);
        regla.validar(true, "Cerveza", nueveDeLaNoche); // 10:00–22:00 por omisión
        Horario nuevo = caja.tienda.guardarHorarioAlcohol(caja.tienda.horarioAlcohol(), LocalTime.of(11, 0), LocalTime.of(20, 0));
        assertEquals(LocalTime.of(20, 0), nuevo.fin());
        assertThrows(ValidacionException.class, () -> regla.validar(true, "Cerveza", nueveDeLaNoche));
        assertThrows(ValidacionException.class,
                () -> caja.tienda.guardarHorarioAlcohol(caja.tienda.horarioAlcohol(), LocalTime.of(10, 0), LocalTime.of(10, 0)), "Iguales");
        // Cruzando la medianoche
        caja.tienda.guardarHorarioAlcohol(caja.tienda.horarioAlcohol(), LocalTime.of(18, 0), LocalTime.of(2, 0));
        regla.validar(true, "Cerveza", LocalDateTime.of(2026, 12, 1, 23, 30));
    }

    @Test
    void sinConfirmarElHorarioCajaVendeTodoMenosAlcoholHastaQueElJefeLoGuarda() {
        // Como una tienda que actualizó desde la 1.0.0
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate("UPDATE regla_alcohol SET confirmada = 0"));
        assertFalse(caja.tienda.horarioAlcoholConfirmado());
        Sesion.iniciar(caja.ana, null);
        com.pos.core.service.Ticket ticket = new com.pos.core.service.Ticket();
        caja.turnos.abrir(50_000);
        caja.ventas.agregar(ticket, caja.leche, com.pos.core.model.Unidad.MIL); // a mediodía, dentro del horario
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> caja.ventas.agregar(ticket, caja.cerveza, com.pos.core.model.Unidad.MIL));
        assertTrue(e.getMessage().contains("falta que el jefe confirme el horario de alcohol"), e.getMessage());
        Sesion.cerrar();
        // El jefe guarda el mismo horario: eso lo confirma, y queda en la bitácora
        Sesion.iniciar(caja.jefe, null);
        Horario visto = caja.tienda.horarioAlcohol();
        caja.tienda.guardarHorarioAlcohol(visto, visto.inicio(), visto.fin());
        assertTrue(caja.tienda.horarioAlcoholConfirmado());
        assertTrue(caja.datos.bitacora.ultimos(5).stream()
                .anyMatch(r -> r.detalle().startsWith("Horario de alcohol confirmado")));
        Sesion.cerrar();
        Sesion.iniciar(caja.ana, null);
        caja.ventas.agregar(ticket, caja.cerveza, com.pos.core.model.Unidad.MIL);
        assertEquals(2, ticket.renglones().size());
    }

    @Test
    void guardarElHorarioDesdeUnaPantallaViejaNoPisaElCambioDeOtroJefe() {
        Horario visto = caja.tienda.horarioAlcohol(); // 10:00–22:00
        caja.tienda.guardarHorarioAlcohol(visto, LocalTime.of(10, 0), LocalTime.of(20, 0)); // otro jefe adelanta el cierre
        TiendaService.HorarioDesactualizadoException e = assertThrows(TiendaService.HorarioDesactualizadoException.class,
                () -> caja.tienda.guardarHorarioAlcohol(visto, LocalTime.of(11, 0), LocalTime.of(22, 0)));
        assertEquals(LocalTime.of(20, 0), e.vigente().fin());
        assertEquals(LocalTime.of(20, 0), caja.tienda.horarioAlcohol().fin(), "Se conservó el cierre a las 20:00");
    }

    @Test
    void dosHorasQueSoloDifierenEnSegundosSonIguales() {
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.tienda.guardarHorarioAlcohol(
                caja.tienda.horarioAlcohol(), LocalTime.of(10, 0, 10), LocalTime.of(10, 0, 50)));
        assertTrue(e.getMessage().contains("iguales"), e.getMessage());
    }

    @Test
    void losDiasDeLeySecaSeAgreganYQuitanSinFechasPasadas() {
        LocalDate hoy = LocalDate.of(2026, 12, 1); // reloj de la prueba
        caja.tienda.agregarLeySeca(hoy.plusDays(5), "Elecciones");
        caja.tienda.agregarLeySeca(hoy, "");
        assertEquals(2, caja.tienda.diasLeySeca().size());
        assertThrows(ValidacionException.class, () -> caja.tienda.agregarLeySeca(hoy.minusDays(1), ""));
        ReglaAlcoholService regla = new ReglaAlcoholService(new com.pos.core.dao.ReglaAlcoholDAOSQLite(caja.datos.bd),
                caja.reloj);
        ValidacionException ley = assertThrows(ValidacionException.class,
                () -> regla.validar(true, "Cerveza", LocalDateTime.of(2026, 12, 6, 12, 0)));
        assertTrue(ley.getMessage().contains("Elecciones"), ley.getMessage());
        ReglaAlcoholDAO.DiaLeySeca visto = caja.tienda.diasLeySeca().stream()
                .filter(d -> d.fecha().equals(hoy.plusDays(5))).findFirst().orElseThrow();
        // Otro jefe le cambia el motivo mientras aquí se confirma: no se quita lo que nadie confirmó
        caja.tienda.agregarLeySeca(hoy.plusDays(5), "Elecciones federales");
        ValidacionException cambio = assertThrows(ValidacionException.class, () -> caja.tienda.quitarLeySeca(visto));
        assertTrue(cambio.getMessage().contains("Elecciones federales"), cambio.getMessage());
        ReglaAlcoholDAO.DiaLeySeca vigente = caja.tienda.diasLeySeca().stream()
                .filter(d -> d.fecha().equals(hoy.plusDays(5))).findFirst().orElseThrow();
        // Otro jefe lo quita y lo vuelve a registrar con el MISMO motivo: la confirmación vieja ya no vale
        caja.tienda.quitarLeySeca(vigente);
        caja.tienda.agregarLeySeca(hoy.plusDays(5), "Elecciones federales");
        ValidacionException recreado = assertThrows(ValidacionException.class, () -> caja.tienda.quitarLeySeca(vigente));
        assertTrue(recreado.getMessage().contains("volvió a registrar"), recreado.getMessage());
        ReglaAlcoholDAO.DiaLeySeca nuevo = caja.tienda.diasLeySeca().stream()
                .filter(d -> d.fecha().equals(hoy.plusDays(5))).findFirst().orElseThrow();
        // Una copia vieja de la app (sin la columna revision) cambia el motivo: la base renueva la revisión sola
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate(
                "UPDATE dias_ley_seca SET motivo = 'Cambio desde otra copia' WHERE fecha = '" + hoy.plusDays(5) + "'"));
        assertThrows(ValidacionException.class, () -> caja.tienda.quitarLeySeca(nuevo));
        ReglaAlcoholDAO.DiaLeySeca ultimo = caja.tienda.diasLeySeca().stream()
                .filter(d -> d.fecha().equals(hoy.plusDays(5))).findFirst().orElseThrow();
        assertTrue(!ultimo.revision().equals(nuevo.revision()), "La revisión cambió aunque quien escribió no la tocó");
        caja.tienda.quitarLeySeca(ultimo);
        regla.validar(true, "Cerveza", LocalDateTime.of(2026, 12, 6, 12, 0));
        ValidacionException yaNo = assertThrows(ValidacionException.class, () -> caja.tienda.quitarLeySeca(ultimo), "Ya no estaba");
        assertTrue(yaNo.getMessage().contains("ya lo quitó"), yaNo.getMessage());
    }

    @Test
    void cambiarElPinCierraLaSesionAbiertaDelCajero() {
        Usuario anaUsuario = caja.datos.usuarios.buscarPorId(caja.ana.id()).orElseThrow();
        int versionAlEntrar = caja.datos.usuarios.versionSesion(caja.ana.id());
        usuarios().cambiarPin(caja.ana.id(), "1357");
        Sesion.iniciar(anaUsuario, null, versionAlEntrar);
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.abrirCaja(50_000));
        assertTrue(e.getMessage().contains("Vuelve a iniciar sesión"), e.getMessage());
        // Con el PIN nuevo entra y trabaja
        AuthService.Acceso acceso = caja.auth.entrar(caja.ana.id(), "1357");
        Sesion.iniciar(acceso.usuario(), null, acceso.versionSesion());
        caja.abrirCaja(50_000);
    }

    @Test
    void cambiarSuPropiaContrasenaCierraLaSesionDelJefe() {
        int versionAlEntrar = caja.datos.usuarios.versionSesion(caja.jefe.id());
        Sesion.iniciar(caja.jefe, null, versionAlEntrar);
        usuarios().cambiarContrasena(caja.jefe.id(), "jamaica2027", "jamaica2027");
        assertThrows(ValidacionException.class, () -> usuarios().listarTodos(), "Su sesión ya no vale");
        AuthService.Acceso acceso = caja.auth.entrar(caja.jefe.id(), "jamaica2027");
        Sesion.iniciar(acceso.usuario(), null, acceso.versionSesion());
        assertFalse(usuarios().listarTodos().isEmpty());
    }

    @Test
    void unCambioDeContrasenaEsperaALaPublicacionEnCursoYDespuesYaNoSePublica() throws Exception {
        java.time.Duration plazo = Permisos.esperaRevocacion;
        Permisos.esperaRevocacion = java.time.Duration.ofSeconds(30); // la espera de la prueba nunca vence antes
        try {
            esperaYDespuesYaNoSePublica();
        } finally {
            Permisos.esperaRevocacion = plazo;
        }
    }

    private void esperaYDespuesYaNoSePublica() throws Exception {
        int version = caja.datos.usuarios.versionSesion(caja.jefe.id());
        Sesion.iniciar(caja.jefe, null, version);
        java.util.concurrent.atomic.AtomicReference<Throwable> error = new java.util.concurrent.atomic.AtomicReference<>();
        Thread revocacion = new Thread(() -> {
            try {
                usuarios().cambiarContrasena(caja.jefe.id(), "jamaica2027", "jamaica2027");
            } catch (Throwable t) {
                error.set(t);
            }
        });
        boolean publicado = caja.datos.permisos.siElJefeSigueVigente(() -> {
            // Mientras se publica, la revocación no se confirma: queda formada esperando el candado
            revocacion.start();
            esperarHasta(() -> Permisos.esperandoCandado(revocacion), "La revocación llega al candado y espera");
            assertEquals(version, caja.datos.usuarios.versionSesion(caja.jefe.id()), "Aún no se confirmó");
        });
        assertTrue(publicado);
        revocacion.join(10_000);
        assertFalse(revocacion.isAlive());
        assertEquals(null, error.get());
        // Confirmada la revocación, la siguiente publicación de esa sesión ya no pasa
        assertFalse(caja.datos.permisos.siElJefeSigueVigente(() -> {
            throw new AssertionError("No debe publicarse");
        }));
    }

    @Test
    void siLaPublicacionNoTerminaATiempoElCambioDeAccesoSeRechazaSinCambiarNada() throws Exception {
        java.time.Duration antes = Permisos.esperaRevocacion;
        Permisos.esperaRevocacion = java.time.Duration.ofMillis(200);
        try {
            int version = caja.datos.usuarios.versionSesion(caja.ana.id());
            boolean publicado = caja.datos.permisos.siElJefeSigueVigente(() -> {
                // Desde otro hilo (como la interfaz) mientras esta publicación sigue en curso
                java.util.concurrent.atomic.AtomicReference<Throwable> r = new java.util.concurrent.atomic.AtomicReference<>();
                Thread t = new Thread(() -> {
                    try {
                        usuarios().cambiarPin(caja.ana.id(), "1357");
                    } catch (Throwable e) {
                        r.set(e);
                    }
                });
                t.start();
                try {
                    t.join(5_000);
                } catch (InterruptedException e) {
                    throw new java.io.InterruptedIOException();
                }
                assertTrue(r.get() instanceof ValidacionException, String.valueOf(r.get()));
                assertTrue(r.get().getMessage().contains("no se cambió nada"), r.get().getMessage());
            });
            assertTrue(publicado, "La publicación sí corrió (la sesión es de un jefe vigente)");
            assertEquals(version, caja.datos.usuarios.versionSesion(caja.ana.id()), "No se cambió nada");
            assertEquals(caja.ana.id(), caja.auth.autenticar(caja.ana.id(), "4821").id(), "El PIN sigue igual");
        } finally {
            Permisos.esperaRevocacion = antes;
        }
    }

    /** Espera (hasta 5 s) a que se cumpla la condición. */
    static void esperarHasta(java.util.function.BooleanSupplier condicion, String que) {
        long limite = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
        while (!condicion.getAsBoolean()) {
            if (System.nanoTime() > limite) {
                throw new AssertionError("No pasó a tiempo: " + que);
            }
            Thread.onSpinWait();
        }
    }

    @Test
    void unaSesionRevocadaNoGastaIntentosDeAutorizacionDelJefe() {
        Usuario anaUsuario = caja.datos.usuarios.buscarPorId(caja.ana.id()).orElseThrow();
        Sesion.iniciar(anaUsuario, null, caja.datos.usuarios.versionSesion(caja.ana.id()));
        // Don Beto la desactiva y la reactiva: la sesión abierta de Ana ya no vale
        Sesion.iniciar(caja.jefe, null);
        usuarios().cambiarActivo(caja.ana.id(), false);
        usuarios().cambiarActivo(caja.ana.id(), true);
        Sesion.iniciar(anaUsuario, null, 0);
        for (int i = 0; i < 6; i++) {
            assertThrows(ValidacionException.class,
                    () -> caja.auth.autorizarJefe("equivocada", AuthService.Autorizacion.Operacion.CANCELAR_VENTA));
        }
        // Ningún intento contó: el jefe no quedó bloqueado
        Sesion.cerrar();
        assertEquals(caja.jefe.id(), caja.auth.autenticar(caja.jefe.id(), "tortillas2026").id());
    }
}
