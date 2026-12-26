package com.pos.core.service;

import com.pos.core.dao.PaqueteDAO;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.model.Articulo;
import com.pos.core.model.Paquete;
import com.pos.core.model.Producto;
import com.pos.core.util.Textos;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Búsqueda de productos, y de sus paquetes, para la caja. */
public class CatalogoService {

    /** Resultados máximos de la búsqueda por nombre (F10). */
    public static final int MAX_RESULTADOS = 30;

    private final ProductoDAO productos;
    private final PaqueteDAO paquetes;

    public CatalogoService(ProductoDAO productos, PaqueteDAO paquetes) {
        this.productos = productos;
        this.paquetes = paquetes;
    }

    /**
     * Producto activo, o su paquete, por código de barras (lo que manda el lector).
     *
     * @throws ValidacionException si está vacío o no existe, con qué hacer
     */
    public Articulo porCodigo(String codigo) {
        String limpio = codigo == null ? "" : codigo.trim();
        if (limpio.isEmpty()) {
            throw new ValidacionException("Escanea o escribe un código.");
        }
        Articulo a = conCodigo(limpio).orElseThrow(() -> new ValidacionException(
                "No encontramos el código «" + limpio + "». Búscalo por nombre con F10."));
        if (a.producto().porAprobar()) {
            throw new ValidacionException(VentaService.pendienteDeAprobacion(a.producto().nombre()));
        }
        return a;
    }

    /** Lo activo que tiene ese código, si hay (también lo que está por aprobar). */
    public Optional<Articulo> conCodigo(String codigo) {
        // Caja no usa el costo (la venta lo toma de la base al cobrar): no se le entrega a nadie desde aquí
        return productos.buscarPorCodigo(codigo).map(Permisos::sinCosto).map(Articulo::de)
                .or(() -> paquetePorCodigo(codigo));
    }

    private Optional<Articulo> paquetePorCodigo(String codigo) {
        Optional<Paquete> paquete = paquetes.buscarPorCodigo(codigo);
        return paquete.flatMap(k -> productos.buscarPorId(k.productoId())).filter(Producto::activo)
                .map(p -> new Articulo(Permisos.sinCosto(p), paquete.orElseThrow()));
    }

    /**
     * Lo que se puede vender cuyo nombre o código contiene el texto (desde 2 letras): cada producto y después sus
     * paquetes.
     */
    public List<Articulo> buscar(String texto) {
        return buscar(texto, true);
    }

    /** @param conPaquetes false = solo productos (una compra se captura en piezas del producto) */
    public List<Articulo> buscar(String texto, boolean conPaquetes) {
        String limpio = texto == null ? "" : texto.trim();
        if (limpio.length() < 2) {
            return List.of();
        }
        // Los DAO no ofrecen lo que está por aprobar (Caja no lo puede vender)
        return Stream.concat(productos.buscarPorTexto(limpio, MAX_RESULTADOS).stream().map(Articulo::de),
                        conPaquetes ? paquetes.buscarPorTexto(limpio).stream() : Stream.empty())
                .map(a -> new Articulo(Permisos.sinCosto(a.producto()), a.paquete()))
                .sorted(Comparator.comparing((Articulo a) -> Textos.normalizar(a.producto().nombre()))
                        .thenComparing(a -> a.producto().id()).thenComparing(Articulo::piezas))
                .limit(MAX_RESULTADOS).toList();
    }
}
