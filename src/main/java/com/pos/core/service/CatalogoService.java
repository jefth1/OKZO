package com.pos.core.service;

import com.pos.core.dao.ProductoDAO;
import com.pos.core.model.Producto;
import java.util.List;

/** Búsqueda de productos para la caja. */
public class CatalogoService {

    /** Resultados máximos de la búsqueda por nombre (F2). */
    public static final int MAX_RESULTADOS = 30;

    private final ProductoDAO productos;

    public CatalogoService(ProductoDAO productos) {
        this.productos = productos;
    }

    /**
     * Producto activo por código de barras (lo que manda el lector).
     *
     * @throws ValidacionException si está vacío o no existe, con qué hacer
     */
    public Producto porCodigo(String codigo) {
        String limpio = codigo == null ? "" : codigo.trim();
        if (limpio.isEmpty()) {
            throw new ValidacionException("Escanea o escribe un código.");
        }
        // Caja no usa el costo (la venta lo toma de la base al cobrar): no se le entrega a nadie desde aquí
        Producto p = productos.buscarPorCodigo(limpio).map(Permisos::sinCosto)
                .orElseThrow(() -> new ValidacionException(
                        "No encontramos el código «" + limpio + "». Búscalo por nombre con F2."));
        if (p.porAprobar()) {
            throw new ValidacionException(VentaService.pendienteDeAprobacion(p.nombre()));
        }
        return p;
    }

    /** Productos activos cuyo nombre o código contiene el texto (desde 2 letras). */
    public List<Producto> buscar(String texto) {
        String limpio = texto == null ? "" : texto.trim();
        if (limpio.length() < 2) {
            return List.of();
        }
        // Lo que está por aprobar no se ofrece: Caja no lo puede vender
        return productos.buscarPorTexto(limpio, MAX_RESULTADOS).stream().filter(p -> !p.porAprobar())
                .map(Permisos::sinCosto).toList();
    }
}
