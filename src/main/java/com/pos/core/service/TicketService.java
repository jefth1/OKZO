package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.FiadoDAO;
import com.pos.core.dao.TiendaDAO;
import com.pos.core.dao.VentaDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.impresion.Impresora;
import com.pos.core.impresion.LineaTicket;
import com.pos.core.impresion.Logo;
import com.pos.core.model.AjustesTicket;
import com.pos.core.model.AjustesTicket.Papel;
import com.pos.core.model.Caja.LineaVendida;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.model.Evento;
import com.pos.core.model.Fiado.Movimiento;
import com.pos.core.model.Fiado.Tipo;
import com.pos.core.model.LogoTicket;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.util.Fechas;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

/**
 * Ticket impreso de la venta y recibo del abono. Se imprime <b>después</b> de guardar: si la impresora falla, la venta ya
 * quedó y el ticket se vuelve a pedir. Lo que habla con la impresora puede tardar: se llama fuera del hilo de la pantalla.
 */
public class TicketService {

    public static final int MAX_ENCABEZADO = 200;
    public static final int MAX_PIE = 150;
    public static final int MAX_RENGLONES = 4;

    private final ConexionBD bd;
    private final TiendaDAO tienda;
    private final VentaDAO ventas;
    private final FiadoDAO fiado;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Impresora impresora;
    private final Clock reloj;

    public TicketService(ConexionBD bd, TiendaDAO tienda, VentaDAO ventas, FiadoDAO fiado, Permisos permisos,
                         BitacoraDAO bitacora, Impresora impresora, Clock reloj) {
        this.bd = bd;
        this.tienda = tienda;
        this.ventas = ventas;
        this.fiado = fiado;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.impresora = impresora;
        this.reloj = reloj;
    }

    // ---------- Ajustes ----------

    public AjustesTicket ajustes() {
        permisos.exigirUsuario();
        return tienda.ajustesTicket();
    }

    /** Impresoras instaladas en esta computadora. */
    public List<String> impresoras() {
        permisos.exigirJefe();
        return impresora.disponibles();
    }

    /** La imagen que eligió el jefe, lista para usarse de logo; se guarda con los demás ajustes. Puede tardar. */
    public LogoTicket leerLogo(Path archivo) {
        permisos.exigirJefe();
        return Logo.leer(archivo);
    }

