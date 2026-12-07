package com.pos.core.service;

import com.pos.core.dao.CategoriaDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Inventario.Categoria;
import java.util.List;

/** Categorías de productos (solo el jefe). */
public class CategoriaService {

    public static final int MAX_NOMBRE = 40;

    private final ConexionBD bd;
    private final CategoriaDAO categorias;
    private final Permisos permisos;

    public CategoriaService(ConexionBD bd, CategoriaDAO categorias, Permisos permisos) {
        this.bd = bd;
        this.categorias = categorias;
        this.permisos = permisos;
    }

    /**
     * Por nombre; con o sin las desactivadas. También para un cajero con «Ver productos e inventario» (los filtros y
     * nombres de Productos).
     */
    public List<Categoria> listar(boolean incluirInactivas) {
        // El permiso y la lista en la misma lectura: un permiso quitado entre las dos no deja ver la lista
        return bd.enLectura(c -> {
            permisos.exigir(com.pos.core.model.Permiso.VER_INVENTARIO);
            return categorias.listar(incluirInactivas);
        });
    }

    /** Productos activos de la categoría (para explicar qué pasa al desactivarla). */
    public int productosActivos(long id) {
        permisos.exigirJefe();
        return categorias.contarProductosActivos(id);
    }

    public Categoria crear(String nombre) {
        String limpio = normalizar(nombre);
        return bd.enTransaccion(c -> {
            permisos.exigirJefe();
            exigirNombreLibre(limpio, null);
            return categorias.buscarPorId(categorias.insertar(limpio)).orElseThrow();
        });
    }

    public Categoria renombrar(long id, String nombre) {
        String limpio = normalizar(nombre);
        return bd.enTransaccion(c -> {
            permisos.exigirJefe();
            Categoria actual = exigir(id);
            exigirNombreLibre(limpio, id);
            categorias.actualizar(id, limpio, actual.activa());
            return exigir(id);
        });
    }

    /**
     * Desactivada, ya no se ofrece al dar de alta o editar productos; los productos que la tienen la
     * conservan (y siguen vendiéndose).
     */
    public Categoria cambiarActiva(long id, boolean activa) {
        return bd.enTransaccion(c -> {
            permisos.exigirJefe();
            Categoria actual = exigir(id);
            categorias.actualizar(id, actual.nombre(), activa);
            return exigir(id);
        });
    }

    private Categoria exigir(long id) {
        return categorias.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException("Esa categoría ya no existe. Vuelve a abrir la lista."));
    }

    /** El nombre no puede repetirse (sin distinguir mayúsculas), ni siquiera con una desactivada. */
    private void exigirNombreLibre(String nombre, Long propia) {
        categorias.buscarPorNombre(nombre)
                .filter(otra -> propia == null || otra.id() != propia)
                .ifPresent(otra -> {
                    throw new ValidacionException("Ya existe la categoría «" + otra.nombre() + "»"
                            + (otra.activa() ? "." : " (desactivada): reactívala en lugar de crear otra."));
                });
    }

    private static String normalizar(String nombre) {
        String limpio = nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ");
        if (limpio.isEmpty()) {
            throw new ValidacionException("Escribe el nombre de la categoría.");
        }
        if (limpio.length() > MAX_NOMBRE) {
            throw new ValidacionException("El nombre de la categoría puede tener hasta " + MAX_NOMBRE + " letras.");
        }
        return limpio;
    }
}
