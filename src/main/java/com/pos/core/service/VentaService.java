package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.PaqueteDAO;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.dao.ProductoDAO.TipoMovimiento;
import com.pos.core.dao.VentaDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Articulo;
import com.pos.core.model.Caja.EstadoCobro;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.Renglon;
import com.pos.core.model.Caja.ResumenVenta;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Caja.VentaCobrada;
import com.pos.core.model.Caja.VentaPausada;
import com.pos.core.model.Evento;
import com.pos.core.model.Paquete;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Operación de venta en la caja: agregar productos, cambiar cantidades, pausar, reanudar,
 * cancelar y cobrar. Toda operación (también las consultas) exige sesión activa y turno abierto.
 */
public class VentaService {

    public static final int MAX_NOTA = 60;
    public static final int MAX_REFERENCIA = 30;
    /** Nota que se imprime al final del ticket (F4 al cobrar). */
    public static final int MAX_NOTA_TICKET = 120;
    /**
     * Límite de un pago: el total máximo del ticket más $10,000.00 de margen para el cambio
     * (así el efectivo exacto de cualquier ticket válido cabe en un solo pago).
     */
    public static final long MAX_PAGO_CENTAVOS = Ticket.MAX_TOTAL_CENTAVOS + 1_000_000;


    private final ConexionBD bd;
    private final ProductoDAO productos;
    private final VentaDAO ventas;
    private final TurnoService turnos;
    private final ReglaAlcoholService alcohol;
    private final PaqueteDAO paquetes;
    private final FiadoService fiado;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public VentaService(ConexionBD bd, ProductoDAO productos, PaqueteDAO paquetes, VentaDAO ventas, TurnoService turnos,
                        FiadoService fiado, ReglaAlcoholService alcohol, Permisos permisos, BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.productos = productos;
        this.paquetes = paquetes;
        this.fiado = fiado;
        this.ventas = ventas;
        this.turnos = turnos;
        this.alcohol = alcohol;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    /**
     * Agrega un producto, o un paquete de él, al ticket. Por pieza: {@code cantidad} = piezas (o paquetes) × 1000. A
     * granel: gramos. El producto se relee del catálogo: si lo desactivaron, lo reclasificaron como alcohol o le
     * cambiaron el precio desde la búsqueda, manda lo vigente.
     *
     * @return índice del renglón agregado o actualizado (para resaltarlo en pantalla)
     */
    public int agregar(Ticket ticket, Articulo articulo, long cantidad) {
        permisos.exigirUsuario();
        Producto producto = articulo.producto();
        // Toma y turno en UNA transacción, la toma primero: una copia que otra ventana ya recuperó
        // (aunque además cobró y cerró la caja) se descarta con su aviso, sin intervalos
        record Listo(Turno turno, Articulo vigente) {
        }
        Listo listo = conTomaVigente(ticket, () -> bd.enTransaccion(c -> {
            exigirTomaVigente(ticket);
            Turno turno = turnos.exigirAbierto();
            Producto vigente = productoALaVenta(producto.id(), producto.nombre());
            // La cantidad se capturó con la unidad que tenía el producto al escanearlo o buscarlo
            exigirMismaUnidad(vigente, producto.unidad(), producto.nombre(), "vuelve a escanearlo");
            alcohol.validar(vigente.esAlcohol(), vigente.nombre());
            Paquete paquete = articulo.paquete() == null ? null : paqueteALaVenta(articulo.paqueteId(), vigente.id(),
                    articulo.piezas(), articulo.nombre(), "vuelve a escanearlo");
            return new Listo(turno, new Articulo(vigente, paquete));
        }));
        vincularAlTurno(ticket, listo.turno());
        Producto vigente = listo.vigente().producto();
        // Si ese producto ya va a precio de mayoreo, las piezas que se escanean después también
        Long mayoreo = articulo.paquete() != null || vigente.esGranel() ? null : vigente.mayoreoVigente();
        int conMayoreo = mayoreo == null ? -1 : ticket.renglonDe(vigente.id(), mayoreo);
        if (conMayoreo >= 0) {
            Ticket.validarCantidad(vigente.unidad(), cantidad);
            ticket.cambiarCantidad(conMayoreo, ticket.renglon(conMayoreo).cantidad() + cantidad);
            return conMayoreo;
        }
        return ticket.agregar(listo.vigente(), cantidad);
    }

    /** El producto tal cual (la pieza o el kilo). */
    public int agregar(Ticket ticket, Producto producto, long cantidad) {
        return agregar(ticket, Articulo.de(producto), cantidad);
    }

    /**
     * Artículo común (Ctrl+P): algo que no está en el catálogo, con el nombre y el precio que escribe el cajero. No
     * mueve inventario. Va siempre en su propio renglón.
     *
     * @param nombre   qué es; vacío = «Artículo común»
     * @param cantidad en milésimas de pieza
     */
    public int agregarComun(Ticket ticket, String nombre, long cantidad, long precioCentavos) {
        String limpio = nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ");
        if (limpio.length() > ProductoService.MAX_NOMBRE) {
            throw new ValidacionException("La descripción puede tener hasta " + ProductoService.MAX_NOMBRE + " letras.");
        }
        if (precioCentavos <= 0 || precioCentavos > ProductoService.MAX_PRECIO_CENTAVOS) {
            throw new ValidacionException("Escribe el precio: mayor a $0.00 y hasta "
                    + Dinero.formato(ProductoService.MAX_PRECIO_CENTAVOS) + ".");
        }
        Ticket.validarCantidad(Unidad.PIEZA, cantidad);
        record Listo(Turno turno, long productoId) {
        }
        Listo listo = conTomaVigente(ticket, () -> bd.enTransaccion(c -> {
            permisos.exigir(Permiso.PRECIO_LIBRE);
            exigirTomaVigente(ticket);
            return new Listo(turnos.exigirAbierto(), productos.articuloComun());
        }));
        vincularAlTurno(ticket, listo.turno());
        return ticket.agregar(new Renglon(listo.productoId(), limpio.isEmpty() ? "Artículo común" : limpio, Unidad.PIEZA,
                false, cantidad, precioCentavos, null, 1));
    }

    /**
     * Mayoreo (F11): pone al renglón el precio de mayoreo que el jefe le dio al producto o, si ya lo tiene, le regresa
     * el normal.
     *
     * @return true si quedó con el precio de mayoreo
     */
    public boolean alternarMayoreo(Ticket ticket, int indice) {
        verificarToma(ticket);
        Renglon r = ticket.renglon(indice);
        if (r.dePaquete()) {
            throw new ValidacionException("«" + r.nombre() + "» ya tiene su propio precio por paquete.");
        }
        record Cambio(long precio, boolean mayoreo) {
        }
        Cambio cambio = conTomaVigente(ticket, () -> bd.enTransaccion(c -> {
            Usuario u = permisos.exigir(Permiso.PRECIO_LIBRE);
            exigirTomaVigente(ticket);
            vincularAlTurno(ticket, turnos.exigirAbierto());
            if (productos.esComun(r.productoId())) {
                throw new ValidacionException("«" + r.nombre() + "» no está en el catálogo: su precio es el que escribiste.");
            }
            Producto vigente = productoALaVenta(r.productoId(), r.nombre());
            Long mayoreo = vigente.mayoreoVigente();
            if (mayoreo == null && r.precioUnitarioCentavos() == vigente.precioCentavos()) {
                throw new ValidacionException(vigente.mayoreoCentavos() == null
                        ? "«" + r.nombre() + "» no tiene precio de mayoreo. Se pone en Productos (F3), al editarlo."
                        : "El precio de mayoreo de «" + r.nombre() + "» (" + Dinero.formato(vigente.mayoreoCentavos())
                                + ") ya no es menor que el normal: corrígelo en Productos (F3), al editarlo.");
            }
            boolean aplicar = mayoreo != null && r.precioUnitarioCentavos() != mayoreo;
            long precio = aplicar ? mayoreo : vigente.precioCentavos();
            bitacora.registrar(u.id(), Evento.PRECIO_MAYOREO, r.nombre() + " (" + r.unidad().formato(r.cantidad()) + "): "
                    + Dinero.formato(r.precioUnitarioCentavos()) + " → " + Dinero.formato(precio));
            return new Cambio(precio, aplicar);
        }));
        ticket.cambiarPrecio(indice, cambio.precio());
        return cambio.mayoreo();
    }

    /**
     * Lo que Caja muestra junto a cada renglón además de lo que se cobra.
     *
     * @param codigo     vacío si no tiene
     * @param existencia texto con lo que queda del producto, vacío si no lleva existencia o el cajero no la puede ver
     */
    public record DatosRenglon(String codigo, String existencia) {
    }

    /** Código y existencia de cada renglón del ticket, en su orden. */
    public List<DatosRenglon> datosDe(Ticket ticket) {
        List<Renglon> renglones = List.copyOf(ticket.renglones());
        if (renglones.isEmpty()) {
            return List.of();
        }
        return bd.enLectura(c -> {
            boolean ve = permisos.puede(permisos.exigirUsuario(), Permiso.VER_INVENTARIO);
            List<DatosRenglon> datos = new ArrayList<>();
            for (Renglon r : renglones) {
                Producto p = productos.esComun(r.productoId()) ? null : productos.buscarPorId(r.productoId()).orElse(null);
                String codigo = p == null ? null : r.dePaquete()
                        ? paqueteDe(r).map(Paquete::codigoBarras).orElse(null) : p.codigoBarras();
                datos.add(new DatosRenglon(codigo == null ? "" : codigo,
                        p == null || !ve ? "" : p.unidad().formato(p.existencia())));
            }
            return datos;
        });
    }

    /** Cambia la cantidad de un renglón. Reducirla queda en la bitácora antes de aplicarse. */
    public void cambiarCantidad(Ticket ticket, int indice, long cantidad) {
        Usuario usuario = permisos.exigirUsuario();
        verificarToma(ticket); // primero: no se pide corregir un renglón de una venta que ya no es de esta ventana
        Renglon antes = ticket.renglon(indice);
        // Se valida el renglón completo ANTES de registrar nada: la bitácora nunca dice algo que no pasó
        Ticket.validarCantidad(antes.unidad(), cantidad);
        Ticket.validarImporte(antes.unidad(), antes.precioUnitarioCentavos(), cantidad);
        boolean reduce = cantidad < antes.cantidad();
        // Toma, turno, alcohol y bitácora en UNA transacción (la toma primero, sin intervalos);
        // el ticket en memoria cambia solo después de confirmar
        conTomaVigente(ticket, () -> bd.enTransaccion(c -> {
            exigirTomaVigente(ticket);
            vincularAlTurno(ticket, turnos.exigirAbierto());
            if (cantidad > antes.cantidad()) {
                Producto vigente = productoALaVenta(antes.productoId(), antes.nombre());
                exigirMismaUnidad(vigente, antes.unidad(), antes.nombre(), "quítalo del ticket y vuelve a agregarlo");
                exigirPaqueteVigente(antes);
                alcohol.validar(vigente.esAlcohol() || antes.esAlcohol(), antes.nombre());
            }
            if (reduce) {
                bitacora.registrar(usuario.id(), Evento.LINEA_QUITADA, antes.nombre() + ": de "
                        + antes.unidad().formato(antes.cantidad()) + " a " + antes.unidad().formato(cantidad));
            }
            return null;
        }));
        ticket.cambiarCantidad(indice, cantidad);
    }

    /**
     * Quita un renglón del ticket (Supr). Se registra en la bitácora antes de quitarlo. El último
     * renglón de una venta reanudada no se quita: descartarla es una cancelación (con jefe).
     */
    public void quitar(Ticket ticket, int indice) {
        Usuario usuario = permisos.exigirUsuario();
        verificarToma(ticket); // antes de sugerir «Eliminar»: la venta podría ya no ser de esta ventana
        Renglon r = ticket.renglon(indice);
        if (ticket.ventaReanudadaId() != null && ticket.renglones().size() == 1) {
            throw new ValidacionException("Es el último producto de esta venta: para descartarla usa «Eliminar».");
        }
        conTomaVigente(ticket, () -> bd.enTransaccion(c -> {
            exigirTomaVigente(ticket);
            bitacora.registrar(usuario.id(), Evento.LINEA_QUITADA, r.nombre() + " ("
                    + r.unidad().formato(r.cantidad()) + ", " + Dinero.formato(r.importeCentavos()) + ")");
            return null;
        }));
        ticket.quitar(indice);
    }

    /**
     * Pausa la venta en curso (F6): se guarda con una nota opcional y el ticket queda vacío.
     * Si venía de una venta reanudada, la reemplaza en la misma transacción.
     *
     * @return id de la venta pausada
     */
    public long pausar(Ticket ticket, String nota) {
        return pausar(ticket, nota, false);
    }

    private long pausar(Ticket ticket, String nota, boolean alSalir) {
        if (ticket.vacio()) {
            throw new ValidacionException("No hay productos para pausar.");
        }
        verificarToma(ticket);
        String limpia = nota == null ? "" : nota.trim();
        if (limpia.length() > MAX_NOTA) {
            throw new ValidacionException("La nota no puede pasar de " + MAX_NOTA + " caracteres.");
        }
        long id = conTomaVigente(ticket, () -> bd.enTransaccion(c -> {
            Usuario usuario = alSalir ? permisos.usuarioParaSalir() : permisos.exigirUsuario();
            exigirTomaVigente(ticket); // dentro de la transacción y antes que el turno: sin intervalo
            Turno turno = alSalir ? turnoDelTicket(ticket, turnos.exigirAbiertoParaSalir()) : turnoDelTicket(ticket);
            resolverReanudada(ticket);
            return ventas.guardarPausada(turno.id(), usuario.id(), limpia, Fechas.marca(reloj),
                    ticket.totalCentavos(), ticket.renglones());
        }));
        ticket.limpiar();
        return id;
    }

    /** Ventas en pausa del turno abierto. */
    public List<VentaPausada> pausadas() {
        permisos.exigirUsuario();
        return ventas.pausadas(turnos.exigirAbierto().id());
    }

    /** Un producto del ticket reanudado cuyo precio del catálogo cambió desde que se agregó. */
    public record CambioPrecio(String nombre, long antesCentavos, long ahoraCentavos, boolean granel) {
    }

    /**
     * Lo que cambió en el catálogo mientras la venta estuvo en pausa. El precio sigue congelado al agregar (el ticket
     * conserva el de entonces); esto solo lo avisa. Los renglones no disponibles (producto borrado, desactivado o con
     * otra unidad) no se pueden cobrar.
     *
     * @param preciosCambiados productos activos cuyo precio de catálogo ya es otro
     * @param noDisponibles    posiciones en el ticket de los renglones que ya no se pueden cobrar (de menor a mayor)
     */
    public record Reanudacion(List<CambioPrecio> preciosCambiados, List<Integer> noDisponibles) {
    }

    /**
     * Reanuda una venta pausada (F5). La venta no se borra: pasa a REANUDADA y se resuelve al
     * cobrarla, pausarla otra vez o cancelarla; si la app se cierra antes, no se pierde.
     *
     * @return qué cambió en el catálogo desde la pausa (leído en la misma transacción)
     */
    public Reanudacion reanudar(Ticket ticket, long ventaId) {
        if (!ticket.vacio()) {
            throw new ValidacionException("Pausa la venta actual antes de reanudar otra.");
        }
        record Tomada(VentaPausada venta, long turnoId, Reanudacion revision) {
        }
        String toma = UUID.randomUUID().toString();
        Tomada tomada = bd.enTransaccion(c -> {
            permisos.exigirUsuario();
            Turno turno = turnos.exigirAbierto();
            VentaPausada v = ventas.pausada(ventaId, turno.id())
                    .orElseThrow(() -> new ValidacionException("Esa venta ya no está en pausa."));
            if (!ventas.marcarReanudada(ventaId, toma)) {
                throw new ValidacionException("Esa venta ya no está en pausa.");
            }
            return new Tomada(v, turno.id(), revisarCatalogo(v.renglones()));
        });
        ticket.cargar(tomada.venta().renglones(), tomada.turnoId(), ventaId, toma, tomada.venta().nota());
        return tomada.revision();
    }

    /**
     * Revisa el ticket en pantalla contra el catálogo vigente antes de abrir el cobro: así Caja ofrece quitar lo que ya
     * no se vende en lugar de dejar capturar pagos que {@link #cobrar} rechazaría. No guarda nada.
     */
    public Reanudacion revisarCatalogo(Ticket ticket) {
        permisos.exigirUsuario();
        List<Renglon> renglones = List.copyOf(ticket.renglones());
        // Una sola conexión y una foto coherente del catálogo para todos los renglones
        return bd.enLectura(c -> revisarCatalogo(renglones));
    }

    /**
     * Quita varios renglones con una sola confirmación (los que ya no se venden): todas las bajas se registran en la
     * bitácora en una sola transacción y el ticket cambia solo si se guardó, así nunca queda a medias.
     *
     * @param indices posiciones en el ticket (en cualquier orden)
     */
    public void quitarVarios(Ticket ticket, List<Integer> indices) {
        Usuario usuario = permisos.exigirUsuario();
        verificarToma(ticket);
        List<Integer> orden = indices.stream().distinct().sorted().toList();
        if (orden.isEmpty()) {
            return;
        }
        List<Renglon> quitados = orden.stream().map(ticket::renglon).toList(); // valida cada posición
        if (ticket.ventaReanudadaId() != null && orden.size() >= ticket.renglones().size()) {
            throw new ValidacionException("Son todos los productos de esta venta: para descartarla usa «Eliminar».");
        }
        conTomaVigente(ticket, () -> bd.enTransaccion(c -> {
            exigirTomaVigente(ticket);
            for (Renglon r : quitados) {
                bitacora.registrar(usuario.id(), Evento.LINEA_QUITADA, r.nombre() + " ("
                        + r.unidad().formato(r.cantidad()) + ", " + Dinero.formato(r.importeCentavos()) + ")");
            }
            return null;
        }));
        // De la última posición a la primera: quitar una no mueve las que faltan
        for (int k = orden.size() - 1; k >= 0; k--) {
            ticket.quitar(orden.get(k));
        }
    }

    /** Compara cada renglón con el producto vigente (las mismas condiciones que exige {@link #cobrar}). */
    private Reanudacion revisarCatalogo(List<Renglon> renglones) {
        List<CambioPrecio> cambios = new ArrayList<>();
        List<Integer> noDisponibles = new ArrayList<>();
        for (int i = 0; i < renglones.size(); i++) {
            Renglon r = renglones.get(i);
            Producto vigente = productos.buscarPorId(r.productoId()).orElse(null);
            Paquete paquete = r.dePaquete() ? paqueteDe(r).orElse(null) : null;
            if (vigente == null || !vigente.aLaVenta() || vigente.unidad() != r.unidad()
                    || (r.dePaquete() && paquete == null)) {
                noDisponibles.add(i);
                continue;
            }
            long precio = paquete == null ? vigente.precioCentavos() : paquete.precioCentavos();
            if (precio != r.precioUnitarioCentavos() && !conSuPrecio(r, vigente)) {
                cambios.add(new CambioPrecio(r.nombre(), r.precioUnitarioCentavos(), precio, r.unidad() == Unidad.KG));
            }
        }
        return new Reanudacion(List.copyOf(cambios), List.copyOf(noDisponibles));
    }

    /** ¿Su precio no es el del catálogo a propósito? (Artículo común, o el de mayoreo vigente.) */
    private boolean conSuPrecio(Renglon r, Producto vigente) {
        if (r.dePaquete()) {
            return false;
        }
        Long mayoreo = vigente.mayoreoVigente();
        return mayoreo != null && mayoreo == r.precioUnitarioCentavos() || productos.esComun(r.productoId());
    }

    /**
     * Al entrar a Caja: las ventas que quedaron REANUDADA sin resolverse (cierre inesperado, sesión
     * cerrada con la venta en pantalla, otra ventana) vuelven a la lista de pausadas. Nunca libera la
     * del ticket que está en pantalla. Si otra ventana tenía una en pantalla, esa ventana pierde su
     * toma y lo verá con un aviso; la venta no se pierde.
     *
     * @param enPantalla ticket actual de esta pantalla (puede estar vacío)
     * @return cuántas se recuperaron
     */
    public int recuperarReanudadas(Ticket enPantalla) {
        permisos.exigirUsuario();
        return turnos.abierto()
                .map(t -> bd.enTransaccion(c -> ventas.liberarReanudadas(t.id(), enPantalla.toma())))
                .orElse(0);
    }

    /**
     * Al salir de Caja (cerrar sesión, cambiar de pantalla): si hay una venta en curso, se pausa
     * para que el siguiente cajero la encuentre en Cambiar (F5) y no bloquee el corte.
     *
     * @return true si se pausó algo
     */
    public boolean pausarAlSalir(Ticket ticket) {
        if (ticket.vacio()) {
            return false;
        }
        // Se conserva la nota de origen ("Señora del 5") para que el siguiente cajero la reconozca. Vale aunque
        // el jefe acabe de desactivar la cuenta: la venta no se pierde y Caja no se queda sin salida.
        pausar(ticket, ticket.nota().isBlank() ? "Pausada al salir" : ticket.nota(), true);
        return true;
    }

    /** Cancela la venta en curso («Eliminar»). Exige la autorización del jefe y queda en la bitácora. */
    public void cancelar(Ticket ticket, Autorizacion autorizacion) {
        if (ticket.vacio()) {
            throw new ValidacionException("No hay venta que cancelar.");
        }
        verificarToma(ticket);
        conTomaVigente(ticket, () -> bd.enTransaccion(c -> {
            Usuario usuario = permisos.exigirUsuario();
            exigirTomaVigente(ticket);
            permisos.exigirJefeActivo(autorizacion);
            resolverReanudada(ticket); // antes de gastar la autorización: si la toma se perdió, no se gasta
            Usuario jefe = autorizacion.consumir(Operacion.CANCELAR_VENTA, reloj.instant());
            bitacora.registrar(usuario.id(), jefe.id(), Evento.VENTA_CANCELADA, "Venta en curso de "
                    + Dinero.formato(ticket.totalCentavos()) + " (" + ticket.renglones().size() + " renglones)"
                    + autorizacion.notaBitacora());
            return null;
        }));
        ticket.limpiar();
    }

    /** Cancela una venta en pausa. Exige la autorización del jefe y queda en la bitácora. */
    public void cancelarPausada(long ventaId, Autorizacion autorizacion) {
        bd.enTransaccion(c -> {
            Usuario usuario = permisos.exigirUsuario();
            Turno turno = turnos.exigirAbierto();
            VentaPausada v = ventas.pausada(ventaId, turno.id())
                    .orElseThrow(() -> new ValidacionException("Esa venta ya no está en pausa."));
            permisos.exigirJefeActivo(autorizacion);
            Usuario jefe = autorizacion.consumir(Operacion.CANCELAR_PAUSADA, reloj.instant());
            ventas.eliminarPausada(ventaId);
            bitacora.registrar(usuario.id(), jefe.id(), Evento.VENTA_CANCELADA, "Venta en pausa de "
                    + Dinero.formato(v.totalCentavos()) + " («" + v.nota() + "»)" + autorizacion.notaBitacora());
            return null;
        });
    }

    /**
     * Cobra el ticket (F12) con uno o varios pagos, en el orden en que se agregaron.
     *
     * <ul>
     *   <li>Tarjeta y transferencia no pueden pasar del saldo restante en ese momento (no dan cambio).</li>
     *   <li>El efectivo puede pasar: la diferencia es el cambio.</li>
     *   <li>Lo fiado queda en la cuenta de un cliente autorizado por el jefe; si pasa de su límite, el jefe autoriza.</li>
     *   <li>Un ticket de $0.00 se cierra sin pagos.</li>
     *   <li>Se revisa otra vez el catálogo (producto activo, clasificación de alcohol) y la regla de alcohol.</li>
     * </ul>
     * Venta, renglones, pagos, folio, existencias y la venta reanudada de origen se resuelven en una
     * sola transacción.
     *
     * @param clienteId    a quién se le fía, o null si no hay un pago fiado
     * @param sobreLimite  autorización del jefe para pasar del límite del cliente, o null
     * @throws FiadoService.LimiteFiadoException si pasa del límite y no hay autorización (no se guardó nada)
     */
    public VentaCobrada cobrar(Ticket ticket, List<Pago> pagos, Long clienteId, Autorizacion sobreLimite) {
        return cobrar(ticket, pagos, clienteId, sobreLimite, "");
    }

    /** @param nota lo que se imprime al final del ticket (a dónde se lleva, un recado…), o vacío */
    public VentaCobrada cobrar(Ticket ticket, List<Pago> pagos, Long clienteId, Autorizacion sobreLimite, String nota) {
        String notaLimpia = nota == null ? "" : nota.trim().replaceAll("\\s+", " ");
        if (notaLimpia.length() > MAX_NOTA_TICKET) {
            throw new ValidacionException("La nota del ticket puede tener hasta " + MAX_NOTA_TICKET + " letras.");
        }
        if (ticket.vacio()) {
            throw new ValidacionException("No hay productos para cobrar.");
        }
        verificarToma(ticket); // antes que el turno: si otra ventana ya la cobró y cerró caja, se avisa eso
        long total = ticket.totalCentavos();
        // Una sola lista de pagos, ya revisada, para validar y para guardar
        List<Pago> lista = normalizarPagos(pagos);
        long cambio = calcularCambio(total, lista);
        long fiando = lista.stream().filter(p -> p.metodo() == MetodoPago.FIADO).mapToLong(Pago::montoCentavos).sum();
        if (fiando > 0 && clienteId == null) {
            throw new ValidacionException("Elige a qué cliente se le fía.");
        }
        List<Renglon> renglones = List.copyOf(ticket.renglones());

        VentaCobrada cobrada = conTomaVigente(ticket, () -> bd.enTransaccion(c -> {
            Usuario usuario = permisos.exigirUsuario();
            exigirTomaVigente(ticket); // dentro de la transacción y antes que el turno: sin intervalo
            Turno turno = turnoDelTicket(ticket);
            // Una sola lectura del reloj: con ella se valida el alcohol de toda la venta y se fecha
            LocalDateTime ahora = LocalDateTime.now(reloj);
            for (Renglon r : renglones) {
                Producto vigente = productos.buscarPorId(r.productoId())
                        .orElseThrow(() -> new ValidacionException(r.nombre() + " ya no existe: quítalo del ticket."));
                if (!vigente.aLaVenta()) {
                    throw new ValidacionException(r.nombre() + " ya no está a la venta: quítalo del ticket.");
                }
                // Si el jefe le cambió la unidad, la cantidad del renglón se descontaría en otra unidad
                exigirMismaUnidad(vigente, r.unidad(), r.nombre(), "quítalo del ticket y vuelve a agregarlo");
                exigirPaqueteVigente(r);
                alcohol.validar(vigente.esAlcohol() || r.esAlcohol(), r.nombre(), ahora);
            }
            FiadoService.Fiar fiar = fiando == 0 ? null : fiado.exigirQueSePueda(usuario, clienteId, fiando, sobreLimite);
            String fecha = Fechas.marca(ahora);
            long folio = ventas.siguienteFolio();
            long id = ventas.guardarCobrada(folio, turno.id(), usuario.id(), fecha, total, cambio, renglones, lista);
            if (!notaLimpia.isEmpty()) {
                ventas.anotar(id, notaLimpia);
            }
            resolverReanudada(ticket);
            for (Renglon r : renglones) {
                productos.moverExistencia(r.productoId(), -r.delInventario(), TipoMovimiento.VENTA, "Folio " + folio,
                        usuario.id(), fecha);
            }
            if (fiar != null) {
                fiado.cargar(fiar, id, folio, turno.id(), fecha);
            }
            return new VentaCobrada(id, folio, total, cambio, fecha);
        }));
        ticket.limpiar();
        return cobrada;
    }

    /** Cobra sin fiar. */
    public VentaCobrada cobrar(Ticket ticket, List<Pago> pagos) {
        return cobrar(ticket, pagos, null, null);
    }

    /** Ventas cobradas del turno abierto (la más reciente primero). */
    public List<ResumenVenta> ventasDelTurno() {
        permisos.exigirUsuario();
        return ventas.cobradasDelTurno(turnos.exigirAbierto().id());
    }

    /**
     * Estado del cobro con los pagos agregados hasta ahora, <b>sin guardar nada</b>: valida cada pago
     * en orden (las mismas reglas que {@link #cobrar}) y devuelve lo que falta y el cambio. Acepta
     * pagos parciales; la pantalla lo usa para mostrar el restante y validar cada abono.
     *
     * @throws ValidacionException si algún pago no es válido
     */
    public static EstadoCobro calcularCobro(long total, List<Pago> pagos) {
        List<Pago> lista = normalizarPagos(pagos);
        if (total == 0 && !lista.isEmpty()) {
            throw new ValidacionException("El total es " + Dinero.formato(0) + ": no hay nada que cobrar, quita los pagos.");
        }
        long restante = total;
        long pagado = 0;
        boolean hayFiado = false;
        for (Pago p : lista) {
            validarPago(p);
            if (p.metodo() == MetodoPago.FIADO && hayFiado) {
                throw new ValidacionException("Ya hay una parte fiada en esta venta: quítala para cambiarla.");
            }
            hayFiado |= p.metodo() == MetodoPago.FIADO;
            if (p.metodo() != MetodoPago.EFECTIVO && p.montoCentavos() > restante) {
                throw new ValidacionException(p.metodo().etiqueta() + " de " + Dinero.formato(p.montoCentavos())
                        + " pasa de lo que falta (" + Dinero.formato(restante) + "): "
                        + (p.metodo() == MetodoPago.FIADO ? "solo se fía lo que se llevó." : "tarjeta y transferencia no dan cambio."));
            }
            restante = Math.max(0, restante - p.montoCentavos());
            pagado += p.montoCentavos();
        }
        return new EstadoCobro(total, pagado, restante, restante == 0 ? pagado - total : 0);
    }

    /**
     * Valida los pagos para cobrar: el saldo debe quedar en cero.
     *
     * @return cambio en centavos (siempre sale del efectivo)
     */
    static long calcularCambio(long total, List<Pago> pagos) {
        List<Pago> lista = normalizarPagos(pagos);
        if (total > 0 && lista.isEmpty()) {
            throw new ValidacionException("Agrega al menos un pago.");
        }
        EstadoCobro estado = calcularCobro(total, lista);
        if (!estado.completo()) {
            throw new ValidacionException("Faltan " + Dinero.formato(estado.restanteCentavos()) + " por cobrar.");
        }
        return estado.cambioCentavos();
    }

    /**
     * Reglas de un pago. La referencia de tarjeta son <b>solo los últimos 4 dígitos</b> (o vacía):
     * nunca se guarda un número de tarjeta completo. El efectivo no lleva referencia.
     */
    private static void validarPago(Pago p) {
        if (p.montoCentavos() <= 0) {
            throw new ValidacionException("Cada pago debe ser mayor a cero.");
        }
        if (p.montoCentavos() > MAX_PAGO_CENTAVOS) {
            throw new ValidacionException("Un pago no puede pasar de " + Dinero.formato(MAX_PAGO_CENTAVOS) + ".");
        }
        switch (p.metodo()) {
            case TARJETA -> {
                if (!p.referencia().isEmpty() && !p.referencia().matches("\\d{4}")) {
                    throw new ValidacionException("De la tarjeta anota solo los últimos 4 dígitos (o déjalo vacío).");
                }
            }
            case TRANSFERENCIA -> {
                if (p.referencia().length() > MAX_REFERENCIA) {
                    throw new ValidacionException("El folio de la transferencia no puede pasar de "
                            + MAX_REFERENCIA + " caracteres.");
                }
            }
            case EFECTIVO -> {
                if (!p.referencia().isEmpty()) {
                    throw new ValidacionException("El pago en efectivo no lleva referencia.");
                }
            }
            case FIADO -> { } // la referencia es el nombre del cliente
        }
    }

    /** Copia de los pagos sin nulos: una lista nula es vacía; un pago o método faltante se rechaza. */
    static List<Pago> normalizarPagos(List<Pago> pagos) {
        if (pagos == null) {
            return List.of();
        }
        for (Pago p : pagos) {
            if (p == null || p.metodo() == null) {
                throw new ValidacionException("Elige la forma de pago de cada pago.");
            }
        }
        return List.copyOf(pagos);
    }

    /** La cantidad está en {@code unidad}: el producto vigente debe venderse igual (pieza o kilo). */
    private static void exigirMismaUnidad(Producto vigente, Unidad unidad, String nombre, String queHacer) {
        if (vigente.unidad() != unidad) {
            throw new ValidacionException(nombre + " ahora se vende por "
                    + (vigente.unidad() == Unidad.PIEZA ? "pieza" : "kilo") + ": " + queHacer + ".");
        }
    }

    /** El paquete del renglón, si sigue en el catálogo con las mismas piezas. */
    private Optional<Paquete> paqueteDe(Renglon r) {
        return r.paqueteId() == null ? Optional.empty() : paquetes.buscar(r.paqueteId())
                .filter(p -> p.productoId() == r.productoId() && p.piezas() == r.piezas());
    }

    private void exigirPaqueteVigente(Renglon r) {
        if (r.dePaquete()) {
            paqueteDe(r).orElseThrow(() -> paqueteCambio(r.nombre(), "quítalo del ticket y vuelve a agregarlo"));
        }
    }

    private Paquete paqueteALaVenta(long id, long productoId, int piezas, String nombre, String queHacer) {
        return paquetes.buscar(id).filter(p -> p.productoId() == productoId && p.piezas() == piezas)
                .orElseThrow(() -> paqueteCambio(nombre, queHacer));
    }

    private static ValidacionException paqueteCambio(String nombre, String queHacer) {
        return new ValidacionException("El paquete «" + nombre + "» cambió o ya no se vende: " + queHacer + ".");
    }

    /** Producto vigente y activo del catálogo. */
    private Producto productoALaVenta(long productoId, String nombre) {
        Producto p = productos.buscarPorId(productoId)
                .filter(Producto::activo)
                .orElseThrow(() -> new ValidacionException(nombre + " ya no está a la venta."));
        if (p.porAprobar()) {
            throw new ValidacionException(pendienteDeAprobacion(p.nombre()));
        }
        return p;
    }

    /** El aviso de Caja para un producto que dio de alta un cajero y el jefe aún no aprueba (G3c). */
    static String pendienteDeAprobacion(String nombre) {
        return "«" + nombre + "» está pendiente de aprobación del jefe: todavía no se puede vender.";
    }

    /** Liga un ticket nuevo al turno abierto; un ticket de otro turno ya no es válido. */
    private static void vincularAlTurno(Ticket ticket, Turno turno) {
        if (ticket.turnoId() == null || ticket.vacio()) {
            ticket.vincularTurno(turno.id());
        } else if (ticket.turnoId() != turno.id()) {
            throw new ValidacionException("La caja cambió de turno: esta venta ya no es válida.");
        }
    }

    /** Turno abierto, que debe ser el mismo en que se empezó el ticket. */
    private Turno turnoDelTicket(Ticket ticket) {
        return turnoDelTicket(ticket, turnos.exigirAbierto());
    }

    private static Turno turnoDelTicket(Ticket ticket, Turno turno) {
        if (ticket.turnoId() != null && ticket.turnoId() != turno.id()) {
            throw new ValidacionException("La caja cambió de turno: esta venta ya no es válida.");
        }
        return turno;
    }

    /**
     * Comprobación previa de la toma (fuera de transacción); si se perdió, descarta el ticket con aviso.
     * Toda operación sobre un ticket reanudado la hace <b>antes</b> de validar el turno, para que el cajero
     * reciba el aviso correcto aunque otra ventana ya haya cobrado la venta y cerrado la caja.
     */
    private void verificarToma(Ticket ticket) {
        if (ticket.ventaReanudadaId() != null) {
            conTomaVigente(ticket, () -> {
                exigirTomaVigente(ticket);
                return null;
            });
        }
    }

    /**
     * Comprueba (dentro de la transacción de quien llama) que la venta reanudada siga en esta pantalla.
     * Si la toma se perdió, {@link #conTomaVigente} descarta el ticket (la copia ya no es la vigente).
     */
    private void exigirTomaVigente(Ticket ticket) {
        if (ticket.ventaReanudadaId() != null && !ventas.tomaVigente(ticket.ventaReanudadaId(), ticket.toma())) {
            throw new TomaPerdidaException();
        }
    }

    /**
     * Si el ticket vino de una venta reanudada, elimina ese registro (dentro de la transacción en curso),
     * comprobando que la toma siga siendo de este ticket.
     */
    private void resolverReanudada(Ticket ticket) {
        if (ticket.ventaReanudadaId() != null
                && !ventas.eliminarReanudada(ticket.ventaReanudadaId(), ticket.toma())) {
            throw new TomaPerdidaException();
        }
    }

    /**
     * Ejecuta una operación que resuelve la venta reanudada. Si la toma se perdió (la venta se
     * recuperó en otra ventana), el ticket se descarta: la venta sigue guardada y aparece en pausadas.
     */
    private <T> T conTomaVigente(Ticket ticket, java.util.function.Supplier<T> operacion) {
        try {
            return operacion.get();
        } catch (TomaPerdidaException perdida) {
            ticket.limpiar();
            throw perdida;
        }
    }

    /** La venta reanudada ya no es de este ticket (se recuperó en otra ventana o tras un reinicio). */
    public static class TomaPerdidaException extends ValidacionException {

        public TomaPerdidaException() {
            super("Esta venta ya no está en esta pantalla: otra ventana la recuperó, la cobró o la canceló. "
                    + "Si sigue en pausa, la encuentras en Cambiar (F5).");
        }
    }
}