    public AjustesTicket guardar(AjustesTicket capturado) {
        AjustesTicket a = validar(capturado);
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            if (!a.equals(tienda.ajustesTicket())) {
                tienda.guardarAjustesTicket(a);
                bitacora.registrar(jefe.id(), Evento.CAMBIO_CONFIGURACION, "Ticket: " + (a.hayImpresora()
                        ? a.impresora() + ", " + a.papel().etiqueta().toLowerCase() + (a.automatico() ? ", al cobrar" : ", cuando se pide")
                        : "sin impresora") + (a.logo() == null ? "" : ", con logo"));
            }
            return a;
        });
    }

    private static AjustesTicket validar(AjustesTicket a) {
        String nombre = a.impresora() == null || a.impresora().isBlank() ? null : a.impresora();
        return new AjustesTicket(nombre, a.papel(), a.automatico(), a.abreCajon() && a.papel() != Papel.HOJA,
                a.sinAcentos() && a.papel() != Papel.HOJA, a.logo(), a.conNombre() || a.logo() == null, renglones(a.encabezado(), MAX_ENCABEZADO, "Los datos de la tienda"),
                renglones(a.pie(), MAX_PIE, "El mensaje final"));
    }

    private static String renglones(String texto, int maximo, String que) {
        List<String> limpios = (texto == null ? "" : texto).lines().map(l -> l.trim().replaceAll("\\s+", " "))
                .filter(l -> !l.isEmpty()).toList();
        String junto = String.join("\n", limpios);
        if (junto.length() > maximo || limpios.size() > MAX_RENGLONES) {
            throw new ValidacionException(que + ": hasta " + MAX_RENGLONES + " renglones y " + maximo + " letras.");
        }
        return junto;
    }

    // ---------- Imprimir ----------

    /**
     * Lo que toca al cobrar: el ticket, si se imprime solo, y abrir el cajón si entró efectivo. Sin impresora no hace nada.
     *
     * @return true si se imprimió el ticket
     */
    public boolean alCobrar(long folio) {
        return alCobrar(folio, null);
    }

    /** @param imprimir lo que pidió el cajero al cobrar (con ticket o solo registrar), o null = como esté configurado */
    public boolean alCobrar(long folio, Boolean imprimir) {
        AjustesTicket a = ajustes();
        if (!a.hayImpresora()) {
            return false;
        }
        boolean conTicket = imprimir == null ? a.automatico() : imprimir;
        VentaDetalle v = venta(folio);
        boolean cajon = a.abreCajon() && v.pagos().stream().anyMatch(p -> p.metodo() == MetodoPago.EFECTIVO);
        if (conTicket || cajon) {
            impresora.imprimir(a, conTicket ? deVenta(a, v, false) : List.of(), cajon);
        }
        return conTicket;
    }

    /** Vuelve a imprimir, o imprime a petición, el ticket de una venta. */
    public void imprimirVenta(long folio, boolean copia) {
        AjustesTicket a = conImpresora();
        impresora.imprimir(a, deVenta(a, venta(folio), copia), false);
    }

    /** Recibo de un abono recién recibido (y el cajón, si fue en efectivo). @return true si se imprimió */
    public boolean alAbonar(long movimientoId) {
        AjustesTicket a = ajustes();
        if (!a.hayImpresora()) {
            return false;
        }
        Movimiento m = abono(movimientoId);
        boolean cajon = a.abreCajon() && m.metodo() == MetodoPago.EFECTIVO;
        if (a.automatico() || cajon) {
            impresora.imprimir(a, a.automatico() ? deAbono(a, m) : List.of(), cajon);
        }
        return a.automatico();
    }

    public void imprimirAbono(long movimientoId) {
        AjustesTicket a = conImpresora();
        impresora.imprimir(a, deAbono(a, abono(movimientoId)), false);
    }

    /** Abre el cajón para entregar o guardar efectivo (devolución, entrada, salida), si está conectado. */
    public void abrirCajon() {
        AjustesTicket a = ajustes();
        if (a.hayImpresora() && a.abreCajon()) {
            impresora.imprimir(a, List.of(), true);
        }
    }

    /** Ticket de muestra con lo que el jefe tiene en pantalla, sin guardarlo. */
    public void imprimirPrueba(AjustesTicket capturado) {
        permisos.exigirJefe();
        AjustesTicket a = validar(capturado);
        if (!a.hayImpresora()) {
            throw new ValidacionException("Elige la impresora para hacer la prueba.");
        }
        impresora.imprimir(a, muestra(a), a.abreCajon());
    }

    /** El ticket de muestra, como se verá en papel. */
    public List<LineaTicket> muestra(AjustesTicket capturado) {
        AjustesTicket a = validar(capturado);
        List<LineaVendida> lineas = List.of(
                new LineaVendida(1, 1, "Refresco de cola 600 ml", Unidad.PIEZA, 2000, 0, 1900, 3800, 0, 1),
                new LineaVendida(2, 2, "Pan de caja grande", Unidad.PIEZA, 1000, 0, 5200, 5200, 0, 1),
                new LineaVendida(3, 3, "Jitomate", Unidad.KG, 650, 0, 3200, 2080, 0, 1));
        return TextoTicket.deVenta(a, nombre(), new VentaDetalle(0, 125, Fechas.marca(reloj), "Ana", 11080, 8920, lineas,
                List.of(new Pago(MetodoPago.EFECTIVO, 20000, ""))), null, null, false, "");
    }

    // ---------- Apoyo ----------

    private AjustesTicket conImpresora() {
        AjustesTicket a = ajustes();
        if (!a.hayImpresora()) {
            throw new ValidacionException("Falta elegir la impresora: el jefe lo hace en Configuración › Ticket.");
        }
        return a;
    }

    private String nombre() {
        return tienda.obtenerNombre().orElse(ConfiguracionService.NOMBRE_TIENDA_PREDETERMINADO);
    }

    private VentaDetalle venta(long folio) {
        return ventas.buscarPorFolio(folio)
                .orElseThrow(() -> new ValidacionException("No encontramos la venta con folio " + folio + "."));
    }

    private Movimiento abono(long movimientoId) {
        return fiado.movimiento(movimientoId).filter(m -> m.tipo() == Tipo.ABONO && !m.anulado())
                .orElseThrow(() -> new ValidacionException("Ese abono ya no está: se anuló."));
    }

    private List<LineaTicket> deVenta(AjustesTicket a, VentaDetalle v, boolean copia) {
        Movimiento cargo = fiado.cargoDeVenta(v.id()).orElse(null);
        return TextoTicket.deVenta(a, nombre(), v, cargo, cargo == null ? null : cliente(cargo), copia, ventas.nota(v.id()));
    }

    private List<LineaTicket> deAbono(AjustesTicket a, Movimiento m) {
        return TextoTicket.deAbono(a, nombre(), m, cliente(m));
    }

    private String cliente(Movimiento m) {
        return fiado.cuenta(m.clienteId()).orElseThrow().nombre();
    }
}
