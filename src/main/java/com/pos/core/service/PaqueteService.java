package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.PaqueteDAO;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import com.pos.core.model.Paquete;
import com.pos.core.model.Permiso;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.util.Dinero;
import com.pos.core.util.Textos;
import java.util.List;

/**
 * Paquetes de un producto por pieza: el six, la caja, la cajetilla. Cada uno con su precio y, si lo tiene, su código. Los
 * cambia quien puede cambiar precios. Caja descuenta sus piezas del inventario del producto.
 */
public class PaqueteService {

    public static final int MAX_NOMBRE = 30;
    public static final int MAX_PIEZAS = 999;
    public static final int MAX_POR_PRODUCTO = 10;

    private final ConexionBD bd;
    private final PaqueteDAO paquetes;
    private final ProductoDAO productos;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;

    public PaqueteService(ConexionBD bd, PaqueteDAO paquetes, ProductoDAO productos, Permisos permisos, BitacoraDAO bitacora) {
        this.bd = bd;
        this.paquetes = paquetes;
        this.productos = productos;
        this.permisos = permisos;
        this.bitacora = bitacora;
    }

    /** Del que trae menos piezas al que trae más. */
    public List<Paquete> de(long productoId) {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.VER_INVENTARIO);
            return paquetes.deProducto(productoId);
        });
    }

    /**
     * Da de alta un paquete o guarda sus cambios.
     *
     * @param visto  como estaba al abrirlo; null = nuevo
     * @param nuevo  lo capturado (su id no cuenta)
     */
    public Paquete guardar(Paquete visto, Paquete nuevo) {
        String nombre = nuevo.nombre() == null ? "" : nuevo.nombre().trim().replaceAll("\\s+", " ");
        if (nombre.isEmpty()) {
            throw new ValidacionException("Escribe cómo se llama (por ejemplo: Six, Caja o Cajetilla).");
        }
        if (nombre.length() > MAX_NOMBRE) {
            throw new ValidacionException("El nombre del paquete puede tener hasta " + MAX_NOMBRE + " letras.");
        }
        if (nuevo.piezas() < 2 || nuevo.piezas() > MAX_PIEZAS) {
            throw new ValidacionException("Un paquete trae de 2 a " + MAX_PIEZAS + " piezas.");
        }
        if (nuevo.precioCentavos() <= 0 || nuevo.precioCentavos() > ProductoService.MAX_PRECIO_CENTAVOS) {
            throw new ValidacionException("Escribe el precio del paquete: mayor a $0.00 y hasta "
                    + Dinero.formato(ProductoService.MAX_PRECIO_CENTAVOS) + ".");
        }
        String codigo = ProductoService.limpiarCodigo(nuevo.codigoBarras());
        return bd.enTransaccion(c -> {
            Usuario u = permisos.exigir(Permiso.PRECIOS_Y_COSTOS);
            Producto p = productos.buscarPorId(nuevo.productoId())
                    .orElseThrow(() -> new ValidacionException("Ese producto ya no existe. Vuelve a abrir la lista."));
            if (p.unidad() != Unidad.PIEZA) {
                throw new ValidacionException("«" + p.nombre() + "» se vende por kilo: los paquetes son de productos por pieza.");
            }
            List<Paquete> suyos = paquetes.deProducto(p.id());
            if (visto != null) {
                exigirVigente(visto);
            } else if (suyos.size() >= MAX_POR_PRODUCTO) {
                throw new ValidacionException("Un producto puede tener hasta " + MAX_POR_PRODUCTO + " paquetes.");
            }
            Long propio = visto == null ? null : visto.id();
            if (suyos.stream().anyMatch(k -> (propio == null || k.id() != propio)
                    && Textos.normalizar(k.nombre()).equals(Textos.normalizar(nombre)))) {
                throw new ValidacionException("«" + p.nombre() + "» ya tiene un paquete que se llama «" + nombre + "».");
            }
            if (codigo != null) {
                productos.buscarPorCodigoCualquiera(codigo).ifPresent(otro -> {
                    throw new ValidacionException("El código " + codigo + " ya es de «" + otro.nombre() + "»"
                            + (otro.id() == p.id() ? ", la pieza: el paquete lleva el suyo, o ninguno." : "."));
                });
                ProductoService.exigirQueNoSeaDePaquete(paquetes, productos, codigo, propio);
            }
            Paquete k = new Paquete(visto == null ? 0 : visto.id(), p.id(), nombre, nuevo.piezas(), nuevo.precioCentavos(),
                    codigo);
            String que = p.nombre() + " · " + nombre + " (" + k.piezas() + " piezas) a " + Dinero.formato(k.precioCentavos());
            if (visto == null) {
                k = paquetes.buscar(paquetes.insertar(k)).orElseThrow();
                bitacora.registrar(u.id(), Evento.PRODUCTO_EDITADO, "Paquete nuevo: " + que);
            } else {
                paquetes.actualizar(k);
                bitacora.registrar(u.id(), visto.precioCentavos() != k.precioCentavos() ? Evento.CAMBIO_PRECIO
                        : Evento.PRODUCTO_EDITADO, "Paquete: " + que + (visto.precioCentavos() != k.precioCentavos()
                        ? " (antes " + Dinero.formato(visto.precioCentavos()) + ")" : ""));
            }
            return k;
        });
    }

    /** Deja de venderse así; lo ya vendido no cambia. */
    public void quitar(Paquete visto) {
        bd.enTransaccion(c -> {
            Usuario u = permisos.exigir(Permiso.PRECIOS_Y_COSTOS);
            exigirVigente(visto);
            paquetes.eliminar(visto.id());
            bitacora.registrar(u.id(), Evento.PRODUCTO_EDITADO, "Paquete quitado: "
                    + productos.buscarPorId(visto.productoId()).map(Producto::nombre).orElse("") + " · " + visto.nombre());
            return null;
        });
    }

    private void exigirVigente(Paquete visto) {
        if (!paquetes.buscar(visto.id()).filter(visto::equals).isPresent()) {
            throw new ValidacionException("Mientras editabas, alguien más cambió «" + visto.nombre()
                    + "». Cierra y vuelve a abrir los paquetes.");
        }
    }
}
