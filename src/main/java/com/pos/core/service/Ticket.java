package com.pos.core.service;

import com.pos.core.model.Articulo;
import com.pos.core.model.Caja.Renglon;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.util.Dinero;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Venta en curso en la caja (vive en memoria hasta cobrarse o pausarse).
 *
 * <p>La pantalla solo lo lee; los cambios pasan por {@link VentaService}, que valida sesión,
 * turno y la regla de alcohol (por eso los métodos que modifican son de paquete). El ticket
 * queda ligado al turno en que se empezó y, si viene de una venta reanudada, a ese registro.
 */
public final class Ticket {

    /** Máximo de piezas de un mismo producto en un renglón (evita errores de dedo como 1000). */
    public static final long MAX_PIEZAS = 999;
    /** Máximo a granel en un renglón: 100 kg. */
    public static final long MAX_GRAMOS = 100_000;
    /** Total máximo de un ticket: $1,000,000.00 (también protege contra desbordamientos). */
    public static final long MAX_TOTAL_CENTAVOS = 100_000_000;

    private final List<Renglon> renglones = new ArrayList<>();
    private Long turnoId;
    private Long ventaReanudadaId;
    private String toma;
    private String nota = "";

    public List<Renglon> renglones() {
        return Collections.unmodifiableList(renglones);
    }

    public boolean vacio() {
        return renglones.isEmpty();
    }

    /** Suma de importes con aritmética comprobada (un desbordamiento lanza ArithmeticException). */
    public long totalCentavos() {
        long total = 0;
        for (Renglon r : renglones) {
            total = Math.addExact(total, r.importeCentavos());
        }
        return total;
    }

    /** Piezas en el ticket: un six cuenta como una (los productos a granel cuentan aparte). */
    public long piezas() {
        return renglones.stream().filter(r -> r.unidad() == Unidad.PIEZA)
                .mapToLong(r -> r.cantidad() / Unidad.MIL).sum();
    }

    /** Renglones de productos a granel. */
    public long renglonesGranel() {
        return renglones.stream().filter(r -> r.unidad() == Unidad.KG).count();
    }

    /** Turno en que se empezó la venta (null si está vacío y nunca se usó). */
    Long turnoId() {
        return turnoId;
    }

    void vincularTurno(long id) {
        this.turnoId = id;
    }

    /** Registro guardado (estado REANUDADA) del que viene esta venta, o null. */
    public Long ventaReanudadaId() {
        return ventaReanudadaId;
    }

    /** Nota de la venta reanudada ("Señora del 5"), o vacía. Se conserva al volver a pausarla. */
    public String nota() {
        return nota;
    }

    /** Identificador de la toma de la venta reanudada (se comprueba al resolverla). */
    String toma() {
        return toma;
    }

    /**
     * Agrega el artículo con su precio actual (queda congelado en el renglón). Un producto por pieza (o un paquete)
     * que ya está en el ticket con el mismo precio suma la cantidad a su renglón.
     *
     * @return índice del renglón agregado o actualizado
     */
    int agregar(Articulo a, long cantidad) {
        Producto p = a.producto();
        validarCantidad(p.unidad(), cantidad); // antes de combinar: nunca se suma una cantidad inválida
        validarImporte(p.unidad(), a.precioCentavos(), cantidad);
        if (p.unidad() == Unidad.PIEZA) {
            for (int i = 0; i < renglones.size(); i++) {
                Renglon r = renglones.get(i);
                // Solo se combina con un renglón igual: mismo producto, paquete, precio y unidad
                if (r.productoId() == p.id() && r.precioUnitarioCentavos() == a.precioCentavos()
                        && r.unidad() == p.unidad() && Objects.equals(r.paqueteId(), a.paqueteId())
                        && r.piezas() == a.piezas()) {
                    long nueva = r.cantidad() + cantidad;
                    validarCantidad(r.unidad(), nueva);
                    int indice = i;
                    aplicarConLimite(() -> renglones.set(indice, conCantidad(r, nueva)));
                    return i;
                }
            }
        }
        aplicarConLimite(() -> renglones.add(
                new Renglon(p.id(), a.nombre(), p.unidad(), p.esAlcohol(), cantidad, a.precioCentavos(), a.paqueteId(),
                        a.piezas())));
        return renglones.size() - 1;
    }

    /** Agrega un renglón ya armado (artículo común), siempre aparte: dos «dulces» pueden no ser el mismo. */
    int agregar(Renglon r) {
        validarCantidad(r.unidad(), r.cantidad());
        validarImporte(r.unidad(), r.precioUnitarioCentavos(), r.cantidad());
        aplicarConLimite(() -> renglones.add(r));
        return renglones.size() - 1;
    }

