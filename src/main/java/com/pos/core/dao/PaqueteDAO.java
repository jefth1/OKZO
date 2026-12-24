package com.pos.core.dao;

import com.pos.core.model.Articulo;
import com.pos.core.model.Paquete;
import java.util.List;
import java.util.Optional;

/** Paquetes en que se vende un producto (six, caja, cajetilla). */
public interface PaqueteDAO {

    /** Del que trae menos piezas al que trae más. */
    List<Paquete> deProducto(long productoId);

    /** Los de todo el catálogo (para exportar). */
    List<Paquete> todos();

    Optional<Paquete> buscar(long id);

    Optional<Paquete> buscarPorCodigo(String codigoBarras);

    /**
     * Paquetes a la venta (de productos activos y aprobados) cuyo código contiene el texto, o cuyo nombre junto con el del
     * producto tiene todas sus palabras (sin acentos ni mayúsculas): "tecate six" encuentra el six de «Tecate lata».
     */
    List<Articulo> buscarPorTexto(String texto);

    /** @return id generado */
    long insertar(Paquete paquete);

    void actualizar(Paquete paquete);

    /** Los renglones ya vendidos conservan su nombre, precio y piezas. */
    void eliminar(long id);
}