    /** Renglón por pieza de ese producto (no de un paquete) con ese precio, o -1. */
    int renglonDe(long productoId, long precioCentavos) {
        for (int i = 0; i < renglones.size(); i++) {
            Renglon r = renglones.get(i);
            if (r.productoId() == productoId && !r.dePaquete() && r.unidad() == Unidad.PIEZA
                    && r.precioUnitarioCentavos() == precioCentavos) {
                return i;
            }
        }
        return -1;
    }

    void cambiarPrecio(int indice, long precioCentavos) {
        Renglon r = renglon(indice);
        validarImporte(r.unidad(), precioCentavos, r.cantidad());
        aplicarConLimite(() -> renglones.set(indice, new Renglon(r.productoId(), r.nombre(), r.unidad(), r.esAlcohol(),
                r.cantidad(), precioCentavos, r.paqueteId(), r.piezas())));
    }

    Renglon renglon(int indice) {
        if (indice < 0 || indice >= renglones.size()) {
            throw new ValidacionException("Elige un renglón del ticket.");
        }
        return renglones.get(indice);
    }

    void cambiarCantidad(int indice, long cantidad) {
        Renglon r = renglon(indice);
        validarCantidad(r.unidad(), cantidad);
        validarImporte(r.unidad(), r.precioUnitarioCentavos(), cantidad);
        aplicarConLimite(() -> renglones.set(indice, conCantidad(r, cantidad)));
    }

    Renglon quitar(int indice) {
        renglon(indice);
        return renglones.remove(indice);
    }

    /** Deja el ticket listo para una venta nueva. */
    void limpiar() {
        renglones.clear();
        turnoId = null;
        ventaReanudadaId = null;
        toma = null;
        nota = "";
    }

    /** Carga los renglones de una venta reanudada (el ticket debe estar vacío). */
    void cargar(List<Renglon> nuevos, long turno, long ventaReanudada, String tomaNueva, String notaOrigen) {
        if (!renglones.isEmpty() || ventaReanudadaId != null) {
            throw new ValidacionException("Pausa la venta actual antes de reanudar otra.");
        }
        renglones.addAll(nuevos);
        turnoId = turno;
        ventaReanudadaId = ventaReanudada;
        toma = tomaNueva;
        nota = notaOrigen == null ? "" : notaOrigen;
    }

    /** Aplica un cambio y lo deshace si el total queda fuera de límite (o se desborda). */
    private void aplicarConLimite(Runnable cambio) {
        List<Renglon> antes = new ArrayList<>(renglones);
        cambio.run();
        boolean excede;
        try {
            excede = totalCentavos() > MAX_TOTAL_CENTAVOS;
        } catch (ArithmeticException desbordado) {
            excede = true;
        }
        if (excede) {
            renglones.clear();
            renglones.addAll(antes);
            throw new ValidacionException("El total del ticket no puede pasar de " + Dinero.formato(MAX_TOTAL_CENTAVOS) + ".");
        }
    }

    /** Pieza: entero de 1 a 999 piezas. Kg: de 0.001 a 100 kg. */
    static void validarCantidad(Unidad unidad, long cantidad) {
        if (unidad == Unidad.PIEZA) {
            if (cantidad <= 0 || cantidad % Unidad.MIL != 0) {
                throw new ValidacionException("La cantidad debe ser un número entero de piezas.");
            }
            if (cantidad > MAX_PIEZAS * Unidad.MIL) {
                throw new ValidacionException("Máximo " + MAX_PIEZAS + " piezas por renglón.");
            }
        } else {
            if (cantidad <= 0) {
                throw new ValidacionException("El peso debe ser mayor que cero, por ejemplo 0.350 kg.");
            }
            if (cantidad > MAX_GRAMOS) {
                throw new ValidacionException("Máximo " + MAX_GRAMOS / Unidad.MIL + " kg por renglón.");
            }
        }
    }

    /** Un peso tan pequeño que su importe redondea a $0.00 no se puede cobrar (precio mayor a cero). */
    static void validarImporte(Unidad unidad, long precio, long cantidad) {
        long importe;
        try {
            importe = unidad.importe(precio, cantidad);
        } catch (ArithmeticException desbordado) {
            throw new ValidacionException("El importe del renglón es demasiado grande.");
        }
        if (precio > 0 && importe == 0) {
            throw new ValidacionException("El peso es demasiado pequeño: su importe sería " + Dinero.formato(0) + ".");
        }
    }

    private static Renglon conCantidad(Renglon r, long cantidad) {
        return new Renglon(r.productoId(), r.nombre(), r.unidad(), r.esAlcohol(), cantidad, r.precioUnitarioCentavos(),
                r.paqueteId(), r.piezas());
    }
}
